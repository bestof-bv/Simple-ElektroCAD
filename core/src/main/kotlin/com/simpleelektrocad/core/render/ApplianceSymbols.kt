package com.simpleelektrocad.core.render

import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.render.Shape.Circle
import com.simpleelektrocad.core.render.Shape.Line
import com.simpleelektrocad.core.render.Shape.Polyline
import com.simpleelektrocad.core.render.Shape.Rect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pictograms of the common appliances, drawn inside a square box (the usual way appliances are shown on
 * Belgian eendraad- and situatieschema's): hob with four plates, oven, microwave, washing machine with its drum,
 * dryer, dishwasher, fridge (one star), freezer (three stars), boiler, heater, heat pump, charger, fan,
 * coffee machine, sauna, pump (circle with a triangle) and solar panels (PV module with its cells).
 * The same pictogram is used on the schema, on the floor plan and in the block list.
 */
object ApplianceSymbols {

    val types: Set<BlockType> = setOf(
        BlockType.KOOKFORNUIS, BlockType.OVEN, BlockType.MICROGOLF, BlockType.WASMACHINE, BlockType.DROOGKAST,
        BlockType.VAATWASSER, BlockType.KOELKAST, BlockType.DIEPVRIES, BlockType.BOILER, BlockType.VERWARMING,
        BlockType.WARMTEPOMP, BlockType.LAADPAAL, BlockType.VENTILATIE,
        BlockType.KOFFIEMACHINE, BlockType.SAUNA, BlockType.POMP, BlockType.ZONNEPANELEN,
    )

    fun has(type: BlockType) = type in types

    /**
     * Draws the box (side [size]) centred at ([cx], [cy]) and the pictogram of [type] inside it.
     * @param box false = only the pictogram (the caller draws its own frame)
     */
    fun draw(type: BlockType, cx: Float, cy: Float, size: Float, out: MutableList<Shape>, box: Boolean = true) {
        val h = size / 2
        val lw = (size * 0.055f).coerceIn(0.6f, 1.6f)
        if (box) out += Rect(cx - h, cy - h, size, size, lw * 1.25f)
        val u = h * 0.78f                      // pictogram half size
        fun x(v: Float) = cx + v * u
        fun y(v: Float) = cy + v * u
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float = lw) { out += Line(x(x1), y(y1), x(x2), y(y2), w) }
        fun circle(vx: Float, vy: Float, r: Float, filled: Boolean = false) { out += Circle(x(vx), y(vy), r * u, filled, lw) }
        fun star(vx: Float, vy: Float, r: Float) {
            for (k in 0 until 3) {
                val a = PI / 2 + k * PI / 3
                val dx = (r * cos(a)).toFloat(); val dy = (r * sin(a)).toFloat()
                line(vx - dx, vy - dy, vx + dx, vy + dy, lw * 0.9f)
            }
        }
        fun wave(x0: Float, x1: Float, vy: Float, amp: Float, periods: Int) {
            out += Polyline((0..24).map { i ->
                val t = i / 24f
                x(x0 + (x1 - x0) * t) to y(vy + amp * sin(2 * PI * periods * t).toFloat())
            }, lw * 0.9f)
        }
        when (type) {
            BlockType.KOOKFORNUIS -> for (vx in listOf(-0.45f, 0.45f)) for (vy in listOf(-0.45f, 0.45f)) circle(vx, vy, 0.3f)
            BlockType.OVEN -> {
                line(-1f, -0.55f, 1f, -0.55f)
                out += Rect(x(-0.6f), y(-0.25f), 1.2f * u, 0.95f * u, lw)
                line(-0.4f, -0.8f, -0.4f, -0.7f); line(0.4f, -0.8f, 0.4f, -0.7f)
            }
            BlockType.MICROGOLF -> {
                out += Rect(x(-0.85f), y(-0.6f), 1.25f * u, 1.2f * u, lw)
                line(0.62f, -0.85f, 0.62f, 0.85f)
                circle(0.8f, -0.35f, 0.1f); circle(0.8f, 0.05f, 0.1f)
            }
            BlockType.WASMACHINE -> {
                line(-1f, -0.6f, 1f, -0.6f)
                circle(0f, 0.2f, 0.58f)
                circle(0f, 0.2f, 0.28f)
            }
            BlockType.DROOGKAST -> {
                line(-1f, -0.6f, 1f, -0.6f)
                circle(0f, 0.2f, 0.58f)
                wave(-0.35f, 0.35f, 0.05f, 0.1f, 2)
                wave(-0.35f, 0.35f, 0.35f, 0.1f, 2)
            }
            BlockType.VAATWASSER -> {
                line(-1f, -0.6f, 1f, -0.6f)
                for (vx in listOf(-0.5f, 0f, 0.5f)) circle(vx, 0.05f, 0.22f)
                line(-0.8f, 0.45f, 0.8f, 0.45f)
                for (vx in listOf(-0.8f, -0.25f, 0.25f, 0.8f)) line(vx, 0.45f, vx, 0.3f, lw * 0.8f)
            }
            BlockType.KOELKAST -> {
                line(-1f, -0.35f, 1f, -0.35f)
                star(0f, 0.3f, 0.45f)
            }
            BlockType.DIEPVRIES -> for (vx in listOf(-0.58f, 0f, 0.58f)) star(vx, 0f, 0.3f)
            BlockType.BOILER -> {
                out += Rect(x(-0.5f), y(-0.85f), 1.0f * u, 1.7f * u, lw)
                out += Polyline(listOf(-0.3f to 0.55f, -0.15f to 0.3f, 0f to 0.55f, 0.15f to 0.3f, 0.3f to 0.55f).map { (a, b) -> x(a) to y(b) }, lw * 0.9f)
                line(-0.5f, -0.35f, 0.5f, -0.35f, lw * 0.6f)
            }
            BlockType.VERWARMING -> {
                line(-0.85f, -0.6f, 0.85f, -0.6f); line(-0.85f, 0.6f, 0.85f, 0.6f)
                for (vx in listOf(-0.6f, -0.2f, 0.2f, 0.6f)) line(vx, -0.6f, vx, 0.6f)
            }
            BlockType.WARMTEPOMP -> {
                circle(-0.3f, 0f, 0.55f)
                for (k in 0 until 3) {
                    val a = k * 2 * PI / 3 - PI / 2
                    line(-0.3f, 0f, -0.3f + (0.45f * cos(a)).toFloat(), (0.45f * sin(a)).toFloat(), lw * 0.9f)
                }
                wave(0.38f, 0.92f, -0.35f, 0.08f, 2); wave(0.38f, 0.92f, 0f, 0.08f, 2); wave(0.38f, 0.92f, 0.35f, 0.08f, 2)
            }
            BlockType.LAADPAAL -> out += Polyline(
                listOf(0.2f to -0.85f, -0.35f to 0.1f, 0.05f to 0.1f, -0.2f to 0.85f, 0.4f to -0.15f, 0f to -0.15f, 0.2f to -0.85f)
                    .map { (a, b) -> x(a) to y(b) }, lw,
            )
            BlockType.VENTILATIE -> {
                circle(0f, 0f, 0.8f)
                circle(0f, 0f, 0.1f, filled = true)
                for (k in 0 until 3) {
                    val a = k * 2 * PI / 3
                    // a curved blade
                    out += Polyline((0..8).map { i ->
                        val r = 0.12f + 0.55f * i / 8f
                        val b = a + 0.9 * i / 8.0
                        x((r * cos(b)).toFloat()) to y((r * sin(b)).toFloat())
                    }, lw)
                }
            }
            BlockType.KOFFIEMACHINE -> {
                // cup on a saucer with steam
                out += Polyline(listOf(-0.55f to -0.05f, -0.45f to 0.55f, 0.35f to 0.55f, 0.45f to -0.05f, -0.55f to -0.05f).map { (a, b) -> x(a) to y(b) }, lw)
                out += Polyline((0..12).map { i ->
                    val a = -PI / 2 + PI * i / 12
                    x(0.45f + (0.22f * cos(a)).toFloat()) to y(0.22f + (0.2f * sin(a)).toFloat())
                }, lw)
                line(-0.8f, 0.75f, 0.7f, 0.75f)
                for (vx in listOf(-0.25f, 0.15f)) out += Polyline((0..12).map { i ->
                    val t = i / 12f
                    x(vx + 0.08f * sin(2 * PI * t).toFloat()) to y(-0.25f - 0.6f * t)
                }, lw * 0.8f)
            }
            BlockType.SAUNA -> {
                // heat rising from the stones of the stove
                out += Rect(x(-0.7f), y(0.35f), 1.4f * u, 0.45f * u, lw)
                for (vx in listOf(-0.4f, 0f, 0.4f)) circle(vx, 0.25f, 0.12f)
                for (vx in listOf(-0.45f, 0f, 0.45f)) out += Polyline((0..16).map { i ->
                    val t = i / 16f
                    x(vx + 0.12f * sin(2 * PI * 1.5 * t).toFloat()) to y(0f - 0.85f * t)
                }, lw * 0.9f)
            }
            BlockType.POMP -> {
                circle(0f, 0f, 0.8f)
                out += Polyline(listOf(-0.35f to -0.6f, 0.75f to 0f, -0.35f to 0.6f, -0.35f to -0.6f).map { (a, b) -> x(a) to y(b) }, lw)
            }
            BlockType.ZONNEPANELEN -> {
                // PV module: frame with cells, the sun in the corner
                out += Rect(x(-0.85f), y(-0.35f), 1.7f * u, 1.15f * u, lw)
                for (vx in listOf(-0.28f, 0.28f)) line(vx, -0.35f, vx, 0.8f, lw * 0.7f)
                line(-0.85f, 0.22f, 0.85f, 0.22f, lw * 0.7f)
                circle(0.62f, -0.68f, 0.14f, filled = true)
                for (k in 0 until 6) {
                    val a = k * PI / 3
                    line(0.62f + (0.22f * cos(a)).toFloat(), -0.68f + (0.22f * sin(a)).toFloat(), 0.62f + (0.3f * cos(a)).toFloat(), -0.68f + (0.3f * sin(a)).toFloat(), lw * 0.7f)
                }
            }
            else -> Unit
        }
    }
}
