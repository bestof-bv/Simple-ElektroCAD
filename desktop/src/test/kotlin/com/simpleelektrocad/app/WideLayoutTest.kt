package com.simpleelektrocad.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.simpleelektrocad.app.ai.ClaudeEngine
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.circuits
import com.simpleelektrocad.core.model.walk
import java.io.File
import java.io.OutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A tablet on its side (1280 × 800 dp): tools left, parameters right, the drawing free between them. */
@OptIn(ExperimentalTestApi::class)
class WideLayoutTest {
    private val ui = object : PlatformUi {
        override val version = "test"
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

    private fun app(w: Int = 1280, h: Int = 800, lang: String = "ru", block: ComposeUiTest.(AppViewModel) -> Unit) {
        val vm = AppViewModel(kotlin.io.path.createTempDirectory("wide").toFile(), MemorySettings().apply { putString("lang", lang) }) { ClaudeEngine(it) }
        vm.loadExample(3)
        runDesktopComposeUiTest(w, h) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f), LocalPlatform provides ui, LocalLifecycleOwner provides Resumed) {
                    com.simpleelektrocad.app.ui.ElektroTheme { App(vm) }
                }
            }
            waitForIdle(); block(vm)
        }
    }

    private fun ComposeUiTest.tab(name: String) { onAllNodes(hasText(tr(name)) and isSelectable()).onFirst().performClick(); waitForIdle() }
    private fun ComposeUiTest.bounds(text: String) = onNodeWithText(tr(text)).fetchSemanticsNode().boundsInWindow

    /** With WIDE_SHOTS set to a folder the screens are saved there to look at. */
    private fun ComposeUiTest.shot(name: String) {
        val dir = System.getenv("WIDE_SHOTS") ?: return
        val png = org.jetbrains.skia.Image.makeFromBitmap(onAllNodes(isRoot()).onFirst().captureToImage().asSkiaBitmap()).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes
        File(dir).mkdirs(); File(dir, "$name.png").writeBytes(png)
    }

    @Test
    fun panelsStandBesideTheDrawing() = app(lang = System.getenv("WIDE_LANG") ?: "ru") { vm ->
        shot("schema")
        val left = bounds("Инструменты"); val right = bounds("Параметры")
        assertTrue(right.left - left.left > 900, "tools at $left, parameters at $right")
        vm.select(vm.project.value.root.circuits().first().id); waitForIdle(); shot("schema_block")
        onNodeWithText(tr("Компоненты")).performClick(); waitForIdle(); shot("schema_palette")
        tab("План"); shot("plan")
        onNode(hasText(tr("Мебель")) and hasClickAction()).performScrollTo().performClick(); waitForIdle(); shot("plan_furniture")
        onNode(hasText(tr("Кабель")) and hasClickAction()).performScrollTo().performClick(); waitForIdle(); shot("plan_cable")
        // folding a panel away gives its place to the drawing
        onNodeWithContentDescription(tr("Скрыть: {0}", tr("Инструменты"))).performClick(); waitForIdle(); shot("plan_folded")
        assertEquals(0, onAllNodesWithText(tr("Инструменты")).fetchSemanticsNodes().size)
        tab("Щит"); shot("board")
        tab("Блоки"); shot("blocks")
        tab("ИИ"); shot("ai")
    }

    /** A tile and a tap on the plan put a device on it; the same tile again puts the tool down. */
    @Test
    fun placingFromThePalette() = app { vm ->
        fun switches() = vm.project.value.root.walk().count { it.type == BlockType.SCHAKELAAR }
        tab("План")
        onAllNodes(hasSetTextAction()).onFirst().performScrollTo().performTextInput("schakelaar"); waitForIdle()
        val tile = onAllNodes(hasText(BlockType.SCHAKELAAR.ru) and hasClickAction()).onFirst()
        tile.performScrollTo().performClick(); waitForIdle(); shot("plan_place")
        val before = switches()
        onAllNodes(isRoot()).onFirst().performTouchInput { click(Offset(480f, 330f)) }; mainClock.advanceTimeBy(600); waitForIdle()
        assertEquals(before + 1, switches())
        tile.performScrollTo().performClick(); waitForIdle()
        onAllNodes(isRoot()).onFirst().performTouchInput { click(Offset(480f, 330f)) }; mainClock.advanceTimeBy(600); waitForIdle()
        assertEquals(before + 1, switches()); shot("plan_selected")
    }

    /** Turned upright the same tablet has the panels above and below again. */
    @Test
    fun uprightKeepsThePhoneLayout() = app(800, 1280) {
        shot("upright")
        assertEquals(0, onAllNodesWithText(tr("Инструменты")).fetchSemanticsNodes().size)
    }

    /** A phone on its side just has the width: some drawing must stay free between the panels, and all of it when they fold. */
    @Test
    fun phoneOnItsSide() = app(880, 412) {
        tab("План"); shot("phone_side")
        fun drawing() = onNodeWithTag("drawing").fetchSemanticsNode().boundsInWindow
        assertTrue(drawing().width > 320, "${drawing()}")
        for (panel in listOf("Инструменты", "Параметры")) { onNodeWithContentDescription(tr("Скрыть: {0}", tr(panel))).performClick(); waitForIdle() }
        assertTrue(drawing().width > 780, "${drawing()}"); shot("phone_side_folded")
    }
}
