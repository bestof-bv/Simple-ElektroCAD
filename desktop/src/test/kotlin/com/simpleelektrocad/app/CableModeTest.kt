package com.simpleelektrocad.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.simpleelektrocad.app.ai.ClaudeEngine
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.model.CableRoutes
import com.simpleelektrocad.core.model.PlanLayer
import com.simpleelektrocad.core.model.circuits
import com.simpleelektrocad.core.model.walk
import com.simpleelektrocad.core.render.PlanLayout
import java.io.File
import java.io.OutputStream
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lays a cable on the plan the way a user does: taps on devices, drags the line, takes the length over. */
@OptIn(ExperimentalTestApi::class)
class CableModeTest {
    private val toasts = mutableListOf<String>()
    private val ui = object : PlatformUi {
        override val version = "test"
        override val installKind = com.simpleelektrocad.core.update.Updates.Kind.SETUP_EXE
        override fun openUrl(url: String) {}
        override fun toast(text: String, long: Boolean) { toasts += text }
        override fun save(fileName: String, mime: String, write: (OutputStream) -> Unit) {}
        override fun openText(onText: (String) -> Unit) {}
        override fun openFile(title: String, pattern: String, onFile: (String, () -> ByteArray) -> Unit) {}
        override fun jpeg(bytes: ByteArray, maxSide: Int) = ""
        override fun pickPhoto(onPhoto: (Photo) -> Unit) {}
        override val takePhoto: ((onPhoto: (Photo) -> Unit) -> Unit)? = null
    }

    @Test
    fun tapDragAndTakeOverTheLength() {
        val vm = AppViewModel(kotlin.io.path.createTempDirectory("cable").toFile(), MemorySettings()) { ClaudeEngine(it) }
        vm.loadExample(3)
        val first = vm.project.value.root.circuits().first().id
        fun measure() = CableRoutes.measure(vm.project.value, first)
        runDesktopComposeUiTest(1280, 860) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f), LocalPlatform provides ui, LocalLifecycleOwner provides Resumed) {
                    com.simpleelektrocad.app.ui.ElektroTheme { App(vm) }
                }
            }
            onAllNodes(hasText(tr("План")) and isSelectable()).onLast().performClick(); waitForIdle()
            onNode(hasText(tr("Кабель")) and hasClickAction()).performScrollTo().performClick(); waitForIdle()
            onNodeWithContentDescription(tr("Удалить кабель")).performScrollTo().performClick(); waitForIdle()
            assertNull(measure())

            // socket A.4 of the circuit, then the oven of another one
            fun device(circuit: Int, n: Int): Offset {
                val lv = vm.project.value.plan.levels.single()
                val ids = vm.project.value.root.circuits()[circuit].walk().map { it.id }.toSet()
                val item = lv.items.filter { it.blockId in ids }[n]
                return onPlan(vm, first, item.x, item.y)
            }
            touch { click(device(0, 3)) }
            assertEquals(3, assertNotNull(measure()).missing)
            touch { click(device(3, 0)) }
            assertEquals(listOf(tr("Этот аппарат на другой линии. Выберите её в списке линий.")), toasts)
            assertEquals(3, measure()!!.missing)

            // pulling the line makes the cable longer
            val before = measure()!!.farthestM
            val lvl = vm.project.value.plan.levels.single()
            assertEquals(0, CableRoutes.holes(lvl, first), "through the doorways")
            val (a, b) = CableRoutes.ofCircuit(lvl, first).single().points.map { CableRoutes.at(lvl, it) }.zipWithNext().maxBy { (a, b) -> abs(a.first - b.first) }
            val grip = onPlan(vm, first, (a.first + b.first) / 2, a.second)
            touch { down(grip); repeat(20) { moveBy(Offset(0f, 4f)) }; up() }
            assertTrue(measure()!!.farthestM > before + 0.3, "$before → ${measure()!!.farthestM}")

            val m = measure()!!.farthestM
            onNode(hasText(tr("Записать {0} м в схему", m.toString().removeSuffix(".0").replace('.', ',')))).performScrollTo().performClick(); waitForIdle()
            assertEquals(m, vm.project.value.findBlock(first)!!.cableLengthM)
            onNode(hasText(tr("Проложить"))).performClick(); waitForIdle()
            assertEquals(0, measure()!!.missing)
        }
    }

    /** The power cables and the wires behind the switches are designed each on their own sheet. */
    @Test
    fun lightingOnItsOwnSheet() {
        val vm = AppViewModel(kotlin.io.path.createTempDirectory("light").toFile(), MemorySettings()) { ClaudeEngine(it) }
        vm.loadExample(3)
        fun level() = vm.project.value.plan.levels.single()
        fun runs(layer: PlanLayer) = CableRoutes.part(vm.project.value, level(), layer).map { it.points }
        val power = runs(PlanLayer.POWER); val light = runs(PlanLayer.LIGHT)
        runDesktopComposeUiTest(1280, 860) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f), LocalPlatform provides ui, LocalLifecycleOwner provides Resumed) {
                    com.simpleelektrocad.app.ui.ElektroTheme { App(vm) }
                }
            }
            onAllNodes(hasText(tr("План")) and isSelectable()).onLast().performClick(); waitForIdle()
            onNode(hasText(tr("Кабель")) and hasClickAction()).performScrollTo().performClick(); waitForIdle()
            onNode(hasText(tr("Свет"))).performScrollTo().performClick(); waitForIdle()
            // the first circuit with switches comes up by itself; its wires go, the power cable stays
            onNodeWithContentDescription(tr("Удалить кабель")).performScrollTo().performClick(); waitForIdle()
            assertEquals(emptyList(), runs(PlanLayer.LIGHT))
            assertEquals(power.toSet(), runs(PlanLayer.POWER).toSet())
            onNode(hasText(tr("Проложить все"))).performScrollTo().performClick(); waitForIdle()
            assertEquals(light.toSet(), runs(PlanLayer.LIGHT).toSet())
            assertEquals(power.toSet(), runs(PlanLayer.POWER).toSet())
        }
    }

    /** Where a point of the plan (in metres) is in the window: the sheet is fitted into the free part between the panels. */
    private fun ComposeUiTest.onPlan(vm: AppViewModel, cable: String, x: Double, y: Double): Offset {
        val box = onNodeWithTag("drawing").fetchSemanticsNode().boundsInWindow
        val (drawing, sheet) = PlanLayout().sheet(vm.project.value, vm.project.value.plan.levels.single(), null, cables = PlanLayout.CableView(cable))
        val k = minOf(box.width / drawing.width, box.height / drawing.height)
        val (px, py) = sheet.toSheet(x, y)
        return Offset(box.left + (box.width - drawing.width * k) / 2 + px * k, box.top + (box.height - drawing.height * k) / 2 + py * k)
    }

    private fun ComposeUiTest.touch(block: androidx.compose.ui.test.TouchInjectionScope.() -> Unit) {
        onAllNodes(isRoot()).onFirst().performTouchInput(block); mainClock.advanceTimeBy(600); waitForIdle()
    }
}
