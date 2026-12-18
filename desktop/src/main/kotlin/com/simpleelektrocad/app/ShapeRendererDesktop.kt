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
    private fun argb(c: Shape.Color) = when (c) {
        Shape.Color.INK -> 0xFF111111.toInt()
        Shape.Color.MUTED -> 0xFF555555.toInt()
        Shape.Color.ACCENT -> 0xFF1565C0.toInt()
        Shape.Color.ERROR -> 0xFFC62828.toInt()
    }

    private val stroke = Paint().apply { mode = PaintMode.STROKE; strokeCap = PaintStrokeCap.ROUND; isAntiAlias = true }
    private val fill = Paint().apply { mode = PaintMode.FILL; isAntiAlias = true; color = argb(Shape.Color.INK) }
    private val text = Paint().apply { isAntiAlias = true }
    private val bold = FontMgr.default.matchFamilyStyle("Segoe UI", FontStyle.BOLD) ?: FontMgr.default.matchFamilyStyle(null, FontStyle.BOLD)
    private val normal = FontMgr.default.matchFamilyStyle("Segoe UI", FontStyle.NORMAL) ?: FontMgr.default.matchFamilyStyle(null, FontStyle.NORMAL)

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
                    val p = Path().moveTo(s.points[0].first, s.points[0].second)
                    for (i in 1 until s.points.size) p.lineTo(s.points[i].first, s.points[i].second)
                    canvas.drawPath(p, stroke)
                }
                is Shape.Circle -> {
                    stroke.strokeWidth = s.width; stroke.color = argb(Shape.Color.INK)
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
