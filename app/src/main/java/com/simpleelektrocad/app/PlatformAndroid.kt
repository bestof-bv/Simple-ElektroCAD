package com.simpleelektrocad.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import com.simpleelektrocad.core.render.Drawing
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.update.Updates

/** A picked or captured image. */
class Photo(private val ctx: Context, private val uri: Uri) {
    /** Upright JPEG, long side at most [maxSide] px (enough to read labels, small enough for the API), base64. */
    fun base64Jpeg(maxSide: Int = 1800): String {
        val out = ByteArrayOutputStream()
        bitmap(maxSide).compress(Bitmap.CompressFormat.JPEG, 88, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    /** Loads the image upright (EXIF rotation applied) with the long side at most [maxSide] px. */
    fun bitmap(maxSide: Int): Bitmap = upright(maxSide) { ctx.contentResolver.openInputStream(uri) }
}

/** The image of [open] with its EXIF rotation applied and the long side at most [maxSide] px. */
private fun upright(maxSide: Int, open: () -> java.io.InputStream?): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open()?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    val bmp0 = open()?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
        ?: error(tr("Не удалось открыть изображение"))
    val rotation = runCatching { open()?.use { ExifInterface(it).rotationDegrees } ?: 0 }.getOrDefault(0)
    val scale = minOf(1f, maxSide.toFloat() / maxOf(bmp0.width, bmp0.height))
    val m = Matrix().apply { if (rotation != 0) postRotate(rotation.toFloat()); postScale(scale, scale) }
    return Bitmap.createBitmap(bmp0, 0, 0, bmp0.width, bmp0.height, m, true)
}

class AndroidSettings(ctx: Context) : Settings {
    private val p = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    override fun getBoolean(key: String, default: Boolean) = p.getBoolean(key, default)
    override fun putBoolean(key: String, value: Boolean) = p.edit().putBoolean(key, value).apply()
    override fun getString(key: String) = p.getString(key, "") ?: ""
    override fun putString(key: String, value: String) = p.edit().putString(key, value).apply()
}

/** All sheets as an A3-landscape PDF (sheet units are PostScript points). */
object Pdf {
    fun write(sheets: List<Drawing>, out: OutputStream) {
        val doc = PdfDocument()
        for ((i, d) in sheets.withIndex()) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(d.width.toInt(), d.height.toInt(), i + 1).create())
            page.canvas.drawColor(android.graphics.Color.WHITE)
            ShapeRenderer.draw(page.canvas, d)
            doc.finishPage(page)
        }
        doc.writeTo(out)
        doc.close()
    }
}

@Composable
fun rememberAndroidPlatform(): PlatformUi {
    val ctx = LocalContext.current
    // a launcher must be registered during composition; the callback of the current request is kept here
    val pending = remember { arrayOfNulls<(Any) -> Unit>(1) }
    fun <T> deliver(v: T?) { if (v != null) pending[0]?.invoke(v as Any); pending[0] = null }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { deliver(it) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { deliver(it) }
    val captureUri = remember { arrayOfNulls<Uri>(1) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> deliver(captureUri[0].takeIf { ok }) }

    return remember(ctx) {
        object : PlatformUi {
            override val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"
            override val installKind = if (version.endsWith("-nano")) Updates.Kind.NANO_APK else Updates.Kind.APK

            override fun openUrl(url: String) {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { toast(url, long = true) }
            }

            override fun toast(text: String, long: Boolean) =
                Toast.makeText(ctx, text, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()

            override fun save(fileName: String, mime: String, write: (OutputStream) -> Unit) {
                val f = File(File(ctx.cacheDir, "exports").apply { mkdirs() }, fileName)
                f.outputStream().use(write)
                val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                ctx.startActivity(Intent.createChooser(send, f.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }

            override fun openText(onText: (String) -> Unit) {
                pending[0] = { uri ->
                    val text = ctx.contentResolver.openInputStream(uri as Uri)?.use { it.readBytes().decodeToString() }
                    if (text != null) onText(text) else toast(tr("Не удалось прочитать файл"))
                }
                open.launch(arrayOf("application/json", "text/plain", "*/*"))
            }

            override fun openFile(title: String, pattern: String, onFile: (String, () -> ByteArray) -> Unit) {
                pending[0] = { v ->
                    val uri = v as Uri
                    val name = runCatching {
                        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
                    }.getOrNull() ?: uri.lastPathSegment ?: ""
                    onFile(name) { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error(tr("Не удалось прочитать файл")) }
                }
                open.launch(arrayOf("*/*")) // a DXF has no type that every phone knows
            }

            override fun jpeg(bytes: ByteArray, maxSide: Int): String {
                val src = upright(maxSide) { bytes.inputStream() }
                // a transparent PNG would turn black
                val img = if (!src.hasAlpha()) src else Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
                    .also { b -> android.graphics.Canvas(b).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(src, 0f, 0f, null) } }
                val out = ByteArrayOutputStream()
                img.compress(Bitmap.CompressFormat.JPEG, 85, out)
                return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            }

            override fun pickPhoto(onPhoto: (Photo) -> Unit) {
                pending[0] = { onPhoto(Photo(ctx, it as Uri)) }
                gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }

            override val takePhoto: (((Photo) -> Unit) -> Unit) = { onPhoto ->
                val dir = File(ctx.cacheDir, "photos").apply { mkdirs() }
                val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", File(dir, "board_${System.currentTimeMillis()}.jpg"))
                captureUri[0] = uri
                pending[0] = { onPhoto(Photo(ctx, it as Uri)) }
                camera.launch(uri)
            }
        }
    }
}
