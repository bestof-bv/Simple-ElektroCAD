package com.simpleelektrocad.app

import com.lowagie.text.Document
import com.lowagie.text.Rectangle
import com.lowagie.text.pdf.PdfWriter
import com.simpleelektrocad.core.render.Drawing
import com.simpleelektrocad.core.render.Shape
import java.awt.BasicStroke
import java.awt.Color
import java.awt.FileDialog
import java.awt.Font
import java.awt.Frame
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.font.TextAttribute
import java.awt.geom.Ellipse2D
import java.awt.geom.Line2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.util.Base64
import java.util.prefs.Preferences
import javax.imageio.ImageIO
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.update.Updates

/** An image file chosen on the computer. */
class Photo(private val file: File) {
    /** JPEG with the long side at most [maxSide] px, base64. */
    fun base64Jpeg(maxSide: Int = 1800): String = jpegOf(ImageIO.read(file), maxSide)
}

private fun jpegOf(image: BufferedImage?, maxSide: Int): String {
    val src = image ?: error(tr("Не удалось открыть изображение"))
    val k = minOf(1.0, maxSide.toDouble() / maxOf(src.width, src.height))
    val img = BufferedImage((src.width * k).toInt(), (src.height * k).toInt(), BufferedImage.TYPE_INT_RGB)
    img.createGraphics().apply {
        setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        drawImage(src, 0, 0, img.width, img.height, Color.WHITE, null); dispose()
    }
    val out = ByteArrayOutputStream()
    ImageIO.write(img, "jpg", out)
    return Base64.getEncoder().encodeToString(out.toByteArray())
}

class DesktopSettings : Settings {
    private val p = Preferences.userRoot().node("simpleelektrocad")
    override fun getBoolean(key: String, default: Boolean) = p.getBoolean(key, default)
    override fun putBoolean(key: String, value: Boolean) = p.putBoolean(key, value)
    override fun getString(key: String): String = p.get(key, "")
    override fun putString(key: String, value: String) = p.put(key, value)
}

/** All sheets as an A3-landscape PDF; text becomes outlines, so every script prints without font files. */
object Pdf {
    fun write(sheets: List<Drawing>, out: OutputStream) {
        val doc = Document()
        val w = PdfWriter.getInstance(doc, out)
        for ((i, d) in sheets.withIndex()) {
            doc.setPageSize(Rectangle(d.width, d.height))
            if (i == 0) doc.open() else doc.newPage()
            // pictures (the plan under a level) go in as JPEG: as pixels they would make the file many megabytes
            val g = w.directContent.createGraphicsShapes(d.width, d.height, true, 0.85f)
            Java2D.draw(g, d)
            g.dispose()
        }
        doc.close()
    }
}

/** Core [Drawing] on a Java2D surface (PDF). */
private object Java2D {
    private fun color(c: Shape.Color) = Color(c.rgb)

    /** The architect's plan: it lies on white paper, so instead of see-through it is mixed with white. */
    private fun underlay(g: Graphics2D, s: Shape.Underlay) {
        val t = g.transform; val clip = g.clip
        val (l, top, r, b) = s.clip
        g.clip(Rectangle2D.Float(l, top, r - l, b - top))
        g.translate(s.cx.toDouble(), s.cy.toDouble()); g.rotate(Math.toRadians(s.plan.rotation))
        fun pale(v: Int) = (255 - (255 - v) * s.alpha).toInt().coerceIn(0, 255)
        s.plan.image?.let { data -> ImageIO.read(Base64.getDecoder().decode(data).inputStream()) }?.let { src ->
            val img = BufferedImage(src.width, src.height, BufferedImage.TYPE_INT_RGB)
            for (y in 0 until src.height) for (x in 0 until src.width) {
                val c = src.getRGB(x, y)
                img.setRGB(x, y, (pale(c shr 16 and 255) shl 16) or (pale(c shr 8 and 255) shl 8) or pale(c and 255))
            }
            val m = java.awt.geom.AffineTransform(s.width / src.width.toDouble(), 0.0, 0.0, s.height / src.height.toDouble(), -s.width / 2.0, -s.height / 2.0)
            g.drawImage(img, m, null)
        }
        g.color = pale(0x11).let { Color(it, it, it) }; g.stroke = BasicStroke(Shape.Underlay.LINE)
        for (layer in s.layers) {
            val v = layer.segments(); val k = s.perMm
            val p = Path2D.Float()
            for (i in v.indices step 4) {
                if (i == 0 || v[i] != v[i - 2] || v[i + 1] != v[i - 1]) p.moveTo(v[i] * k, v[i + 1] * k)
                p.lineTo(v[i + 2] * k, v[i + 3] * k)
            }
            if (v.isNotEmpty()) g.draw(p)
        }
        g.transform = t; g.clip = clip
    }

    fun draw(g: Graphics2D, d: Drawing) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        fun stroke(width: Float, c: Shape.Color = Shape.Color.INK) {
            g.stroke = BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND); g.color = color(c)
        }
        for (s in d.shapes) when (s) {
            is Shape.Underlay -> underlay(g, s)
            is Shape.Line -> { stroke(s.width, s.color); g.draw(Line2D.Float(s.x1, s.y1, s.x2, s.y2)) }
            is Shape.Polyline -> if (s.points.isNotEmpty()) {
                stroke(s.width, s.color)
                val p = Path2D.Float().apply { moveTo(s.points[0].first, s.points[0].second); s.points.drop(1).forEach { lineTo(it.first, it.second) } }
                g.draw(p)
            }
            is Shape.Circle -> {
                stroke(s.width, s.color)
                val e = Ellipse2D.Float(s.cx - s.r, s.cy - s.r, 2 * s.r, 2 * s.r)
                if (s.filled) g.fill(e) else g.draw(e)
            }
            is Shape.Rect -> { stroke(s.width, s.color); g.draw(Rectangle2D.Float(s.x, s.y, s.w, s.h)) }
            is Shape.Text -> {
                var f = Font(Font.SANS_SERIF, if (s.bold) Font.BOLD else Font.PLAIN, 1).deriveFont(s.size)
                if (s.underline) f = f.deriveFont(mapOf(TextAttribute.UNDERLINE to TextAttribute.UNDERLINE_ON))
                g.font = f; g.color = color(s.color)
                val tw = g.fontMetrics.stringWidth(s.text)
                val x = when (s.anchor) { Shape.Anchor.START -> s.x; Shape.Anchor.MIDDLE -> s.x - tw / 2f; Shape.Anchor.END -> s.x - tw }
                val t = g.transform
                if (s.rotation != 0f) g.rotate(Math.toRadians(s.rotation.toDouble()), s.x.toDouble(), s.y.toDouble())
                g.drawString(s.text, x, s.y)
                g.transform = t
            }
        }
    }
}

/** File dialogs, settings and messages of the desktop app; [toast] is shown by the window. */
class DesktopPlatform(private val frame: () -> Frame?, private val onToast: (String) -> Unit) : PlatformUi {
    override val version: String = DesktopPlatform::class.java.`package`?.implementationVersion ?: "dev"
    override val installKind = Updates.Kind.SETUP_EXE

    override fun openUrl(url: String) {
        runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(url)) }.onFailure { toast(url) }
    }

    override fun toast(text: String, long: Boolean) = onToast(text)

    private fun choose(title: String, mode: Int, name: String? = null, pattern: String? = null): File? {
        val fd = FileDialog(frame(), title, mode)
        if (name != null) fd.file = name else if (pattern != null) fd.file = pattern // Windows filters by the name pattern
        fd.isVisible = true
        return fd.file?.let { File(fd.directory, it) }
    }

    override fun save(fileName: String, mime: String, write: (OutputStream) -> Unit) {
        val f = choose(tr("Сохранить"), FileDialog.SAVE, name = fileName) ?: return
        f.outputStream().use(write)
        toast(tr("Сохранено: {0}", f.name))
    }

    override fun openText(onText: (String) -> Unit) {
        choose(tr("Открыть"), FileDialog.LOAD, pattern = "*.json")?.let { onText(it.readText()) }
    }

    override fun openFile(title: String, pattern: String, onFile: (String, () -> ByteArray) -> Unit) {
        choose(title, FileDialog.LOAD, pattern = pattern)?.let { f -> onFile(f.name) { f.readBytes() } }
    }

    override fun jpeg(bytes: ByteArray, maxSide: Int): String = jpegOf(ImageIO.read(bytes.inputStream()), maxSide)

    override fun pickPhoto(onPhoto: (Photo) -> Unit) {
        choose(tr("Фото щита или схемы"), FileDialog.LOAD, pattern = "*.jpg;*.jpeg;*.png")?.let { onPhoto(Photo(it)) }
    }

    override val takePhoto: ((onPhoto: (Photo) -> Unit) -> Unit)? = null
}

/** %APPDATA%\SimpleElektroCAD on Windows, ~/.simpleelektrocad elsewhere. */
fun dataDir(): File = (System.getenv("APPDATA")?.let { File(it, "SimpleElektroCAD") } ?: File(System.getProperty("user.home"), ".simpleelektrocad"))
    .apply { mkdirs() }
