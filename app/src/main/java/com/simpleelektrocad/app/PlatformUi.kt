package com.simpleelektrocad.app

import androidx.compose.runtime.staticCompositionLocalOf
import java.io.OutputStream
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.update.Updates

/**
 * What the shared screens need from the platform (Android phone or Windows desktop).
 * Each platform also provides a class `Photo` (a picked image) and `ShapeRenderer.draw(nativeCanvas, drawing)`.
 */
interface PlatformUi {
    val version: String
    /** The release file that updates this installation. */
    val installKind: Updates.Kind
    /** Opens a web page or download in the browser. */
    fun openUrl(url: String)
    fun toast(text: String, long: Boolean = false)
    /** Android: file in the cache + share sheet; desktop: "Save as" dialog. */
    fun save(fileName: String, mime: String, write: (OutputStream) -> Unit)
    fun openText(onText: (String) -> Unit)
    /** Any file; [onFile] gets its name and a way to read it, to be used off the main thread. [pattern] filters on Windows. */
    fun openFile(title: String, pattern: String, onFile: (name: String, read: () -> ByteArray) -> Unit)
    /** A picture file as an upright JPEG with the long side at most [maxSide] px, base64. */
    fun jpeg(bytes: ByteArray, maxSide: Int): String
    fun pickPhoto(onPhoto: (Photo) -> Unit)
    /** null where there is no camera. */
    val takePhoto: ((onPhoto: (Photo) -> Unit) -> Unit)?
}

val LocalPlatform = staticCompositionLocalOf<PlatformUi> { error("PlatformUi not provided") }

/** Runs [action]; an exception becomes a message instead of a crash. */
fun PlatformUi.safely(action: () -> Unit) = try { action() } catch (e: Exception) { toast(tr("Ошибка: {0}", e.message), long = true) }

/** Small key-value settings (Android SharedPreferences, desktop java.util.prefs). */
interface Settings {
    fun getBoolean(key: String, default: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getString(key: String): String
    fun putString(key: String, value: String)
}
