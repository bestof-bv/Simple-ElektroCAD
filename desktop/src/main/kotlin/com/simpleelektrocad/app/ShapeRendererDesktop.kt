package com.simpleelektrocad.app

import com.simpleelektrocad.core.render.Drawing
import com.simpleelektrocad.core.render.Shape
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.Path
import org.jetbrains.skia.Rect
import org.jetbrains.skia.TextLine
import org.jetbrains.skia.FontMgr

/** Draws core [Drawing] primitives on a Skia canvas (screen and PDF), like the Android renderer. */
object ShapeRenderer {
    private fun argb(c: Shape.Color) = 0xFF000000.toInt() or c.rgb

    private val stroke = Paint().apply { mode = PaintMode.STROKE; strokeCap = PaintStrokeCap.ROUND; isAntiAlias = true }
    private val fill = Paint().apply { mode = PaintMode.FILL; isAntiAlias = true; color = argb(Shape.Color.INK) }
    private val text = Paint().apply { isAntiAlias = true }
    private val bold = FontMgr.default.matchFamilyStyle("Segoe UI", FontStyle.BOLD) ?: FontMgr.default.matchFamilyStyle(null, FontStyle.BOLD)
    private val normal = FontMgr.default.matchFamilyStyle("Segoe UI", FontStyle.NORMAL) ?: FontMgr.default.matchFamilyStyle(null, FontStyle.NORMAL)

    private val picture = Paint()
    private val thin = Paint().apply { mode = PaintMode.STROKE; isAntiAlias = true; color = argb(Shape.Color.INK) }

    /** Opened pictures and lines of underlays, by their data: a project has one per level. */
    private val pictures = Recent<org.jetbrains.skia.Image?>(4)
    private val lines = Recent<FloatArray>(200)
    private class Recent<V>(private val max: Int) : LinkedHashMap<String, V>(8, 0.75f, true) {
        override fun removeEldestEntry(e: Map.Entry<String, V>) = size > max
    }

    private fun underlay(canvas: Canvas, s: Shape.Underlay) {
        canvas.save()
        canvas.clipRect(Rect(s.clip[0], s.clip[1], s.clip[2], s.clip[3]))
        canvas.translate(s.cx, s.cy)
        canvas.rotate(s.plan.rotation.toFloat())
        val alpha = (s.alpha * 255).toInt()
        s.plan.image?.let { data ->
            val i = pictures.getOrPut(data) { runCatching { org.jetbrains.skia.Image.makeFromEncoded(java.util.Base64.getDecoder().decode(data)) }.getOrNull() }
            picture.alpha = alpha
            if (i != null) canvas.drawImageRect(i, Rect(0f, 0f, i.width.toFloat(), i.height.toFloat()), Rect(-s.width / 2, -s.height / 2, s.width / 2, s.height / 2),
                org.jetbrains.skia.SamplingMode.LINEAR, picture, true)
        }
        canvas.scale(s.perMm, s.perMm)
        thin.strokeWidth = Shape.Underlay.LINE / s.perMm; thin.alpha = alpha
        for (l in s.layers) canvas.drawLines(lines.getOrPut(l.lines) { l.segments() }, thin)
        canvas.restore()
    }

    fun draw(canvas: Canvas, d: Drawing) {
        for (s in d.shapes) {
            when (s) {
                is Shape.Underlay -> underlay(canvas, s)
                is Shape.Line -> {
                    stroke.strokeWidth = s.width; stroke.color = argb(s.color)
                    canvas.drawLine(s.x1, s.y1, s.x2, s.y2, stroke)
                }
                is Shape.Polyline -> {
                    if (s.points.isEmpty()) continue
                    stroke.strokeWidth = s.width; stroke.color = argb(s.color)
                    val p = Path().moveTo(s.points[0].first, s.points[0].second)
                    for (i in 1 until s.points.size) p.lineTo(s.points[i].first, s.points[i].second)
                    canvas.drawPath(p, stroke)
                }
                is Shape.Circle -> {
                    stroke.strokeWidth = s.width; stroke.color = argb(s.color); fill.color = argb(s.color)
                    canvas.drawCircle(s.cx, s.cy, s.r, if (s.filled) fill else stroke)
                }
                is Shape.Rect -> {
                    stroke.strokeWidth = s.width; stroke.color = argb(s.color)
                    canvas.drawRect(Rect.makeXYWH(s.x, s.y, s.w, s.h), stroke)
                }
                is Shape.Text -> {
                    text.color = argb(s.color)
                    val line = TextLine.make(s.text, Font(if (s.bold) bold else normal, s.size))
                    val x = when (s.anchor) {
                        Shape.Anchor.START -> s.x
                        Shape.Anchor.MIDDLE -> s.x - line.width / 2
                        Shape.Anchor.END -> s.x - line.width
                    }
                    if (s.rotation != 0f) { canvas.save(); canvas.rotate(s.rotation, s.x, s.y) }
                    canvas.drawTextLine(line, x, s.y, text)
                    if (s.underline) {
                        stroke.strokeWidth = maxOf(0.5f, s.size / 14); stroke.color = text.color
                        canvas.drawLine(x, s.y + s.size * 0.12f, x + line.width, s.y + s.size * 0.12f, stroke)
                    }
                    if (s.rotation != 0f) canvas.restore()
                }
            }
        }
    }
}
