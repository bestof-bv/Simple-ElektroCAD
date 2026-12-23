package com.simpleelektrocad.core.render

/** Platform-neutral vector primitives; rendered to SVG (core) and to a Compose Canvas (app). */
sealed interface Shape {
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float = 1.5f, val color: Color = Color.INK) : Shape
    data class Polyline(val points: List<Pair<Float, Float>>, val width: Float = 1.5f) : Shape
    data class Circle(val cx: Float, val cy: Float, val r: Float, val filled: Boolean = false, val width: Float = 1.5f) : Shape
    data class Rect(val x: Float, val y: Float, val w: Float, val h: Float, val width: Float = 1.5f, val color: Color = Color.INK) : Shape
    data class Text(
        val x: Float, val y: Float, val text: String,
        val size: Float = 11f, val bold: Boolean = false, val anchor: Anchor = Anchor.START,
        val color: Color = Color.INK,
        /** Rotation in degrees around (x, y); -90 = text reads upwards. */
        val rotation: Float = 0f,
        val underline: Boolean = false,
    ) : Shape

    enum class Anchor { START, MIDDLE, END }
    enum class Color { INK, MUTED, ACCENT, ERROR }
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
}

/** Approximate vertical extent (top, bottom) of the shape; text height from its size, rotated text from its length. */
fun Shape.yRange(): Pair<Float, Float> = when (this) {
    is Shape.Line -> minOf(y1, y2) to maxOf(y1, y2)
    is Shape.Polyline -> points.minOf { it.second } to points.maxOf { it.second }
    is Shape.Circle -> cy - r to cy + r
    is Shape.Rect -> y to y + h
    is Shape.Text -> if (rotation == -90f) y - text.length * size * 0.55f to y + 2f
        else if (rotation == 90f) y - 2f to y + text.length * size * 0.55f
        else y - size to y + size * 0.3f
}
