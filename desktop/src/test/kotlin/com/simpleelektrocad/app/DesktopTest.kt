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
            override fun toast(text: String, long: Boolean) {}
            override fun save(fileName: String, mime: String, write: (OutputStream) -> Unit) {}
            override fun openText(onText: (String) -> Unit) {}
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

private class MemorySettings : Settings {
    private val m = mutableMapOf<String, Any>()
    override fun getBoolean(key: String, default: Boolean) = m[key] as? Boolean ?: default
    override fun putBoolean(key: String, value: Boolean) { m[key] = value }
    override fun getString(key: String) = m[key] as? String ?: ""
    override fun putString(key: String, value: String) { m[key] = value }
}

private object Resumed : LifecycleOwner {
    override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
}
