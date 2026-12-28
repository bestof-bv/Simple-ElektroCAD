package com.simpleelektrocad.app

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.simpleelektrocad.core.render.Drawing
import com.simpleelektrocad.core.render.Shape

/** Draws core [Drawing] primitives on an android.graphics.Canvas (screen and PDF). */
object ShapeRenderer {
    private fun argb(c: Shape.Color) = 0xFF000000.toInt() or c.rgb

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = argb(Shape.Color.INK)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = argb(Shape.Color.INK) }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val normal = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

    private val picture = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val thin = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = argb(Shape.Color.INK) }

    /** Opened pictures and lines of underlays, by their data: a project has one per level. */
    private val pictures = Recent<android.graphics.Bitmap?>(4)
    private val lines = Recent<FloatArray>(200)
    private class Recent<V>(private val max: Int) : LinkedHashMap<String, V>(8, 0.75f, true) {
        override fun removeEldestEntry(e: Map.Entry<String, V>) = size > max
    }

    private fun underlay(canvas: Canvas, s: Shape.Underlay) {
        canvas.save()
        canvas.clipRect(s.clip[0], s.clip[1], s.clip[2], s.clip[3])
        canvas.translate(s.cx, s.cy)
        canvas.rotate(s.plan.rotation.toFloat())
        val alpha = (s.alpha * 255).toInt()
        s.plan.image?.let { data ->
            val b = pictures.getOrPut(data) { runCatching { android.util.Base64.decode(data, 0).let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) } }.getOrNull() }
            picture.alpha = alpha
            if (b != null) canvas.drawBitmap(b, null, android.graphics.RectF(-s.width / 2, -s.height / 2, s.width / 2, s.height / 2), picture)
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
                    val p = Path()
                    p.moveTo(s.points[0].first, s.points[0].second)
                    for (i in 1 until s.points.size) p.lineTo(s.points[i].first, s.points[i].second)
                    canvas.drawPath(p, stroke)
                }
                is Shape.Circle -> {
                    stroke.strokeWidth = s.width; stroke.color = argb(s.color); fill.color = argb(s.color)
                    canvas.drawCircle(s.cx, s.cy, s.r, if (s.filled) fill else stroke)
                }
                is Shape.Rect -> {
                    stroke.strokeWidth = s.width; stroke.color = argb(s.color)
                    canvas.drawRect(s.x, s.y, s.x + s.w, s.y + s.h, stroke)
                }
                is Shape.Text -> {
                    text.textSize = s.size
                    text.typeface = if (s.bold) bold else normal
                    text.color = argb(s.color)
                    text.textAlign = when (s.anchor) {
                        Shape.Anchor.START -> Paint.Align.LEFT
                        Shape.Anchor.MIDDLE -> Paint.Align.CENTER
                        Shape.Anchor.END -> Paint.Align.RIGHT
                    }
                    text.isUnderlineText = s.underline
                    if (s.rotation != 0f) {
                        canvas.save()
                        canvas.rotate(s.rotation, s.x, s.y)
                        canvas.drawText(s.text, s.x, s.y, text)
                        canvas.restore()
                    } else {
                        canvas.drawText(s.text, s.x, s.y, text)
                    }
                }
            }
        }
    }
}
