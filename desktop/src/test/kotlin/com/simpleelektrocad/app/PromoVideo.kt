package com.simpleelektrocad.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.simpleelektrocad.app.ai.ClaudeEngine
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.render.PlanLayout
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.circuits
import java.io.File
import java.io.OutputStream
import kotlin.test.Test

/**
 * Records the real app (Dutch, a tablet on its side) for the promotional video, one film per scene. Off in normal
 * test runs: PROMO_DIR=/path ./gradlew :desktop:test --tests '*PromoVideo*' (needs ffmpeg).
 * Beside every scene.mp4 a scene.tsv says where the finger is and what the camera looks at, for tools/promo.
 */
@OptIn(ExperimentalTestApi::class)
class PromoVideo {
    private val out = System.getenv("PROMO_DIR").orEmpty()

    private val ui = object : PlatformUi {
        override val version = "1.2.0"
        override val installKind = com.simpleelektrocad.core.update.Updates.Kind.SETUP_EXE
        override fun openUrl(url: String) {}
        override fun toast(text: String, long: Boolean) {}
        override fun save(fileName: String, mime: String, write: (OutputStream) -> Unit) {}
        override fun openText(onText: (String) -> Unit) {}
        override fun openFile(title: String, pattern: String, onFile: (String, () -> ByteArray) -> Unit) {}
        override fun jpeg(bytes: ByteArray, maxSide: Int) = ""
        override fun pickPhoto(onPhoto: (Photo) -> Unit) {}
        override val takePhoto: ((onPhoto: (Photo) -> Unit) -> Unit)? = null
    }

    private inner class Film(val t: ComposeUiTest, name: String) {
        private val log = StringBuilder()
        private val pipe: Process = ProcessBuilder(
            "ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "bgra", "-s", "${W}x$H", "-r", "$FPS", "-i", "-",
            "-c:v", "libx264", "-preset", "ultrafast", "-crf", "6", "-pix_fmt", "yuv444p", "$out/$name.mp4",
        ).redirectErrorStream(true).redirectOutput(File(out, "$name.log")).start()
        private val tsv = File(out, "$name.tsv")
        private var frame = 0
        private var last = ByteArray(0)

        /** [n] frames; the picture is taken only while something can still move, then the last one is repeated. */
        fun roll(n: Int, moving: Int = 14) = repeat(n) { i ->
            t.mainClock.advanceTimeBy(1000L / FPS, ignoreFrameDuration = true)
            if (i < moving || last.isEmpty()) {
                val bmp = t.onAllNodes(isRoot()).onFirst().captureToImage().asSkiaBitmap()
                last = bmp.readPixels(org.jetbrains.skia.ImageInfo(W, H, org.jetbrains.skia.ColorType.BGRA_8888, org.jetbrains.skia.ColorAlphaType.PREMUL), W * 4)!!
            }
            pipe.outputStream.write(last); frame++
        }

        fun finger(p: Offset) { log.append("$frame\tfinger\t${p.x / W}\t${p.y / H}\n") }
        /** The camera goes to ([x], [y]) (parts of the window) at [zoom] times. */
        fun camera(x: Double, y: Double, zoom: Double) { log.append("$frame\tcamera\t$x\t$y\t$zoom\n") }

        fun tap(node: SemanticsNodeInteraction, wait: Int = 14, moving: Int = 14) {
            finger(node.fetchSemanticsNode().boundsInWindow.center); roll(18, 1)
            log.append("$frame\tpress\n"); node.performClick(); roll(wait, moving)
        }

        fun tapAt(p: Offset, wait: Int = 14) {
            finger(p); roll(16, 1); log.append("$frame\tpress\n")
            t.onAllNodes(isRoot()).onFirst().performTouchInput { click(p) }
            t.mainClock.advanceTimeBy(500); roll(wait)
        }

        fun end() { pipe.outputStream.close(); check(pipe.waitFor() == 0) { "ffmpeg" }; tsv.writeText(log.toString()) }
    }

    private fun scene(name: String, example: Int?, before: ComposeUiTest.(AppViewModel) -> Unit = {}, act: ComposeUiTest.(Film, AppViewModel) -> Unit) {
        if (out.isBlank()) return
        File(out).mkdirs()
        val vm = AppViewModel(kotlin.io.path.createTempDirectory("promo").toFile(), MemorySettings().apply { putString("lang", "nl") }) { ClaudeEngine(it) }
        if (example != null) vm.loadExample(example) else vm.newProject()
        runDesktopComposeUiTest(W, H) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f), LocalPlatform provides ui, LocalLifecycleOwner provides Resumed) {
                    com.simpleelektrocad.app.ui.ElektroTheme { App(vm) }
                }
            }
            waitForIdle(); before(vm); waitForIdle()
            mainClock.autoAdvance = false
            val film = Film(this, name)
            act(film, vm); film.end()
        }
    }

    private fun ComposeUiTest.tab(ru: String) = onAllNodes(hasText(tr(ru)) and isSelectable()).onFirst()
    private fun ComposeUiTest.button(ru: String) = onNode(hasText(tr(ru)) and hasClickAction())

    @Test
    fun describe() = scene("s2", null, {
        tab("ИИ").performClick(); waitForIdle()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText(tr("Применить (офлайн)"))); waitForIdle()
    }) { film, _ ->
        film.camera(.5, .55, 1.35)
        val field = onAllNodes(hasSetTextAction()).onFirst()
        film.tap(field, 3)
        for (part in "Keuken: 6 stopcontacten, oven, kookplaat; Living: 5 stopcontacten, 2 lichtpunten".chunked(2)) { field.performTextInput(part); film.roll(1) }
        film.roll(5)
        film.tap(button("Применить (офлайн)"), 12)
        film.camera(.5, .5, 1.0)
        film.tap(tab("Схема"), 30)
        film.camera(.45, .5, 1.45); film.roll(60, 1)
    }

    @Test
    fun edit() = scene("s3", 3) { film, vm ->
        film.roll(8)
        film.tap(onAllNodes(hasText("-F1", substring = true) and hasClickAction()).onFirst(), 16)
        film.camera(.72, .4, 1.4)
        val minus = onAllNodesWithText("−").let { if (it.fetchSemanticsNodes().isEmpty()) onAllNodesWithText("–") else it }
        film.tap(minus.onLast(), 22)
        film.tap(onAllNodesWithText("+").onLast(), 60)
    }

    /** Where a point of the plan (in metres) is in the window: the sheet is fitted into the free part between the panels. */
    private fun ComposeUiTest.onPlan(vm: AppViewModel, x: Double, y: Double): Offset {
        val box = onNodeWithTag("drawing").fetchSemanticsNode().boundsInWindow
        val (drawing, sheet) = PlanLayout().sheet(vm.project.value, vm.project.value.plan.levels.single(), null)
        val k = minOf(box.width / drawing.width, box.height / drawing.height)
        val (px, py) = sheet.toSheet(x, y)
        return Offset(box.left + (box.width - drawing.width * k) / 2 + px * k, box.top + (box.height - drawing.height * k) / 2 + py * k)
    }

    @Test
    fun place() = scene("s4", 3, {
        // the new sockets go to the existing circuit of the living room
        tab("План").performClick(); waitForIdle()
        val tile = onAllNodes(hasText(tr(BlockType.STOPCONTACT.ru)) and hasClickAction()).onLast()
        tile.performClick(); waitForIdle()
        onAllNodes(hasText("(+ ", substring = true) and hasClickAction()).onFirst().performClick(); waitForIdle()
        onAllNodes(hasText("-F2", substring = true) and hasClickAction()).onLast().performClick(); waitForIdle()
        onNode(hasText(tr("Выбор")) and hasClickAction()).performClick()
    }) { film, vm ->
        film.camera(.33, .5, 1.25)
        film.tap(onAllNodes(hasText(tr(BlockType.STOPCONTACT.ru)) and hasClickAction()).onLast(), 10)
        film.camera(.41, .45, 1.8)
        film.tapAt(onPlan(vm, 6.0, 4.9), 10)
        film.tapAt(onPlan(vm, 9.7, 2.0), 10)
        film.tapAt(onPlan(vm, 3.6, 6.0), 60)
    }

    @Test
    fun cables() = scene("s5", 3, { vm ->
        tab("План").performClick(); waitForIdle(); button("Кабель").performScrollTo().performClick(); waitForIdle()
        repeat(6) { i ->
            onAllNodes(hasText("-F${i + 1}", substring = true) and hasClickAction()).onFirst().performScrollTo().performClick(); waitForIdle()
            onNodeWithContentDescription(tr("Удалить кабель")).performScrollTo().performClick(); waitForIdle()
        }
        onAllNodes(hasText("-F1", substring = true) and hasClickAction()).onFirst().performScrollTo().performClick(); waitForIdle()
    }) { film, _ ->
        film.camera(.6, .42, 1.25); film.roll(16)
        film.tap(button("Проложить"), 30)
        film.tap(button("Проложить все"), 70)
    }

    @Test
    fun board() = scene("s6", 3) { film, _ ->
        film.roll(6); film.tap(tab("Щит"), 18); film.camera(.42, .42, 1.5); film.roll(60, 1)
    }

    @Test
    fun check() = scene("s7", 2) { film, _ ->
        film.camera(.45, .5, 1.3); film.roll(26)
        film.camera(.5, .5, 1.0)
        film.tap(tab("ИИ"), 3)
        val list = onNode(hasScrollToNodeAction())
        mainClock.autoAdvance = true // scrolling to a node waits for the clock
        list.performScrollToNode(hasText(tr("Проверка по AREI")))
        list.performMouseInput { moveTo(center); repeat(5) { scroll(1f) } }; waitForIdle()
        mainClock.autoAdvance = false
        film.roll(12); film.camera(.5, .45, 1.35); film.roll(40, 1)
        film.tap(onNodeWithText(tr("  Исправить всё автоматически")), 30)
        film.camera(.5, .5, 1.0); film.tap(tab("Схема"), 60)
    }

    private companion object { const val W = 2560; const val H = 1440; const val FPS = 30 }
}
