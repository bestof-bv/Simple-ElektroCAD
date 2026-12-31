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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.geometry.Offset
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
        override val version = "1.2.1"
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

    private fun save(node: SemanticsNodeInteraction, name: String) {
        val bmp = node.captureToImage().asSkiaBitmap()
        val png = Image.makeFromBitmap(bmp).encodeToData(EncodedImageFormat.PNG)!!.bytes
        val dir = File(out).let { if (it.isAbsolute) it else File("../$out") } // tests run in desktop/
        File(dir.apply { mkdirs() }, "$name.png").writeBytes(png)
        // where the numbered markers of the manual go: image, number, x, y, w, h as parts of the image
        val file = File(dir, "marks.tsv")
        val others = if (file.exists()) file.readLines().filter { it.isNotBlank() && !it.startsWith("$name\t") } else emptyList()
        file.writeText((others + marks.map { (n, r) -> (listOf(name, n) + r.map { "%.4f".format(java.util.Locale.ROOT, it) }).joinToString("\t") }).sorted().joinToString("\n", postfix = "\n"))
        marks.clear()
    }

    private val marks = mutableListOf<Pair<Int, List<Float>>>()
    private var width = 1f
    private var height = 1f

    /** Marker [n] of the manual on [node] in the next picture; the numbers are those of the steps in the text. */
    private fun mark(n: Int, node: SemanticsNodeInteraction) {
        val b = node.fetchSemanticsNode().boundsInWindow
        marks += n to listOf(b.left / width, b.top / height, b.width / width, b.height / height)
    }

    /** Marker on something drawn on the sheet (it has no node), as parts of the picture. */
    private fun markAt(n: Int, x: Float, y: Float) { marks += n to listOf(x, y, 0f, 0f) }

    private fun androidx.compose.ui.test.ComposeUiTest.tab(ru: String) = onAllNodes(hasText(tr(ru)) and isSelectable()).onLast()

    /** Zooms the sheet in by the mouse wheel around ([x], [y]), parts of the window. */
    private fun androidx.compose.ui.test.ComposeUiTest.zoom(times: Int, x: Float, y: Float) {
        onAllNodes(isRoot()).onFirst().performMouseInput {
            moveTo(Offset(x * width, y * height)); repeat(times) { scroll(-1f) }
        }
        waitForIdle()
    }

    /** Phone-sized window (412 × 892 dp at density 2) with the whole app. */
    private fun shots(
        example: Int?, density: Float = 2f, w: Int = 824, h: Int = 1784,
        pro: com.simpleelektrocad.core.pro.ProConfig = com.simpleelektrocad.core.pro.ProConfig("", ""),
        prefs: Map<String, String> = emptyMap(),
        block: androidx.compose.ui.test.ComposeUiTest.(AppViewModel, (String) -> Unit) -> Unit,
    ) {
        if (out.isBlank()) return
        width = w.toFloat(); height = h.toFloat(); marks.clear()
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
        zoom(6, .15f, .48f)
        mark(1, onNodeWithContentDescription(tr("Меню"))); markAt(2, .5f, .3f); mark(3, tab("Щит"))
        shot("01_start")
        mark(1, onNodeWithContentDescription(tr("Меню")))
        onNodeWithContentDescription(tr("Меню")).performClick(); waitForIdle()
        mark(2, onNodeWithText(tr("Примеры схем")))
        dialog("02_menu")
    }

    @Test
    fun projectProperties() = shots(0) { _, _ ->
        onNodeWithContentDescription(tr("Меню")).performClick(); waitForIdle()
        onNodeWithText(tr("Свойства проекта")).performClick(); waitForIdle()
        mark(2, onNodeWithText(tr("Название")))
        dialog("03_project")
        onNodeWithText(tr("Значение Ik max даёт сетевая компания (Fluvius, Sibelga, ORES, RESA).")).performScrollTo(); waitForIdle()
        mark(3, onNodeWithText(tr("Сеть и заземление"))); mark(4, onNodeWithText(tr("Сохранить")))
        dialog("03b_project_installer")
    }

    @Test
    fun examples() = shots(null) { _, _ ->
        onNodeWithContentDescription(tr("Меню")).performClick(); waitForIdle()
        onNodeWithText(tr("Примеры схем")).performClick(); waitForIdle()
        mark(3, onNodeWithText(com.simpleelektrocad.core.model.Examples.all[3].title, substring = true))
        dialog("04_examples")
    }

    @Test
    fun houseWithPlan() = shots(3) { vm, shot ->
        zoom(7, .12f, .48f)
        mark(1, tab("Схема")); shot("05_schema")
        val breaker = vm.project.value.root.walk().first { it.type == BlockType.AUTOMAAT && it.children.isNotEmpty() }
        vm.select(breaker.id); waitForIdle()
        mark(2, onNode(hasText("-F1", substring = true))); mark(3, onNodeWithText("20 A")); mark(4, onNode(hasText("ΔU", substring = true)))
        shot("06_schema_edit")
        vm.select(null); waitForIdle()
        tab("План").performClick(); waitForIdle(); zoom(4, .15f, .47f); shot("08_plan")
        tab("Щит").performClick(); waitForIdle(); zoom(4, .15f, .47f)
        mark(1, onNode(hasText("Gamma", substring = true)))
        shot("09_board")
    }

    /** The cable of the kitchen sockets on the plan, with its lengths. */
    @Test
    fun cables() = shots(3) { _, shot ->
        tab("План").performClick(); waitForIdle(); zoom(4, .15f, .3f)
        onNode(hasText(tr("Кабель")) and hasClickAction()).performScrollTo().performClick(); waitForIdle()
        mark(1, onNode(hasText(tr("Кабель")) and hasClickAction())); mark(2, onNode(hasText("-F1", substring = true)))
        mark(3, onNodeWithText(tr("Проложить")))
        shot("25_cable")
    }

    /** A circuit's + in the list, the groups, and the sockets. */
    @Test
    fun picker() = shots(3) { vm, shot ->
        tab("Блоки").performClick(); waitForIdle()
        val plus = onAllNodesWithContentDescription(tr("Добавить"))[2] // supply, main RCD, circuit A
        mark(1, plus); shot("07_blocks")
        plus.performClick(); waitForIdle()
        // the menu lies over the list, where a circuit may have the same word in its name
        val sockets = onAllNodes(hasText(tr("Розетки"), substring = true) and hasClickAction()).onLast()
        mark(2, sockets); shot("21_picker_groups")
        sockets.performClick(); waitForIdle(); shot("22_picker_sockets")
    }

    @Test
    fun description() = shots(null) { _, shot ->
        tab("ИИ").performClick(); waitForIdle()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText(tr("Применить (офлайн)"))); waitForIdle()
        onAllNodes(hasSetTextAction()).onFirst().performTextInput(
            when (lang) {
                "nl" -> "Keuken: 6 stopcontacten, kookplaat, oven, vaatwasser; Badkamer: 2 lichtpunten, 1 stopcontact"
                "fr" -> "Cuisine: 6 prises, plaque de cuisson, four, lave-vaisselle; Salle de bain: 2 points lumineux, 1 prise"
                "en" -> "Kitchen: 6 sockets, hob, oven, dishwasher; Bathroom: 2 lights, 1 socket"
                else -> "Кухня: 6 розеток, варочная панель, духовка, посудомойка; Ванная: 2 светильника, 1 розетка"
            },
        )
        waitForIdle()
        mark(1, tab("ИИ")); mark(2, onAllNodes(hasSetTextAction()).onFirst()); mark(3, onNodeWithText(tr("Применить (офлайн)")))
        shot("10_ai")
    }

    @Test
    fun withErrors() = shots(2) { _, shot ->
        tab("ИИ").performClick(); waitForIdle()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText(tr("Проверка по AREI"))); waitForIdle()
        onNode(hasScrollToNodeAction()).performMouseInput { moveTo(Offset(width * .5f, height * .4f)); repeat(6) { scroll(1f) } }; waitForIdle()
        mark(2, onNodeWithText(tr("Проверка по AREI")))
        mark(3, onNode(hasText(tr("Ошибок: {0} · Предупреждений: {1}", 8, 1))))
        mark(4, onNodeWithText(tr("  Исправить всё автоматически")))
        shot("11_ai_errors")
        tab("Схема").performClick(); waitForIdle(); zoom(7, .22f, .48f); shot("12_schema_errors")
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
                if (name == "18_pro") mark(2, onNodeWithText(tr("Получить код"))) else mark(6, onNodeWithText(tr("Обновить статус")))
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

    /** The ready-made groups in the menu of a board. */
    @Test
    fun kits() = shots(4) { _, shot ->
        tab("Блоки").performClick(); waitForIdle()
        val plus = onAllNodesWithContentDescription(tr("Добавить")).onFirst()
        mark(1, plus)
        plus.performClick(); waitForIdle()
        onNodeWithText(tr("Готовые узлы со своим УЗО"), substring = true).performClick(); waitForIdle()
        mark(2, onNodeWithText(tr("Готовые узлы со своим УЗО"), substring = true))
        mark(3, onNodeWithText(tr("Зарядная станция: УЗО 30 mA тип B + автомат")))
        shot("24_kits")
    }

    @Test
    fun desktopWindow() = shots(3, density = 1f, w = 1280, h = 860) { vm, shot ->
        shot("13_windows")
        tab("План").performClick(); waitForIdle()
        listOf("Gelijkvloers", tr("Выбор"), tr("Кабель"), tr("Комната"), tr("Закрепить всё"), tr("Подложка"), tr("Обвести комнату"), tr("Компоненты"), tr("Линии"))
            .forEachIndexed { i, t -> mark(i + 1, onNode(hasText(t) and hasClickAction())) }
        mark(10, onNodeWithText(tr("Параметры")))
        shot("14_windows_plan")
        tab("Щит").performClick(); waitForIdle()
        mark(1, onNode(hasText("Gamma", substring = true))); markAt(2, .3f, .3f); mark(3, onNodeWithText(tr("Авто")))
        shot("15_windows_board")
        val breaker = vm.project.value.root.walk().first { it.type == BlockType.AUTOMAAT && it.children.isNotEmpty() }
        vm.select(breaker.id); tab("Блоки").performClick(); shot("16_windows_blocks")
    }

    /** What an architect sends of the ground floor of the example: walls with their thickness and furniture. */
    private fun architectDxf(level: com.simpleelektrocad.core.model.PlanLevel) = buildString {
        fun g(vararg v: Any) = v.toList().chunked(2).forEach { append(it[0]).append('\n').append(it[1]).append('\n') }
        fun line(layer: String, x1: Double, y1: Double, x2: Double, y2: Double) = g(0, "LINE", 8, layer, 10, x1, 20, -y1, 11, x2, 21, -y2)
        fun rect(layer: String, x: Double, y: Double, w: Double, h: Double) { line(layer, x, y, x + w, y); line(layer, x + w, y, x + w, y + h); line(layer, x + w, y + h, x, y + h); line(layer, x, y + h, x, y) }
        g(0, "SECTION", 2, "HEADER", 9, "\$INSUNITS", 70, 6, 0, "ENDSEC", 0, "SECTION", 2, "ENTITIES")
        for (r in level.rooms) rect("MUREN", r.x + .07, r.y + .07, r.w - .14, r.h - .14)
        for (o in level.objects.filter { it.kind == com.simpleelektrocad.core.model.ObjectKind.FURNITURE }) { rect("MEUBELS", o.x, o.y, o.w, o.h); line("MEUBELS", o.x, o.y, o.x + o.w, o.y + o.h) }
        g(0, "ENDSEC", 0, "EOF")
    }.toByteArray()

    /** The architect's plan with the first rooms drawn over it. */
    @Test
    fun underlay() = underlay(1) { shot ->
        mark(1, onNode(hasText(tr("Подложка")) and hasClickAction()))
        mark(2, onNode(hasText(tr("Масштаб по двум точкам")) and hasClickAction()))
        mark(3, onAllNodes(hasText(tr("Обвести комнату")) and hasClickAction()).onFirst())
        shot("26_underlay")
    }

    /** Only its settings, large enough to read: the right panel, cut out of a picture with twice the pixels. */
    @Test
    fun underlaySettings() = underlay(2) { shot ->
        shot("29_underlay_settings")
        val file = File(File(out).let { if (it.isAbsolute) it else File("../$out") }, "29_underlay_settings.png")
        val image = javax.imageio.ImageIO.read(file)
        javax.imageio.ImageIO.write(image.getSubimage(1984, 200, 576, 1240), "png", file)
    }

    private fun underlay(k: Int, take: androidx.compose.ui.test.ComposeUiTest.((String) -> Unit) -> Unit) = shots(null, density = k.toFloat(), w = 1280 * k, h = 860 * k) { vm, shot ->
        val house = com.simpleelektrocad.core.model.Examples.all[3].build().plan.levels.first()
        val level = vm.addLevel("Gelijkvloers")
        tab("План").performClick(); waitForIdle()
        vm.loadUnderlay(level, "woning.dxf", { architectDxf(house) }, { "" }, {})
        waitUntil(timeoutMillis = 10_000) { vm.project.value.plan.levels.first().underlay != null }
        // the drawing is centred on itself: the rooms go where they are on it
        val u = vm.project.value.plan.levels.first().underlay!!
        val dx = u.x - (house.rooms.minOf { it.x } + house.rooms.maxOf { it.x + it.w }) / 2; val dy = u.y - (house.rooms.minOf { it.y } + house.rooms.maxOf { it.y + it.h }) / 2
        for (r in house.rooms.take(2)) vm.addRoomAt(level, r.name, r.x + dx, r.y + dy, r.x + r.w + dx, r.y + r.h + dy)
        waitForIdle()
        onNode(hasText(tr("Подложка")) and hasClickAction()).performClick(); waitForIdle(); zoom(3, .28f, .5f)
        take(shot)
    }

    /** The schema and the plan side by side with one point chosen in both, and the circuit lines on the plan. */
    @Test
    fun sideBySideAndLines() = shots(3, density = 1f, w = 1280, h = 860) { vm, shot ->
        vm.select(vm.project.value.root.walk().first { it.type == BlockType.STOPCONTACT }.id)
        tab("Рядом").performClick(); waitForIdle(); shot("27_split")
        vm.select(null); tab("План").performClick(); waitForIdle()
        vm.setCircuitLines(com.simpleelektrocad.core.model.CircuitLines.ALL); waitForIdle(); shot("28_lines")
    }
}
