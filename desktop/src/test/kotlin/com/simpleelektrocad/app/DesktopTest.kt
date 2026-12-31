package com.simpleelektrocad.app

import com.simpleelektrocad.core.model.Examples
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.use
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.simpleelektrocad.app.ai.ClaudeEngine
import com.simpleelektrocad.app.ui.BoardScreen
import com.simpleelektrocad.app.ui.BlocksScreen
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import com.simpleelektrocad.core.model.parentOf
import java.io.File
import java.io.OutputStream
import org.jetbrains.skia.EncodedImageFormat
import kotlin.test.Test
import kotlin.test.assertTrue

class DesktopTest {
    @Test
    fun pdfHasOnePagePerSheet() {
        val p = Examples.all.first().build()
        val sheets = Exports.sheets(p)
        val f = File("build/visual/desktop_example.pdf").apply { parentFile.mkdirs() }
        f.outputStream().use { Pdf.write(sheets, it) }
        val text = f.readBytes().decodeToString()
        assertTrue(text.startsWith("%PDF"))
        assertTrue(Regex("/Type\\s*/Page[^s]").findAll(text).count() == sheets.size, "pages")
    }

    @Test
    fun boardScreenRenders() {
        val dir = File("build/visual").apply { mkdirs() }
        val vm = AppViewModel(File(dir, "data").apply { mkdirs() }, MemorySettings()) { ClaudeEngine(it) }
        vm.loadExample(0)
        val ui = object : PlatformUi {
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
        ImageComposeScene(1280, 860) {
            MaterialTheme { CompositionLocalProvider(LocalPlatform provides ui, LocalLifecycleOwner provides Resumed) { BoardScreen(vm) {} } }
        }.use { scene ->
            scene.render(0)
            val png = scene.render(500_000_000).encodeToData(EncodedImageFormat.PNG)!!.bytes
            File(dir, "desktop_board.png").writeBytes(png)
            assertTrue(png.size > 10_000)
        }
    }
}

class BlocksDragTest {
    @Test
    fun dragABlockOntoAnotherBreaker() {
        val dir = File("build/visual").apply { mkdirs() }
        val vm = AppViewModel(File(dir, "data2").apply { mkdirs() }, MemorySettings()) { ClaudeEngine(it) }
        vm.loadExample(0)
        val ui = object : PlatformUi {
            override val version = "test"
            override val installKind = com.simpleelektrocad.core.update.Updates.Kind.SETUP_EXE
            override fun openUrl(url: String) {}
            override fun toast(text: String, long: Boolean) { println("toast: $text") }
            override fun save(fileName: String, mime: String, write: (OutputStream) -> Unit) {}
            override fun openText(onText: (String) -> Unit) {}
            override fun openFile(title: String, pattern: String, onFile: (String, () -> ByteArray) -> Unit) {}
            override fun jpeg(bytes: ByteArray, maxSide: Int) = ""
            override fun pickPhoto(onPhoto: (Photo) -> Unit) {}
            override val takePhoto: ((onPhoto: (Photo) -> Unit) -> Unit)? = null
        }
        val from = listOf(142f, 578f)
        val to = listOf(142f, 642f)
        ImageComposeScene(700, 1400) {
            MaterialTheme { CompositionLocalProvider(LocalPlatform provides ui, LocalLifecycleOwner provides Resumed) { BlocksScreen(vm) } }
        }.use { scene ->
            var t = 0L
            fun frame() { t += 16_000_000; scene.render(t) }
            frame(); frame()
            File(dir, "blocks_before.png").writeBytes(scene.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes)
            if (from != null && to != null) {
                val before = vm.project.value
                scene.sendPointerEvent(PointerEventType.Press, Offset(from[0], from[1])); frame()
                for (i in 1..20) { scene.sendPointerEvent(PointerEventType.Move, Offset(from[0], from[1] + (to[1] - from[1]) * i / 20)); frame() }
                File(dir, "blocks_dragging.png").writeBytes(scene.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                scene.sendPointerEvent(PointerEventType.Release, Offset(from[0], to[1])); frame(); frame()
                File(dir, "blocks_after.png").writeBytes(scene.render(t).encodeToData(EncodedImageFormat.PNG)!!.bytes)
                assertTrue(before != vm.project.value, "the drag changed the tree")
            }
        }
    }
}

internal class MemorySettings : Settings {
    // tests read the Russian texts and never ask GitHub for updates
    private val m = mutableMapOf<String, Any>("lang" to "ru", "update_checked" to Long.MAX_VALUE.toString())
    override fun getBoolean(key: String, default: Boolean) = m[key] as? Boolean ?: default
    override fun putBoolean(key: String, value: Boolean) { m[key] = value }
    override fun getString(key: String) = m[key] as? String ?: ""
    override fun putString(key: String, value: String) { m[key] = value }
}

internal object Resumed : LifecycleOwner {
    override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
}
