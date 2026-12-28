package com.simpleelektrocad.core.render

import com.simpleelektrocad.core.model.PlanUnderlay

/** Platform-neutral vector primitives; rendered to SVG (core) and to a Compose Canvas (app). */
sealed interface Shape {
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float = 1.5f, val color: Color = Color.INK) : Shape
    data class Polyline(val points: List<Pair<Float, Float>>, val width: Float = 1.5f, val color: Color = Color.INK) : Shape
    data class Circle(val cx: Float, val cy: Float, val r: Float, val filled: Boolean = false, val width: Float = 1.5f, val color: Color = Color.INK) : Shape
    data class Rect(val x: Float, val y: Float, val w: Float, val h: Float, val width: Float = 1.5f, val color: Color = Color.INK) : Shape
    data class Text(
        val x: Float, val y: Float, val text: String,
        val size: Float = 11f, val bold: Boolean = false, val anchor: Anchor = Anchor.START,
        val color: Color = Color.INK,
        /** Rotation in degrees around (x, y); -90 = text reads upwards. */
        val rotation: Float = 0f,
        val underline: Boolean = false,
    ) : Shape

    /**
     * The plan of the architect below everything else: its middle at ([cx], [cy]), [scale] sheet points per metre,
     * cut off at [clip] (left, top, right, bottom).
     */
    data class Underlay(val plan: PlanUnderlay, val cx: Float, val cy: Float, val scale: Float, val clip: List<Float>) : Shape {
        /** Size of the picture on the sheet before it is turned. */
        val width get() = (plan.w * plan.scale * scale).toFloat()
        val height get() = (plan.h * plan.scale * scale).toFloat()
        /** Sheet points per millimetre of the lines ([com.simpleelektrocad.core.model.UnderlayLayer.segments]). */
        val perMm get() = (plan.scale * scale / 1000).toFloat()
        val alpha get() = plan.opacity.coerceIn(0, 100) / 100f
        val layers get() = plan.layers.filterNot { it.hidden }

        companion object { const val LINE = 0.7f }
    }

    enum class Anchor { START, MIDDLE, END }

    /** The colours of the sheets (DESIGN.md). [rgb] for screen, PDF and SVG, [aci] the AutoCAD colour index for DXF. */
    enum class Color(val rgb: Int, val aci: Int) {
        INK(0x111111, 7), MUTED(0x555555, 8), ACCENT(0x1565C0, 5), ERROR(0xC62828, 1),
        /** What is not being looked at: the other circuits. */
        FAINT(0x8A939C, 9),
        /** One group of lamps with its switches on the cable plan each. */
        GROUP_1(0x1B8036, 94), GROUP_2(0x8E24AA, 200), GROUP_3(0xC45500, 32), GROUP_4(0x007F86, 134),
        GROUP_5(0xD02C8C, 221), GROUP_6(0x5D3A2E, 18), GROUP_7(0x80700A, 54), GROUP_8(0x1A237E, 176);

        companion object {
            val groups = entries.filter { it.name.startsWith("GROUP_") }
        }
    }
}

data class HitBox(val blockId: String, val x: Float, val y: Float, val w: Float, val h: Float) {
    fun contains(px: Float, py: Float) = px >= x && px <= x + w && py >= y && py <= y + h
}

data class Drawing(
    val width: Float,
    val height: Float,
    val shapes: List<Shape>,
    val hitBoxes: List<HitBox>,
    val title: String = "",
) {
    fun hit(px: Float, py: Float): String? = hitBoxes.lastOrNull { it.contains(px, py) }?.blockId
}

/** The shape moved by (dx, dy). */
fun Shape.translate(dx: Float, dy: Float): Shape = when (this) {
    is Shape.Line -> copy(x1 = x1 + dx, y1 = y1 + dy, x2 = x2 + dx, y2 = y2 + dy)
    is Shape.Polyline -> copy(points = points.map { (x, y) -> x + dx to y + dy })
    is Shape.Circle -> copy(cx = cx + dx, cy = cy + dy)
    is Shape.Rect -> copy(x = x + dx, y = y + dy)
    is Shape.Text -> copy(x = x + dx, y = y + dy)
    is Shape.Underlay -> copy(cx = cx + dx, cy = cy + dy, clip = listOf(clip[0] + dx, clip[1] + dy, clip[2] + dx, clip[3] + dy))
}

/** The same shape in another colour. */
fun Shape.colored(c: Shape.Color): Shape = when (this) {
    is Shape.Line -> copy(color = c)
    is Shape.Polyline -> copy(color = c)
    is Shape.Circle -> copy(color = c)
    is Shape.Rect -> copy(color = c)
    is Shape.Text -> copy(color = c)
    is Shape.Underlay -> this
}

/** Approximate vertical extent (top, bottom) of the shape; text height from its size, rotated text from its length. */
fun Shape.yRange(): Pair<Float, Float> = when (this) {
    is Shape.Line -> minOf(y1, y2) to maxOf(y1, y2)
    is Shape.Polyline -> points.minOf { it.second } to points.maxOf { it.second }
    is Shape.Circle -> cy - r to cy + r
    is Shape.Rect -> y to y + h
    is Shape.Underlay -> clip[1] to clip[3]
    is Shape.Text -> if (rotation == -90f) y - text.length * size * 0.55f to y + 2f
        else if (rotation == 90f) y - 2f to y + text.length * size * 0.55f
        else y - size to y + size * 0.3f
}
