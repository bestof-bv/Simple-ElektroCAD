package com.simpleelektrocad.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.simpleelektrocad.app.ai.ClaudeEngine
import com.simpleelektrocad.core.i18n.label
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.model.CircuitLines
import com.simpleelektrocad.core.model.PlanUnderlay
import com.simpleelektrocad.core.model.Underlays
import com.simpleelektrocad.core.model.descendants
import com.simpleelektrocad.core.render.Shape
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The architect's plan under a level, circuit lines, and the schema and the plan side by side: with the real screens. */
@OptIn(ExperimentalTestApi::class)
class UnderlayScreenTest {
    private var file: Pair<String, ByteArray>? = null
    private val messages = mutableListOf<String>()
    private val ui = object : PlatformUi {
        private val real = DesktopPlatform({ null }) {}
        override val version = "test"
        override val installKind = com.simpleelektrocad.core.update.Updates.Kind.SETUP_EXE
        override fun openUrl(url: String) {}
        override fun toast(text: String, long: Boolean) { messages += text }
        override fun save(fileName: String, mime: String, write: (OutputStream) -> Unit) {}
        override fun openText(onText: (String) -> Unit) {}
        override fun openFile(title: String, pattern: String, onFile: (String, () -> ByteArray) -> Unit) { file?.let { (n, b) -> onFile(n) { b } } }
        override fun jpeg(bytes: ByteArray, maxSide: Int) = real.jpeg(bytes, maxSide)
        override fun pickPhoto(onPhoto: (Photo) -> Unit) {}
        override val takePhoto: ((onPhoto: (Photo) -> Unit) -> Unit)? = null
    }

    /** A house of 10 × 8 m with an inner wall, in millimetres. */
    private val dxf = buildString {
        fun g(vararg v: Any) = v.toList().chunked(2).forEach { append(it[0]).append('\n').append(it[1]).append('\n') }
        g(0, "SECTION", 2, "HEADER", 9, "\$INSUNITS", 70, 4, 0, "ENDSEC", 0, "SECTION", 2, "ENTITIES")
        for ((x1, y1, x2, y2) in listOf(listOf(0, 0, 10000, 0), listOf(10000, 0, 10000, 8000), listOf(10000, 8000, 0, 8000), listOf(0, 8000, 0, 0), listOf(4000, 0, 4000, 8000)))
            g(0, "LINE", 8, "MUREN", 10, x1, 20, y1, 11, x2, 21, y2)
        g(0, "CIRCLE", 8, "MEUBELS", 10, 7000, 20, 4000, 40, 800, 0, "ENDSEC", 0, "EOF")
    }.toByteArray()

    private fun png(): ByteArray {
        val img = BufferedImage(1000, 800, BufferedImage.TYPE_INT_ARGB)
        img.createGraphics().apply { color = java.awt.Color.BLACK; stroke = java.awt.BasicStroke(12f); drawRect(50, 50, 900, 700); drawLine(400, 50, 400, 750); dispose() }
        return ByteArrayOutputStream().also { ImageIO.write(img, "png", it) }.toByteArray()
    }

    private fun app(example: Int? = null, w: Int = 1280, h: Int = 800, block: ComposeUiTest.(AppViewModel) -> Unit) {
        val vm = AppViewModel(kotlin.io.path.createTempDirectory("underlay").toFile(), MemorySettings()) { ClaudeEngine(it) }
        if (example != null) vm.loadExample(example) else vm.addLevel("Gelijkvloers")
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
    private fun ComposeUiTest.press(name: String) { onAllNodes(hasText(tr(name)) and hasClickAction()).onFirst().performScrollTo().performClick(); waitForIdle() }
    private fun ComposeUiTest.tap(x: Float, y: Float) { onAllNodes(isRoot()).onFirst().performTouchInput { click(Offset(x, y)) }; mainClock.advanceTimeBy(600); waitForIdle() }

    private fun ComposeUiTest.shot(name: String) {
        val dir = System.getenv("WIDE_SHOTS") ?: return
        val png = org.jetbrains.skia.Image.makeFromBitmap(onAllNodes(isRoot()).onFirst().captureToImage().asSkiaBitmap()).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes
        File(dir).mkdirs(); File(dir, "$name.png").writeBytes(png)
    }

    private fun underlay(vm: AppViewModel) = vm.project.value.plan.levels.first().underlay
    private fun ComposeUiTest.load(vm: AppViewModel, name: String, bytes: ByteArray): PlanUnderlay {
        file = name to bytes
        press("Подложка"); press("Загрузить план")
        waitUntil(timeoutMillis = 10_000) { underlay(vm) != null || messages.isNotEmpty() }
        waitForIdle()
        return assertNotNull(underlay(vm), "$messages")
    }

    @Test
    fun dxfIsLoadedMovedAndTraced() = app { vm ->
        tab("План")
        val u = load(vm, "huis.dxf", dxf)
        shot("underlay_dxf")
        assertEquals(10.0, u.w, 1e-6); assertEquals(listOf("MEUBELS", "MUREN"), u.layers.map { it.name })
        // hiding a layer
        press("MEUBELS"); assertTrue(underlay(vm)!!.layers.first { it.name == "MEUBELS" }.hidden)
        // dragging moves the plan, as one undo step
        onAllNodes(isRoot()).onFirst().performTouchInput { swipe(Offset(500f, 350f), Offset(560f, 350f), 300) }; waitForIdle()
        assertTrue(underlay(vm)!!.x > u.x + 0.5, "${underlay(vm)!!.x}")
        assertEquals(u.y, underlay(vm)!!.y, 0.05)
        vm.undo(); waitForIdle(); assertEquals(u.x, underlay(vm)!!.x, 1e-9)
        // two corners make a room
        press("Обвести комнату")
        tap(480f, 300f); shot("underlay_trace_first"); tap(620f, 420f)
        val room = vm.project.value.plan.levels.first().rooms.single()
        assertTrue(room.w > 0.5 && room.h > 0.5)
        shot("underlay_traced")
    }

    @Test
    fun pictureGetsItsScaleFromTwoPoints() = app { vm ->
        tab("План")
        val u = load(vm, "plan.png", png())
        assertNotNull(u.image); assertEquals(15.0, u.w, 0.01); assertEquals(12.0, u.h, 0.05)
        press("Масштаб по двум точкам")
        tap(450f, 350f); tap(650f, 350f); shot("underlay_scale")
        onAllNodes(hasSetTextAction()).onLast().performTextInput("3"); waitForIdle()
        // a dialog does not scroll
        onAllNodes(hasText(tr("Применить")) and hasClickAction()).onFirst().performClick(); waitForIdle()
        val c = underlay(vm)!!
        // 200 px of a 1:75 sheet were 8,49 m
        assertEquals(3 / 8.49, c.scale, 0.01)
        // the plan is a file away from the sheet: printed only when asked, and small enough to send
        val p = vm.project.value.let { Underlays.set(it, it.plan.levels[0].id, c.copy(print = true)) }.let { com.simpleelektrocad.core.model.Plans.addRoom(it, it.plan.levels[0].id, "Keuken", 4.0, 3.0).first }
        val sheets = Exports.sheets(p)
        assertTrue(sheets.any { d -> d.shapes.any { it is Shape.Underlay } })
        val pdf = ByteArrayOutputStream().also { Pdf.write(sheets, it) }
        assertTrue(pdf.toByteArray().decodeToString().contains("DCTDecode"), "the picture is in the PDF as a JPEG")
        System.getenv("WIDE_SHOTS")?.let { File(it).mkdirs(); File(it, "underlay.pdf").writeBytes(pdf.toByteArray()) }
        shot("underlay_picture")
    }

    @Test
    fun dwgIsRefusedWithAReason() = app { vm ->
        tab("План"); file = "huis.dwg" to "AC1032xxxxxxxx".toByteArray()
        press("Подложка"); press("Загрузить план")
        waitUntil(timeoutMillis = 10_000) { messages.isNotEmpty() }
        assertTrue("DXF" in messages.single()); assertEquals(null, underlay(vm))
    }

    @Test
    fun circuitLines() = app(3) { vm ->
        tab("План"); press("Все"); assertEquals(CircuitLines.ALL, vm.project.value.plan.circuitLines); shot("lines_all")
        press("Активная"); press("Линии"); shot("lines_active")
        assertEquals(CircuitLines.ACTIVE, vm.project.value.plan.circuitLines)
    }

    /** What is selected in one half shows in the other. */
    @Test
    fun sideBySide() = app(3) { vm ->
        tab("Рядом"); shot("split")
        val schema = onNodeWithTag("split_schema").fetchSemanticsNode().boundsInWindow; val plan = onNodeWithTag("split_plan").fetchSemanticsNode().boundsInWindow
        assertTrue(schema.width > 600 && plan.left >= schema.right, "$schema $plan")
        val item = vm.project.value.plan.levels.first().items.last { vm.project.value.findBlock(it.blockId)?.type == com.simpleelektrocad.core.model.BlockType.STOPCONTACT }
        vm.select(item.blockId); waitForIdle(); shot("split_selected")
        // the plan has its panel for the device open
        assertTrue(onAllNodesWithText(tr("На схеме")).fetchSemanticsNodes().isNotEmpty())
    }

    /** Every device of the plan opens the sheet of the schema it is on, never the plan again. */
    @Test
    fun sideBySideKeepsTheSchemaOnTheLeft() = app(3) { vm ->
        tab("Рядом")
        for (item in vm.project.value.plan.levels.first().items) {
            vm.select(item.blockId); waitForIdle()
            val sheet = vm.currentSheet!!()
            assertTrue(sheet.hitBoxes.any { it.blockId == item.blockId }, "${vm.project.value.findBlock(item.blockId)?.type} is not on ${sheet.title}")
            assertTrue(sheet.shapes.none { it is Shape.Text && it.text.startsWith("SITUATIESCHEMA — ") })
        }
        val lamp = vm.project.value.plan.levels.first().items.first { vm.project.value.findBlock(it.blockId)?.type == com.simpleelektrocad.core.model.BlockType.LICHTPUNT }
        vm.select(lamp.blockId); waitForIdle(); shot("split_lamp")
    }

    /** An ordinary switch becomes a two-way one in its panel; the second one, put on the plan, gets the same lights and numbers. */
    @Test
    fun ordinarySwitchBecomesTwoWay() = app(3) { vm ->
        val two = com.simpleelektrocad.core.model.BlockType.WISSELSCHAKELAAR
        val sw = vm.project.value.root.descendants().first { it.type == com.simpleelektrocad.core.model.BlockType.SCHAKELAAR && it.room == "Living" }
        fun name(id: String) = com.simpleelektrocad.core.model.Numbering.compute(vm.project.value.root)[id]
        val before = name(sw.id)
        tab("Рядом"); vm.select(sw.id); waitForIdle(); shot("switch_before")
        // the field is in the panel of the schema and in the one of the plan
        assertEquals(2, onAllNodesWithText(tr("Тип аппарата")).fetchSemanticsNodes().size)
        onAllNodes(hasText(com.simpleelektrocad.core.model.BlockType.SCHAKELAAR.label) and hasClickAction()).onFirst().performClick(); waitForIdle()
        onAllNodes(hasText(two.label) and hasClickAction()).onLast().performClick(); waitForIdle()
        assertEquals(two, vm.project.value.findBlock(sw.id)?.type); assertEquals(before, name(sw.id))
        val level = vm.project.value.plan.levels.first(); val circuit = vm.project.value.root.descendants().last { k -> k.children.any { it.id == sw.id } }
        assertTrue(vm.placeItem(level.id, circuit.id, two, 9.9, 2.3))
        val second = vm.project.value.plan.levels.first().items.last().blockId
        vm.select(second); waitForIdle(); shot("switch_after")
        assertEquals(before, name(second)); assertEquals(before, name(sw.id)); assertTrue('.' in before!!)
    }

    @Test
    fun panelsChangeTheLoad() = app(4) { vm ->
        fun block(t: com.simpleelektrocad.core.model.BlockType) = vm.project.value.root.descendants().first { it.type == t }
        val panels = block(com.simpleelektrocad.core.model.BlockType.ZONNEPANELEN)
        val before = block(com.simpleelektrocad.core.model.BlockType.OMVORMER).effectivePowerW
        vm.select(panels.id); waitForIdle(); shot("split_panels")
        repeat(6) { vm.stepPanels(panels.id, 1) }; waitForIdle(); shot("split_panels_more")
        assertTrue(block(com.simpleelektrocad.core.model.BlockType.OMVORMER).effectivePowerW > before)
    }

    /** Turned upright there is no room for two halves: the plan stays. */
    @Test
    fun noSideBySideOnAPhone() = app(3, 412, 880) {
        assertEquals(0, onAllNodesWithText(tr("Рядом")).fetchSemanticsNodes().size)
        tab("План"); press("Подложка"); shot("phone_underlay")
    }

    /** Many changes in a row with a large plan in the project: the file on disk is whole and is the last version. */
    @Test
    fun projectFileIsWholeAfterManyChanges() {
        val dir = kotlin.io.path.createTempDirectory("save").toFile()
        val vm = AppViewModel(dir, MemorySettings()) { ClaudeEngine(it) }
        val level = vm.addLevel("Gelijkvloers")
        vm.importJson(com.simpleelektrocad.core.io.ProjectJson.encode(Underlays.set(vm.project.value, level, PlanUnderlay("plan.jpg", 0.0, 0.0, 10.0, 8.0, image = "A".repeat(4_000_000)))))
        for (i in 1..40) vm.renameLevel(level, "Verdieping $i")
        fun saved() = runCatching { com.simpleelektrocad.core.io.ProjectJson.decode(File(dir, "project.json").readText()) }.getOrNull()
        val until = System.currentTimeMillis() + 20_000
        while (saved() != vm.project.value && System.currentTimeMillis() < until) Thread.sleep(50)
        assertEquals("Verdieping 40", saved()?.plan?.levels?.single()?.name)
        assertEquals(listOf("project.json"), dir.list()!!.toList())
    }
}
