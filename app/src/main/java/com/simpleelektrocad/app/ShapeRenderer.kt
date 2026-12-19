package com.simpleelektrocad.app

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.simpleelektrocad.core.render.Drawing
import com.simpleelektrocad.core.render.Shape

/** Draws core [Drawing] primitives on an android.graphics.Canvas (screen and PDF). */
object ShapeRenderer {
    private fun argb(c: Shape.Color) = when (c) {
        Shape.Color.INK -> 0xFF111111.toInt()
        Shape.Color.MUTED -> 0xFF555555.toInt()
        Shape.Color.ACCENT -> 0xFF1565C0.toInt()
        Shape.Color.ERROR -> 0xFFC62828.toInt()
    }

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = argb(Shape.Color.INK)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = argb(Shape.Color.INK) }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val normal = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

    fun draw(canvas: Canvas, d: Drawing) {
        for (s in d.shapes) {
            when (s) {
                is Shape.Line -> {
                    stroke.strokeWidth = s.width; stroke.color = argb(Shape.Color.INK)
                    canvas.drawLine(s.x1, s.y1, s.x2, s.y2, stroke)
                }
                is Shape.Polyline -> {
                    if (s.points.isEmpty()) continue
                    stroke.strokeWidth = s.width; stroke.color = argb(Shape.Color.INK)
                    val p = Path()
                    p.moveTo(s.points[0].first, s.points[0].second)
                    for (i in 1 until s.points.size) p.lineTo(s.points[i].first, s.points[i].second)
                    canvas.drawPath(p, stroke)
                }
                is Shape.Circle -> {
                    stroke.strokeWidth = s.width; stroke.color = argb(Shape.Color.INK)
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
