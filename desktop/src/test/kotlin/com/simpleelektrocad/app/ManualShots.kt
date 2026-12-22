package com.simpleelektrocad.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.simpleelektrocad.app.ai.ClaudeEngine
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.walk
import java.io.File
import java.io.OutputStream
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import kotlin.test.Test
import com.simpleelektrocad.core.i18n.tr

/**
 * Screenshots of the app for the user manual (docs/img). Off in normal test runs:
 * ./gradlew :desktop:test --tests '*ManualShots*' -PmanualShots=docs/img
 */
@OptIn(ExperimentalTestApi::class)
class ManualShots {
    private val out = System.getProperty("manualShots").orEmpty()
    /** Interface language of the screenshots: ru (docs/img) or nl (docs/img/nl). */
    private val lang = System.getProperty("manualLang").orEmpty().ifBlank { "ru" }

    private val ui = object : PlatformUi {
        override val version = "1.0.1"
        override val installKind = com.simpleelektrocad.core.update.Updates.Kind.SETUP_EXE
        override fun openUrl(url: String) {}
        override fun toast(text: String, long: Boolean) {}
        override fun save(fileName: String, mime: String, write: (OutputStream) -> Unit) {}
        override fun openText(onText: (String) -> Unit) {}
        override fun pickPhoto(onPhoto: (Photo) -> Unit) {}
        override val takePhoto: ((onPhoto: (Photo) -> Unit) -> Unit)? = null
    }

    private fun save(node: SemanticsNodeInteraction, name: String) {
        val bmp = node.captureToImage().asSkiaBitmap()
        val png = Image.makeFromBitmap(bmp).encodeToData(EncodedImageFormat.PNG)!!.bytes
        val dir = File(out).let { if (it.isAbsolute) it else File("../$out") } // tests run in desktop/
        File(dir.apply { mkdirs() }, "$name.png").writeBytes(png)
    }

    /** Phone-sized window (412 × 892 dp at density 2) with the whole app. */
    private fun shots(
        example: Int?, density: Float = 2f, w: Int = 824, h: Int = 1784,
        pro: com.simpleelektrocad.core.pro.ProConfig = com.simpleelektrocad.core.pro.ProConfig("", ""),
        prefs: Map<String, String> = emptyMap(),
        block: androidx.compose.ui.test.ComposeUiTest.(AppViewModel, (String) -> Unit) -> Unit,
    ) {
        if (out.isBlank()) return
        val settings = MemorySettings().apply { putString("lang", lang); prefs.forEach { (k, v) -> putString(k, v) } }
        val vm = AppViewModel(kotlin.io.path.createTempDirectory("shots").toFile(), settings, pro) { ClaudeEngine(it) }
        if (example != null) vm.loadExample(example) else vm.newProject()
        runDesktopComposeUiTest(w, h) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(density)) {
                    com.simpleelektrocad.app.ui.ElektroTheme {
                        CompositionLocalProvider(LocalPlatform provides ui, LocalLifecycleOwner provides Resumed) { App(vm) }
                    }
                }
            }
            waitForIdle()
            block(vm) { name -> waitForIdle(); save(onAllNodes(isRoot()).onFirst(), name) }
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.dialog(name: String) {
        waitForIdle()
        val roots = onAllNodes(isRoot()).fetchSemanticsNodes()
        save(onAllNodes(isRoot())[roots.size - 1], name)
    }

    @Test
    fun startAndMenu() = shots(null) { _, shot ->
        shot("01_start")
        onNodeWithContentDescription(tr("Меню")).performClick()
        dialog("02_menu")
    }

    @Test
    fun projectProperties() = shots(0) { _, _ ->
        onNodeWithContentDescription(tr("Меню")).performClick(); waitForIdle()
        onNodeWithText(tr("Свойства проекта")).performClick()
        dialog("03_project")
        onNodeWithText("BTW-nummer").performScrollTo()
        dialog("03b_project_installer")
    }

    @Test
    fun examples() = shots(null) { _, shot ->
        onNodeWithContentDescription(tr("Меню")).performClick(); waitForIdle()
        onNodeWithText(tr("Примеры схем")).performClick()
        dialog("04_examples")
    }

    @Test
    fun houseWithPlan() = shots(3) { vm, shot ->
        shot("05_schema")
        val breaker = vm.project.value.root.walk().first { it.type == BlockType.AUTOMAAT && it.children.isNotEmpty() }
        vm.select(breaker.id)
        shot("06_schema_edit")
        vm.select(null)
        onNodeWithText(tr("Блоки")).performClick(); shot("07_blocks")
        onNodeWithText(tr("План")).performClick(); shot("08_plan")
        onNodeWithText(tr("Щит")).performClick(); shot("09_board")
        onAllNodesWithText(tr("ИИ")).onFirst().performClick(); shot("10_ai")
    }

    @Test
    fun withErrors() = shots(2) { _, shot ->
        onAllNodesWithText(tr("ИИ")).onFirst().performClick(); waitForIdle()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText(tr("Проверка по AREI"))); shot("11_ai_errors")
        onNodeWithText(tr("Схема")).performClick(); shot("12_schema_errors")
    }

    /** A stand-in PRO server that answers /status with [status] (JSON), so the shots need no network. */
    private fun proServer(status: String): Pair<com.sun.net.httpserver.HttpServer, com.simpleelektrocad.core.pro.ProConfig> {
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { ex ->
            val body = status.toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(200, body.size.toLong()); ex.responseBody.use { it.write(body) }
        }
        server.start()
        return server to com.simpleelektrocad.core.pro.ProConfig("http://127.0.0.1:${server.address.port}", "anon")
    }

    private val plan = "\"price\":\"12.09\",\"priceExcl\":\"9.99\",\"vatRate\":21,\"currency\":\"EUR\",\"interval\":\"1 month\""

    private fun proShot(name: String, status: String, prefs: Map<String, String>) {
        val (server, config) = proServer(status)
        try {
            shots(null, pro = config, prefs = prefs) { _, _ ->
                onNodeWithContentDescription(tr("Меню")).performClick(); waitForIdle()
                onNodeWithText("PRO").performClick(); waitForIdle()
                Thread.sleep(500); waitForIdle()
                dialog(name)
            }
        } finally { server.stop(0) }
    }

    @Test
    fun proSignIn() = proShot("18_pro", "{\"signedIn\":false,\"active\":false,$plan}", emptyMap())

    @Test
    fun proActive() = proShot(
        "19_pro_active",
        "{\"signedIn\":true,\"email\":\"anna@example.com\",\"active\":true,\"status\":\"active\",\"until\":\"2027-01-21T10:00:00Z\",\"renews\":true,\"aiTokens\":48250,$plan}",
        mapOf("pro_access" to "a", "pro_refresh" to "r", "pro_expires" to (System.currentTimeMillis() + 3_600_000).toString(), "pro_email" to "anna@example.com"),
    )

    @Test
    fun language() = shots(3) { _, _ ->
        onNodeWithContentDescription(tr("Меню")).performClick(); waitForIdle()
        onNodeWithText("Язык · Taal · Langue · Language").performClick()
        dialog("17_language")
    }

    /** The grouped picker: the groups, then the sockets; and a locked plan. */
    @Test
    fun pickerAndLock() = shots(3) { vm, shot ->
        onNodeWithText(tr("План")).performClick(); waitForIdle()
        vm.setLocked(vm.project.value.plan.levels.single().id, null, true)
        onNodeWithText(tr("Закрепить всё")).performScrollTo(); shot("20_plan_locked")
        onNodeWithText(tr("Поставить")).performScrollTo().performClick(); waitForIdle()
        onNode(hasText(tr("Розетка"), substring = true) and androidx.compose.ui.test.hasClickAction()).performClick(); waitForIdle()
        shot("21_picker_groups")
        // the hint under the plan names the list too: take the entry that can be tapped
        onNode(hasText(tr("Розетки"), substring = true) and androidx.compose.ui.test.hasClickAction()).performClick(); waitForIdle()
        shot("22_picker_sockets")
    }

    /** Solar panels, battery and charging point; the ready-made groups in the menu of a board. */
    @Test
    fun solar() = shots(4) { vm, shot ->
        onNodeWithText(tr("Блоки")).performClick(); waitForIdle()
        val root = vm.project.value.root
        onAllNodesWithText(tr("Блоки")).onFirst().assertExists()
        shot("23_solar_blocks")
        onAllNodesWithContentDescription(tr("Добавить")).onFirst().performClick(); waitForIdle()
        onNodeWithText(tr("Готовые узлы со своим УЗО"), substring = true).performClick(); waitForIdle()
        shot("24_kits")
        check(root.children.size == 3)
    }

    @Test
    fun desktopWindow() = shots(3, density = 1f, w = 1280, h = 860) { vm, shot ->
        shot("13_windows")
        onNodeWithText(tr("План")).performClick(); shot("14_windows_plan")
        onNodeWithText(tr("Щит")).performClick(); shot("15_windows_board")
        onNodeWithText(tr("Блоки")).performClick(); shot("16_windows_blocks")
    }
}
