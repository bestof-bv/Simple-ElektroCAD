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
 * Pictograms of the appliances as in AREI tabel 2.23 (G. Verbruikstoestellen), drawn in a square box: hob
 * (dots), oven (one dot below), microwave (waves), washing machine (circle with a dot), dryer (∞ above a dot),
 * dishwasher (cross with a circle), fridge (snowflake), freezer (three snowflakes), heater (vertical bars),
 * storage heater (bars in a double frame), fan (∞), charging point (column "EV"); the boiler (hatched circle) and
 * the motor of a pump (M in a circle) have no box. Inverter (DC -> AC or AC <-> DC) and PV module as in
 * part H. Heat pump, coffee machine, sauna and home battery are not in the table: they get their own clear pictogram, explained in the legend.
 * The same pictogram is used on the schema, on the floor plan and in the block list.
 */
object ApplianceSymbols {

    val types: Set<BlockType> = setOf(
        BlockType.KOOKFORNUIS, BlockType.OVEN, BlockType.MICROGOLF, BlockType.WASMACHINE, BlockType.DROOGKAST,
        BlockType.VAATWASSER, BlockType.KOELKAST, BlockType.DIEPVRIES, BlockType.BOILER, BlockType.VERWARMING,
        BlockType.ACCUVERWARMING, BlockType.WARMTEPOMP, BlockType.LAADPAAL, BlockType.VENTILATIE,
        BlockType.KOFFIEMACHINE, BlockType.SAUNA, BlockType.POMP, BlockType.ZONNEPANELEN, BlockType.OMVORMER, BlockType.THUISBATTERIJ,
    )

    fun has(type: BlockType) = type in types

    /** Symbols that are a circle of their own in tabel 2.23 (boiler, motor): no square box around them. */
    private val unboxed = setOf(BlockType.BOILER, BlockType.POMP)

    /**
     * Draws the box (side [size]) centred at ([cx], [cy]) and the pictogram of [type] inside it.
     * @param box false = only the pictogram (the caller draws its own frame)
     */
    fun draw(type: BlockType, cx: Float, cy: Float, size: Float, out: MutableList<Shape>, box: Boolean = true, bidirectional: Boolean = false) {
        val h = size / 2
        val lw = (size * 0.055f).coerceIn(0.6f, 1.6f)
        if (box && type !in unboxed) out += Rect(cx - h, cy - h, size, size, lw * 1.25f)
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
        fun infinity(vx: Float, vy: Float, a: Float) {
            out += Polyline((0..32).map { i ->
                val t = 2 * PI * i / 32
                val d = 1 + sin(t) * sin(t)
                x(vx + (a * cos(t) / d).toFloat()) to y(vy + (a * sin(t) * cos(t) / d).toFloat())
            }, lw)
        }
        fun wave(x0: Float, x1: Float, vy: Float, amp: Float, periods: Int) {
            out += Polyline((0..24).map { i ->
                val t = i / 24f
                x(x0 + (x1 - x0) * t) to y(vy + amp * sin(2 * PI * periods * t).toFloat())
            }, lw * 0.9f)
        }
        when (type) {
            BlockType.KOOKFORNUIS -> for (vx in listOf(-0.42f, 0.42f)) for (vy in listOf(-0.42f, 0.42f)) circle(vx, vy, 0.2f, filled = true)
            BlockType.OVEN -> circle(0f, 0.45f, 0.22f, filled = true)
            BlockType.MICROGOLF -> { wave(-0.7f, 0.7f, -0.25f, 0.14f, 2); wave(-0.7f, 0.7f, 0.25f, 0.14f, 2) }
            BlockType.WASMACHINE -> { circle(0f, 0f, 0.68f); circle(0f, 0f, 0.16f, filled = true) }
            BlockType.DROOGKAST -> { infinity(0f, -0.35f, 0.6f); circle(0f, 0.5f, 0.18f, filled = true) }
            BlockType.VAATWASSER -> {
                line(-1.28f, -1.28f, 1.28f, 1.28f, lw * 0.9f); line(-1.28f, 1.28f, 1.28f, -1.28f, lw * 0.9f)
                circle(0f, 0f, 0.35f)
            }
            BlockType.KOELKAST -> {
                line(-1f, -0.35f, 1f, -0.35f)
                star(0f, 0.3f, 0.45f)
            }
            BlockType.DIEPVRIES -> for (vx in listOf(-0.58f, 0f, 0.58f)) star(vx, 0f, 0.3f)
            BlockType.BOILER -> {
                // a circle with vertical hatching
                val rr = 1.2f
                circle(0f, 0f, rr)
                for (k in -3..3) {
                    val vx = k * 0.3f
                    val vy = kotlin.math.sqrt((rr * rr - vx * vx).coerceAtLeast(0f))
                    line(vx, -vy, vx, vy, lw * 0.8f)
                }
            }
            BlockType.VERWARMING -> {
                line(-0.85f, -0.6f, 0.85f, -0.6f); line(-0.85f, 0.6f, 0.85f, 0.6f)
                for (vx in listOf(-0.6f, -0.2f, 0.2f, 0.6f)) line(vx, -0.6f, vx, 0.6f)
            }
            BlockType.ACCUVERWARMING -> {
                // the heater in a second frame: the accumulation
                out += Rect(x(-0.95f), y(-0.75f), 1.9f * u, 1.5f * u, lw)
                line(-0.75f, -0.5f, 0.75f, -0.5f); line(-0.75f, 0.5f, 0.75f, 0.5f)
                for (vx in listOf(-0.5f, -0.17f, 0.17f, 0.5f)) line(vx, -0.5f, vx, 0.5f)
            }
            BlockType.WARMTEPOMP -> {
                circle(-0.3f, 0f, 0.55f)
                for (k in 0 until 3) {
                    val a = k * 2 * PI / 3 - PI / 2
                    line(-0.3f, 0f, -0.3f + (0.45f * cos(a)).toFloat(), (0.45f * sin(a)).toFloat(), lw * 0.9f)
                }
                wave(0.38f, 0.92f, -0.35f, 0.08f, 2); wave(0.38f, 0.92f, 0f, 0.08f, 2); wave(0.38f, 0.92f, 0.35f, 0.08f, 2)
            }
            BlockType.LAADPAAL -> {
                // the charging column with its screen and "EV" (AREI: V E), the cable post beside it
                out += Rect(x(-0.7f), y(-0.9f), 1.0f * u, 1.8f * u, lw)
                out += Rect(x(-0.55f), y(-0.75f), 0.7f * u, 0.4f * u, lw * 0.8f)
                out += Shape.Text(x(-0.2f), y(0.35f), "EV", (0.62f * u).coerceAtLeast(4f), bold = true, anchor = Shape.Anchor.MIDDLE)
                line(0.65f, -0.9f, 0.65f, -0.1f, lw * 1.6f)
            }
            BlockType.VENTILATIE -> infinity(0f, 0f, 0.8f)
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
                // a motor: M in a circle
                circle(0f, 0f, 1.15f)
                out += Shape.Text(cx, cy + 0.42f * u, "M", (1.15f * u).coerceAtLeast(5f), bold = true, anchor = Shape.Anchor.MIDDLE)
            }
            // the module with its V (tabel 2.23, H)
            BlockType.ZONNEPANELEN -> out += Polyline(listOf(-1.28f to -1.28f, 0f to 0.15f, 1.28f to -1.28f).map { (a, b) -> x(a) to y(b) }, lw)
            BlockType.OMVORMER -> {
                // a diagonal between the two kinds of current: DC -> AC, or AC <-> DC with the double arrow
                fun dc(vx: Float, vy: Float) {
                    line(vx - 0.4f, vy - 0.12f, vx + 0.4f, vy - 0.12f)
                    for (d in listOf(-0.4f, -0.1f, 0.2f)) line(vx + d, vy + 0.12f, vx + d + 0.2f, vy + 0.12f)
                }
                line(-1.28f, 1.28f, 1.28f, -1.28f)
                if (bidirectional) {
                    wave(-1.0f, -0.2f, -0.65f, 0.18f, 1); dc(0.62f, 0.45f)
                    line(-0.75f, 1.0f, 0.75f, 1.0f, lw * 0.8f)
                    for (s in listOf(-1f, 1f)) { line(0.75f * s, 1.0f, 0.5f * s, 0.85f, lw * 0.8f); line(0.75f * s, 1.0f, 0.5f * s, 1.15f, lw * 0.8f) }
                } else { dc(-0.6f, -0.65f); wave(0.2f, 1.0f, 0.65f, 0.18f, 1) }
            }
            BlockType.THUISBATTERIJ -> {
                // two cells: the long thin plate + and the short thick plate -
                line(-1.0f, 0f, -0.5f, 0f); line(0.55f, 0f, 1.0f, 0f); line(-0.2f, 0f, 0.2f, 0f)
                for (vx in listOf(-0.5f, 0.2f)) { line(vx, -0.6f, vx, 0.6f); line(vx + 0.3f, -0.3f, vx + 0.3f, 0.3f, lw * 2.2f) }
            }
            else -> Unit
        }
    }
}
