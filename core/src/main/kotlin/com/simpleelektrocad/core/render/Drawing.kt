package com.simpleelektrocad.core.render

/** Platform-neutral vector primitives; rendered to SVG (core) and to a Compose Canvas (app). */
sealed interface Shape {
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float = 1.5f) : Shape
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
