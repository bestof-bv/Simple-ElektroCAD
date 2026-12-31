package com.simpleelektrocad.core.render

import com.simpleelektrocad.core.calc.Calculations
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.CablePoint
import com.simpleelektrocad.core.model.CableRoutes
import com.simpleelektrocad.core.model.CircuitLines
import com.simpleelektrocad.core.model.CircuitLinks
import com.simpleelektrocad.core.model.localDescendants
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.model.ObjectKind
import com.simpleelektrocad.core.model.OpeningKind
import com.simpleelektrocad.core.model.PlanItem
import com.simpleelektrocad.core.model.PlanLayer
import com.simpleelektrocad.core.model.PlanLevel
import com.simpleelektrocad.core.model.PlanRoom
import com.simpleelektrocad.core.model.Plans
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.SmartControl
import com.simpleelektrocad.core.model.WallSide
import com.simpleelektrocad.core.model.WetKind
import com.simpleelektrocad.core.model.WetZones
import com.simpleelektrocad.core.model.ancestorsOf
import com.simpleelektrocad.core.model.circuitTitle
import com.simpleelektrocad.core.render.Shape.Anchor
import com.simpleelektrocad.core.render.Shape.Circle
import com.simpleelektrocad.core.render.Shape.Color
import com.simpleelektrocad.core.render.Shape.Line
import com.simpleelektrocad.core.render.Shape.Polyline
import com.simpleelektrocad.core.render.Shape.Rect
import com.simpleelektrocad.core.render.Shape.Text
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Situatieschema of one level, drawn like an installer's plan: the rooms to scale with outer and inner walls,
 * doors with their swing and windows, dimension chains, every placed device with its installation-plan
 * symbol (IEC 60617-11) against its wall and its reference in the eendraadschema ("A.3"), and on the right
 * an overview of the points per circuit, the legend and remarks. The scale is the largest of the usual ones
 * (1:25 … 1:500) at which the level fits.
 */
class PlanLayout {
    /** Result: the shapes of the drawing area and how plan metres map to sheet points. */
    data class Sheet(
        val shapes: List<Shape>,
        val hits: List<HitBox>,
        /** Sheet points per metre. */
        val scale: Float,
        val originX: Float,
        val originY: Float,
        /** e.g. 100 for 1:100. */
        val ratio: Int,
        /** What the scale was chosen for: left, top, right, bottom in metres. */
        val extents: List<Double> = emptyList(),
    ) {
        fun toMetres(px: Float, py: Float): Pair<Double, Double> = ((px - originX) / scale).toDouble() to ((py - originY) / scale).toDouble()
        fun toSheet(x: Double, y: Double): Pair<Float, Float> = (originX + x * scale).toFloat() to (originY + y * scale).toFloat()
    }

    /**
     * Draws the plan as a cable plan (kabelplan) with the runs of every circuit and their lengths in the panel.
     * @param circuitId the circuit being laid on the screen: in front with its bends as grips, the others muted;
     *   null: the printed sheet, every circuit alike
     */
    data class CableView(val circuitId: String? = null)

    companion object {
        /** Usual drawing scales, most detailed first. */
        val ratios = listOf(25, 30, 40, 50, 60, 75, 100, 125, 150, 200, 250, 300, 500)
        private const val PT_PER_M_AT_1_1 = 72f / 0.0254f
        private const val PANEL_W = 280f
        /** Room around the plan for the dimension chains. */
        private const val DIM = 40f
        /** Stroke of outer and inner walls, in sheet points. */
        const val OUTER_WALL = 4.6f
        const val INNER_WALL = 2.6f

        const val ROOM_PREFIX = "room:"
        const val ITEM_PREFIX = "item:"
        const val OBJECT_PREFIX = "obj:"

        /** A dashed line: dashes of [dash] points with gaps of [gap]. */
        fun dashed(x1: Float, y1: Float, x2: Float, y2: Float, out: MutableList<Shape>, width: Float = 0.8f, dash: Float = 4f, gap: Float = 2.5f) {
            val len = kotlin.math.hypot(x2 - x1, y2 - y1)
            if (len < 0.01f) return
            val ux = (x2 - x1) / len; val uy = (y2 - y1) / len
            var t = 0f
            while (t < len) {
                val e = minOf(len, t + dash)
                out += Line(x1 + ux * t, y1 + uy * t, x1 + ux * e, y1 + uy * e, width)
                t = e + gap
            }
        }

        /** Dash and gap of a cable (its round ends make the dash a little longer). */
        private const val CABLE_DASH = 3.2f
        private const val CABLE_GAP = 3.4f

        /**
         * A cable along [points], dashed. Horizontal and vertical pieces take their dashes from the grid of the sheet, so
         * two runs over each other do not fill each other's gaps.
         */
        private fun cable(points: List<Pair<Float, Float>>, out: MutableList<Shape>, width: Float, color: Color) {
            val step = CABLE_DASH + CABLE_GAP + (width - 1.3f)
            var phase = 0f
            for ((a, b) in points.zipWithNext()) {
                val len = kotlin.math.hypot(b.first - a.first, b.second - a.second)
                if (len < 0.01f) continue
                val straight = a.first == b.first || a.second == b.second
                val forth = b.first + b.second > a.first + a.second
                val (p, q) = if (!straight || forth) a to b else b to a
                val ux = (q.first - p.first) / len; val uy = (q.second - p.second) / len
                fun dash(from: Float, to: Float) { if (to > from) out += Line(p.first + ux * from, p.second + uy * from, p.first + ux * to, p.second + uy * to, width, color) }
                var t = -(if (straight) (p.first * ux + p.second * uy) % step else phase)
                while (t < len) { dash(maxOf(0f, t), minOf(len, t + CABLE_DASH)); t += step }
                if (straight) { dash(0f, minOf(len, 1f)); dash(maxOf(0f, len - 1f), len); phase = 0f } // closed corners
                else phase = (phase + len) % step
            }
        }

        /** Devices drawn against the nearest wall of their room. */
        private val wallMounted = setOf(
            BlockType.STOPCONTACT, BlockType.SCHAKELAAR, BlockType.WISSELSCHAKELAAR, BlockType.KRUISSCHAKELAAR,
            BlockType.DIMMER, BlockType.DRUKKNOP, BlockType.BEWEGINGSMELDER, BlockType.THERMOSTAAT, BlockType.WANDLICHTPUNT,
        )

        /** Types with their own point symbol from AREI tabel 2.23 (the rest is drawn as an appliance box). */
        val pointSymbols: Set<BlockType> = setOf(
            BlockType.STOPCONTACT, BlockType.LICHTPUNT, BlockType.WANDLICHTPUNT, BlockType.TL_ARMATUUR, BlockType.PROJECTOR,
            BlockType.NOODVERLICHTING, BlockType.BEL, BlockType.SCHAKELAAR, BlockType.WISSELSCHAKELAAR, BlockType.KRUISSCHAKELAAR,
            BlockType.DIMMER, BlockType.DRUKKNOP, BlockType.BEWEGINGSMELDER, BlockType.THERMOSTAAT, BlockType.TELERUPTOR,
            BlockType.TIJDSCHAKELAAR, BlockType.SCHAKELKLOK,
        )

        /**
         * Draws the plan symbol of [type] centred at (x, y), as in AREI tabel 2.23. A wall device has its back up:
         * the stem of a socket, the far side of a switch.
         * @param splashProof adds the "h" of a splash-proof socket
         */
        fun symbol(type: BlockType, x: Float, y: Float, out: MutableList<Shape>, color: Color = Color.INK, splashProof: Boolean = false) {
            fun lever(dx: Float, dy: Float, r: Float = 3.5f) {
                // a stroke from the edge of the switch circle, with the short end tick
                val k = 0.7071f
                out += Line(x + r * k * dx, y + r * k * dy, x + 8.5f * dx, y + 8.5f * dy, 1.3f)
                out += Line(x + 8.5f * dx, y + 8.5f * dy, x + 8.5f * dx - 3f * dy, y + 8.5f * dy + 3f * dx, 1.3f)
            }
            fun switchCircle(filled: Boolean = false) { out += Circle(x, y, 3.5f, filled = filled, width = 1.3f) }
            fun box(w: Float, h: Float) { out += Rect(x - w / 2, y - h / 2, w, h, 1.3f) }
            when (type) {
                BlockType.STOPCONTACT -> {
                    // stem from the wall, earth bar, the dome and the feet of the child protection (AREI tabel 2.23)
                    out += Line(x, y - 9f, x, y - 3.5f, 1.3f)
                    out += Line(x - 7f, y - 3.5f, x + 7f, y - 3.5f, 1.3f)
                    out += Polyline((0..16).map { i -> val a = PI + PI * i / 16; (x + 6f * cos(a)).toFloat() to (y + 2.5f + 6f * sin(a)).toFloat() }, 1.3f)
                    out += Line(x - 6f, y + 2.5f, x - 8.5f, y + 2.5f, 1.3f)
                    out += Line(x + 6f, y + 2.5f, x + 8.5f, y + 2.5f, 1.3f)
                    if (splashProof) out += Text(x + 8f, y - 5f, "h", 8f, bold = true, color = color)
                }
                BlockType.LICHTPUNT -> {
                    val d = 5.5f
                    out += Line(x - d, y - d, x + d, y + d, 1.4f)
                    out += Line(x - d, y + d, x + d, y - d, 1.4f)
                }
                BlockType.WANDLICHTPUNT -> {
                    val d = 5f
                    out += Line(x - d, y - d, x + d, y + d, 1.4f)
                    out += Line(x - d, y + d, x + d, y - d, 1.4f)
                    out += Line(x - 7f, y - 8.5f, x + 7f, y - 8.5f, 1.6f)
                }
                BlockType.TL_ARMATUUR -> {
                    out += Line(x - 11f, y, x + 11f, y, 1.6f)
                    out += Line(x - 11f, y - 4f, x - 11f, y + 4f, 1.4f)
                    out += Line(x + 11f, y - 4f, x + 11f, y + 4f, 1.4f)
                }
                BlockType.PROJECTOR -> {
                    out += Circle(x, y, 5f, width = 1.3f)
                    val d = 3.5f
                    out += Line(x - d, y - d, x + d, y + d, 1f)
                    out += Line(x - d, y + d, x + d, y - d, 1f)
                    out += Polyline((0..10).map { i -> val a = PI * 0.65 + PI * 0.7 * i / 10; (x + 8f * cos(a)).toFloat() to (y + 8f * sin(a)).toFloat() }, 1.2f)
                }
                BlockType.NOODVERLICHTING -> {
                    box(14f, 14f)
                    out += Line(x - 7f, y - 7f, x + 7f, y + 7f, 1.1f)
                    out += Line(x - 7f, y + 7f, x + 7f, y - 7f, 1.1f)
                    out += Circle(x, y, 1.6f, filled = true)
                }
                BlockType.BEL -> {
                    out += Line(x - 3f, y - 7f, x - 3f, y + 7f, 1.3f)
                    out += Polyline((0..12).map { i -> val a = -PI / 2 + PI * i / 12; (x - 3f + 7f * cos(a)).toFloat() to (y + 7f * sin(a)).toFloat() }, 1.3f)
                }
                BlockType.SCHAKELAAR -> { switchCircle(); lever(1f, -1f) }
                BlockType.WISSELSCHAKELAAR -> { switchCircle(); lever(1f, -1f); lever(-1f, 1f) }
                BlockType.KRUISSCHAKELAAR -> { switchCircle(); for ((dx, dy) in listOf(1f to -1f, -1f to 1f, 1f to 1f, -1f to -1f)) lever(dx, dy) }
                BlockType.DIMMER -> {
                    switchCircle(); lever(1f, -1f)
                    // the small flag of the dimmer on the lever
                    out += Polyline(listOf(x + 4f to y - 7f, x + 8f to y - 7f, x + 6f to y - 4.5f, x + 4f to y - 7f), 1f)
                }
                BlockType.DRUKKNOP -> { out += Circle(x, y, 6f, width = 1.3f); out += Circle(x, y, 3f, width = 1.1f) }
                BlockType.BEWEGINGSMELDER -> {
                    box(12f, 15f)
                    out += Line(x - 6f, y + 3f, x + 6f, y + 3f, 1f)
                    out += Text(x, y - 0.5f, "))", 6.5f, bold = true, anchor = Anchor.MIDDLE, color = color)
                }
                BlockType.THERMOSTAAT -> {
                    box(18f, 9f)
                    out += Circle(x, y, 2.8f, width = 1f)
                    out += Line(x - 2.8f, y, x + 2.8f, y, 1f)
                }
                BlockType.TELERUPTOR -> {
                    // impulse switch: the two half pulses ⌐ ⌙
                    box(18f, 9f)
                    out += Polyline(listOf(x - 6f to y - 1.5f, x - 6f to y + 2f, x - 2.5f to y + 2f), 1f)
                    out += Polyline(listOf(x + 2.5f to y + 2f, x + 6f to y + 2f, x + 6f to y - 1.5f), 1f)
                }
                BlockType.TIJDSCHAKELAAR -> {
                    box(18f, 9f)
                    out += Text(x, y + 3f, "t", 8f, bold = true, anchor = Anchor.MIDDLE, color = color)
                }
                BlockType.SCHAKELKLOK -> {
                    box(18f, 9f)
                    out += Circle(x - 4f, y, 2.8f, width = 1f)
                    out += Line(x - 4f, y, x - 4f, y - 2f, 0.9f); out += Line(x - 4f, y, x - 2.6f, y, 0.9f)
                    out += Polyline(listOf(x + 1f to y + 1.5f, x + 3f to y - 1.5f, x + 5f to y + 1.5f, x + 7f to y - 1.5f), 0.9f)
                }
                BlockType.VERDEELBORD, BlockType.AANSLUITING -> boardSymbol(x, y, true, out)
                else -> if (ApplianceSymbols.has(type)) ApplianceSymbols.draw(type, x, y, 17f, out) else {
                    out += Rect(x - 10f, y - 6.5f, 20f, 13f, 1.3f)
                    out += Text(x, y + 3f, type.short, 7f, bold = true, anchor = Anchor.MIDDLE, color = color)
                }
            }
        }

        /** Sockets in one point: 2 or 3 for a double or triple socket. */
        fun outletsOf(b: Block): Int = if (b.type == BlockType.STOPCONTACT) b.outlets.coerceIn(1, 4) else 1

        /** [symbol], with [n] sockets side by side for a multiple socket (one point). */
        fun multiSymbol(type: BlockType, n: Int, x: Float, y: Float, out: MutableList<Shape>, splashProof: Boolean = false) {
            if (type != BlockType.STOPCONTACT || n <= 1) { symbol(type, x, y, out, splashProof = splashProof); return }
            for (i in 0 until n) symbol(type, x + (i - (n - 1) / 2f) * 16f, y, out, splashProof = splashProof && i == n - 1)
        }

        /** Width of the unit of [smartSymbol] for this block. */
        fun smartWidth(b: Block): Float = maxOf(20f, b.smart.count { it != SmartControl.EXTENSION } * 9f + 3f)

        /** The sign of one way of control (AREI tabel 2.23, J), about 7 units wide around (x, y). */
        fun controlSign(c: SmartControl, x: Float, y: Float, out: MutableList<Shape>) {
            fun arc(r: Float, x0: Float) { out += Polyline((0..6).map { i -> val a = -PI / 3 + 2 * PI / 3 * i / 6; (x0 + r * cos(a)).toFloat() to (y + r * sin(a)).toFloat() }, 0.9f) }
            when (c) {
                SmartControl.LOCAL, SmartControl.EXTENSION -> { out += Circle(x, y, 3f, width = 0.9f); out += Circle(x, y, 1.4f, width = 0.9f) }
                SmartControl.WIRELESS -> { arc(1.2f, x - 2.4f); arc(2.4f, x - 2f); arc(3.6f, x - 1.4f) }
                SmartControl.DETECTION -> { arc(3f, x - 3.4f); arc(3f, x - 0.6f) }
                SmartControl.PROGRAMMED -> { out += Circle(x, y, 3f, width = 0.9f); out += Line(x, y, x, y - 2.2f, 0.9f); out += Line(x, y, x - 1.8f, y, 0.9f) }
            }
        }

        /**
         * A control unit of a home automation system (AREI tabel 2.23, J): a box with the ordinary symbol below, centred
         * at (x, y), and the ways it is controlled above; an extension push button stands beside it.
         */
        fun smartSymbol(b: Block, x: Float, y: Float, out: MutableList<Shape>) {
            val w = smartWidth(b)
            out += Rect(x - w / 2, y - 8f, w, 16f, 1.2f)
            out += Rect(x - w / 2, y - 16f, w, 8f, 1.2f)
            val base = mutableListOf<Shape>()
            symbol(b.type, 0f, 0f, base)
            val (k, dx, dy) = when (b.type) {
                BlockType.SCHAKELAAR, BlockType.DIMMER -> Triple(0.72f, -3f, 3f)
                BlockType.STOPCONTACT -> Triple(0.85f, 0f, 2f)
                else -> Triple(0.65f, 0f, 0f)
            }
            base.forEach { out += it.scaled(k, x + dx, y + dy) }
            val signs = b.smart.filter { it != SmartControl.EXTENSION }.sorted()
            signs.forEachIndexed { i, c -> controlSign(c, x + (i - (signs.size - 1) / 2f) * 9f, y - 12f, out) }
            if (SmartControl.EXTENSION in b.smart) { out += Line(x + w / 2, y - 12f, x + w / 2 + 5f, y - 12f, 1f); controlSign(SmartControl.EXTENSION, x + w / 2 + 8f, y - 12f, out) }
        }

        /** The symbols of the connection and the earthing (AREI tabel 2.23): kWh meter, aardingsonderbreker, aardelektrode. */
        fun supplySymbol(kind: ObjectKind, x: Float, y: Float, out: MutableList<Shape>) {
            when (kind) {
                ObjectKind.METER -> {
                    out += Rect(x - 12f, y - 10f, 24f, 20f, 1.4f)
                    out += Line(x - 12f, y - 5f, x + 12f, y - 5f, 1.1f)
                    out += Text(x, y + 5.5f, "kWh", 7.5f, bold = true, anchor = Anchor.MIDDLE)
                }
                ObjectKind.EARTH_SWITCH -> {
                    // two pairs of bars across the conductor
                    out += Line(x - 14f, y, x - 6.5f, y, 1.3f); out += Line(x - 4f, y, x + 4f, y, 1.3f); out += Line(x + 6.5f, y, x + 14f, y, 1.3f)
                    for (dx in listOf(-6.5f, -4f, 4f, 6.5f)) out += Line(x + dx, y - 6f, x + dx, y + 6f, 1.3f)
                }
                ObjectKind.EARTH_ELECTRODE -> {
                    out += Line(x, y - 11f, x, y - 1f, 1.4f)
                    out += Line(x - 10f, y - 1f, x + 10f, y - 1f, 1.5f)
                    out += Line(x - 6.5f, y + 3f, x + 6.5f, y + 3f, 1.5f)
                    out += Line(x - 3f, y + 7f, x + 3f, y + 7f, 1.5f)
                }
                ObjectKind.FURNITURE -> Unit
            }
        }

        /** Distribution board: a plain rectangle along a wall (AREI tabel 2.23, general symbol). */
        private fun boardSymbol(x: Float, y: Float, horizontal: Boolean, out: MutableList<Shape>) {
            val w = if (horizontal) 30f else 10f
            val h = if (horizontal) 10f else 30f
            out += Rect(x - w / 2, y - h / 2, w, h, 1.6f)
        }

        /** Rotates a shape by [quarter] × 90° (clockwise on the sheet) around (cx, cy); text keeps reading left to right. */
        private fun Shape.turn(quarter: Int, cx: Float, cy: Float): Shape {
            val q = ((quarter % 4) + 4) % 4
            if (q == 0) return this
            fun r(x: Float, y: Float): Pair<Float, Float> {
                val dx = x - cx; val dy = y - cy
                return when (q) { 1 -> cx - dy to cy + dx; 2 -> cx - dx to cy - dy; else -> cx + dy to cy - dx }
            }
            return when (this) {
                is Line -> { val (a, b) = r(x1, y1); val (c, d) = r(x2, y2); copy(x1 = a, y1 = b, x2 = c, y2 = d) }
                is Polyline -> copy(points = points.map { (x, y) -> r(x, y) })
                is Circle -> { val (a, b) = r(cx, cy); copy(cx = a, cy = b) }
                is Rect -> {
                    val (a, b) = r(x, y); val (c, d) = r(x + w, y + h)
                    copy(x = minOf(a, c), y = minOf(b, d), w = abs(c - a), h = abs(d - b))
                }
                is Text -> { val (a, b) = r(x, y); copy(x = a, y = b) }
                is Shape.Underlay -> this
            }
        }

        /** Splits [text] into lines that fit [width] points at font [size] (approximate glyph width). */
        internal fun wrap(text: String, width: Float, size: Float): List<String> {
            val max = maxOf(8, (width / (size * 0.52f)).toInt())
            val lines = mutableListOf<String>()
            var cur = StringBuilder()
            for (word in text.split(' ')) {
                if (cur.isNotEmpty() && cur.length + 1 + word.length > max) { lines += cur.toString(); cur = StringBuilder() }
                if (cur.isNotEmpty()) cur.append(' ')
                cur.append(word)
            }
            if (cur.isNotEmpty()) lines += cur.toString()
            return lines
        }

        /** [this] cut to [width] points at font [size], with an ellipsis. */
        internal fun String.fit(width: Float, size: Float): String {
            val max = maxOf(4, (width / (size * 0.54f)).toInt())
            return if (length <= max) this else take(max - 1).trimEnd() + "…"
        }

        private fun tagsOf(project: Project) = project.roots.fold(emptyMap<String, String>()) { m, r -> m + Numbering.tags(r) }

        /** Metres as on the sheets: "14,3". */
        internal fun metres(v: Double) = String.format(Locale.ROOT, if (v % 1.0 == 0.0) "%.0f" else "%.1f", v).replace('.', ',')

        private fun m(v: Double) = String.format(Locale.ROOT, "%.2f", v).trimEnd('0').trimEnd('.').replace('.', ',')
    }

    /** A straight piece of wall in plan metres: horizontal at y = [c] from [a] to [b], or vertical at x = [c]. */
    private data class Wall(val horizontal: Boolean, val c: Double, val a: Double, val b: Double, val outer: Boolean,
                            val cutA: Boolean = false, val cutB: Boolean = false)

    /** Where an item is drawn: sheet position, quarter turns of its symbol and the inward normal of its wall. */
    private class Placed(val item: PlanItem, val block: Block, val x: Float, val y: Float, val quarter: Int,
                         val nx: Float, val ny: Float, val onWall: Boolean)

    /**
     * @param area drawing area (left, top, right, bottom) in sheet points
     * @param selected highlighted id: a block id (all its items) or an item id / room id with prefix
     * @param itemHitId id used for an item's hit box (a block id on schema sheets, "item:<id>" on the plan screen)
     * @param roomHits add hit boxes "room:<id>" for the rooms
     * @param cables draw the cable runs (null: the ordinary situatieschema)
     * @param layer only the devices and cables of the power or the lighting part
     * @param screen on the plan screen the underlay shows when it is visible, on a printed sheet only when it is to be printed
     * @param active the circuit that stands out when only its lines are shown; on a printed sheet all circuits are alike
     * @param extents what must fit on the sheet instead of the level itself: keeps the drawing still while the underlay is moved
     */
    fun layout(
        project: Project,
        level: PlanLevel,
        area: List<Float> = listOf(SheetFrame.AREA_L, SheetFrame.AREA_T, SheetFrame.AREA_R, SheetFrame.AREA_B),
        selected: String? = null,
        itemHitId: (PlanItem) -> String = { it.blockId },
        roomHits: Boolean = false,
        cables: CableView? = null,
        layer: PlanLayer = PlanLayer.ALL,
        screen: Boolean = false,
        active: String? = null,
        extents: List<Double>? = null,
    ): Sheet {
        val (aL, aT, aR, aB) = area
        val shapes = mutableListOf<Shape>()
        val hits = mutableListOf<HitBox>()
        val planL = aL + DIM
        val planR = aR - PANEL_W - 16f - DIM
        val planT = aT + 6f + DIM
        val planB = aB - 26f - DIM

        // extents of rooms and items
        val xs = level.rooms.flatMap { listOf(it.x, it.x + it.w) } + level.items.map { it.x } + level.objects.flatMap { listOf(it.x, it.x + it.w) }
        val ys = level.rooms.flatMap { listOf(it.y, it.y + it.h) } + level.items.map { it.y } + level.objects.flatMap { listOf(it.y, it.y + it.h) }
        val under = level.underlay?.takeIf { if (screen) it.visible else it.print }
        val around = under?.bounds()
        val fit = extents ?: listOf(
            listOfNotNull(xs.minOrNull(), around?.get(0)).minOrNull() ?: 0.0, listOfNotNull(ys.minOrNull(), around?.get(1)).minOrNull() ?: 0.0,
            listOfNotNull(xs.maxOrNull(), around?.get(2)).maxOrNull() ?: 10.0, listOfNotNull(ys.maxOrNull(), around?.get(3)).maxOrNull() ?: 6.0)
        val minX = fit[0]; val minY = fit[1]
        val bw = maxOf(4.0, fit[2] - minX) + 0.4
        val bh = maxOf(3.0, fit[3] - minY) + 0.4
        val availW = planR - planL; val availH = planB - planT
        val ratio = ratios.firstOrNull { r -> bw * PT_PER_M_AT_1_1 / r <= availW && bh * PT_PER_M_AT_1_1 / r <= availH }
        val scale = if (ratio != null) PT_PER_M_AT_1_1 / ratio else minOf(availW / bw, availH / bh).toFloat()
        // centre the level in the space left of the panel
        val ox = planL + ((availW - bw * scale) / 2).toFloat() + 0.2f * scale - (minX * scale).toFloat()
        val oy = planT + ((availH - bh * scale) / 2).toFloat() + 0.2f * scale - (minY * scale).toFloat()
        fun sx(x: Double) = (ox + x * scale).toFloat()
        fun sy(y: Double) = (oy + y * scale).toFloat()

        shapes += Text(aL + 6, aT - 14, "${((if (cables == null) "Situatieschema" else "Kabelplan") + if (layer == PlanLayer.ALL) "" else " ${layer.nl}").uppercase()} — ${level.name.uppercase()}", 14f, bold = true, underline = true)

        if (under != null) shapes += Shape.Underlay(under, sx(under.x), sy(under.y), scale, listOf(planL - DIM, planT - DIM, planR + DIM, planB + DIM))

        val boxes = mutableListOf<FloatArray>() // occupied boxes (x, y, w, h): symbols, labels, door swings
        drawWalls(level, scale, ::sx, ::sy, shapes, boxes)
        for (r in level.rooms) {
            if (selected == ROOM_PREFIX + r.id) {
                shapes += Rect(sx(r.x) + 4f, sy(r.y) + 4f, (r.w * scale).toFloat() - 8f, (r.h * scale).toFloat() - 8f, 1.6f, Color.ACCENT)
                // grips: drag a corner or an edge to resize, the inside to move
                for (gx in listOf(r.x, r.x + r.w / 2, r.x + r.w)) for (gy in listOf(r.y, r.y + r.h / 2, r.y + r.h)) {
                    if (gx == r.x + r.w / 2 && gy == r.y + r.h / 2) continue
                    shapes += Rect(sx(gx) - 4f, sy(gy) - 4f, 8f, 8f, 1.4f, Color.ACCENT)
                }
            }
            if (roomHits) hits += HitBox(ROOM_PREFIX + r.id, sx(r.x), sy(r.y), (r.w * scale).toFloat(), (r.h * scale).toFloat())
        }
        // furniture and other free objects: dashed, with their name
        for (o in level.objects) {
            val l = sx(o.x); val t = sy(o.y); val w = (o.w * scale).toFloat(); val h = (o.h * scale).toFloat()
            if (o.kind != ObjectKind.FURNITURE) {
                // the connection and the earthing: a symbol of fixed size with its name
                val cx = l + w / 2; val cy = t + h / 2
                supplySymbol(o.kind, cx, cy, shapes)
                val ra = project.earthResistanceOhm?.takeIf { o.kind == ObjectKind.EARTH_ELECTRODE }?.let { v -> " Ra = ${if (v % 1.0 == 0.0) v.toInt().toString() else v.toString().replace('.', ',')} Ω" } ?: ""
                shapes += Text(cx + 17f, cy + 2.5f, o.name + ra, 7f, bold = true)
                if (selected == OBJECT_PREFIX + o.id) shapes += Rect(cx - 16f, cy - 13f, 32f, 26f, 1.4f, Color.ACCENT)
                if (roomHits) hits += HitBox(OBJECT_PREFIX + o.id, cx - 16f, cy - 13f, 32f, 26f)
                continue
            }
            if (o.round) {
                val pts = (0..48).map { i -> val a = 2 * PI * i / 48; (l + w / 2 + w / 2 * cos(a)).toFloat() to (t + h / 2 + h / 2 * sin(a)).toFloat() }
                for (i in 0 until 48 step 2) shapes += Line(pts[i].first, pts[i].second, pts[i + 1].first, pts[i + 1].second, 0.8f)
            } else {
                dashed(l, t, l + w, t, shapes); dashed(l + w, t, l + w, t + h, shapes)
                dashed(l + w, t + h, l, t + h, shapes); dashed(l, t + h, l, t, shapes)
            }
            if (selected == OBJECT_PREFIX + o.id) {
                shapes += Rect(l - 2f, t - 2f, w + 4f, h + 4f, 1.4f, Color.ACCENT)
                for (gx in listOf(l, l + w / 2, l + w)) for (gy in listOf(t, t + h / 2, t + h)) {
                    if (gx == l + w / 2 && gy == t + h / 2) continue
                    shapes += Rect(gx - 3.5f, gy - 3.5f, 7f, 7f, 1.2f, Color.ACCENT)
                }
            }
            if (roomHits) hits += HitBox(OBJECT_PREFIX + o.id, l, t, w, h)
        }
        if (level.rooms.isEmpty() && under == null) {
            shapes += Text((planL + planR) / 2, (planT + planB) / 2, "Nog geen kamers — voeg kamers toe", 11f, anchor = Anchor.MIDDLE, color = Color.MUTED)
        }
        dimensions(level, ::sx, ::sy, shapes)

        // devices with their reference in the schema
        val names = references(project)
        val pointNo = pointNumbers(project)
        /** Label of one item: its own point number ("A.3") for a point, the switched range for a switch. */
        fun itemLabel(pl: Placed): String? {
            if (Plans.isBoard(pl.block)) return boardName(project, pl.block)
            val full = names[pl.block.id] ?: return null
            val n = pointNo[pl.item.id] ?: return full
            val circuitName = full.substringBeforeLast('.')
            return "$circuitName.$n"
        }
        val placed = level.items.mapNotNull { item ->
            val block = project.findBlock(item.blockId) ?: return@mapNotNull null
            if (!CableRoutes.shows(project, layer, block)) return@mapNotNull null
            place(level, item, block, scale, ::sx, ::sy)
        }
        for (pl in placed) {
            boxes += floatArrayOf(pl.x - 9f, pl.y - 9f, 18f, 18f)
            val extra = (outletsOf(pl.block) - 1) * 7f
            if (extra > 0f) boxes += if (pl.nx != 0f) floatArrayOf(pl.x - 9f, pl.y - 9f - extra, 18f, 18f + 2 * extra)
            else floatArrayOf(pl.x - 9f - extra, pl.y - 9f, 18f + 2 * extra, 18f)
        }
        // every group of lamps has its colour, for its wires and the numbers of its devices
        val groups = if (cables == null) emptyMap() else CableRoutes.groupColors(project, Color.groups.size).mapValues { Color.groups[it.value] }
        // circuit lines: which points belong together; the cable plan shows the cables instead
        val lines = if (cables == null) project.plan.circuitLines else CircuitLines.NONE
        val only = active.takeIf { lines == CircuitLines.ACTIVE }
        val links = if (lines == CircuitLines.NONE) emptyList() else CircuitLinks.of(project, level, layer).filter { only == null || it.circuitId == only }
        if (links.isNotEmpty()) {
            val colors = CableRoutes.groupColors(project, Color.groups.size)
            val at = placed.associateBy { it.item.id }
            for (k in links) {
                val a = at[k.from.id] ?: continue; val b = at[k.to.id] ?: continue
                val way = CableRoutes.line(a.x.toDouble(), a.y.toDouble(), b.x.toDouble(), b.y.toDouble(), minOf(24.0, 0.13 * kotlin.math.hypot(b.x - a.x, b.y - a.y)))
                    .map { (x, y) -> x.toFloat() to y.toFloat() }
                cable(way, shapes, 1f, k.groupId?.let { colors[it] }?.let { Color.groups[it] } ?: Color.ACCENT)
                for ((p, q) in way.zipWithNext()) boxes += floatArrayOf(minOf(p.first, q.first) - 1f, minOf(p.second, q.second) - 1f, abs(p.first - q.first) + 2f, abs(p.second - q.second) + 2f)
            }
        }
        /** Not the circuit that is being looked at. */
        fun faint(pl: Placed) = only != null && !Plans.isBoard(pl.block) && CircuitLinks.circuitOf(project, pl.block.id) != only
        if (cables != null) drawCables(project, level.copy(cables = CableRoutes.part(project, level, layer)), cables, names, groups, scale, ::sx, ::sy, shapes, boxes)
        for (pl in placed) {
            val type = pl.block.type
            val sym = mutableListOf<Shape>()
            if (pl.block.smart.isNotEmpty()) smartSymbol(pl.block, pl.x, pl.y + 4f, sym)
            else if (pl.block.type == BlockType.OMVORMER) ApplianceSymbols.draw(type, pl.x, pl.y, 17f, sym, bidirectional = pl.block.isBidirectional)
            else if (Plans.isBoard(pl.block)) boardSymbol(pl.x, pl.y, pl.ny != 0f || !pl.onWall, sym)
            else multiSymbol(type, pl.block.outlets, pl.x, pl.y, sym, pl.block.splashProof)
            val turned = if (type in wallMounted && pl.block.smart.isEmpty()) sym.map { it.turn(pl.quarter, pl.x, pl.y) } else sym
            shapes += if (faint(pl)) turned.map { it.colored(Color.FAINT) } else turned
            val sel = selected != null && (selected == pl.item.blockId || selected == ITEM_PREFIX + pl.item.id)
            val half = 13f + (outletsOf(pl.block) - 1) * 7f
            // a multiple socket runs along its wall
            val (hw, hh) = if (pl.nx != 0f) 13f to half else half to 13f
            if (sel) shapes += Rect(pl.x - hw, pl.y - hh, 2 * hw, 2 * hh, 1.6f, Color.ACCENT)
            hits += HitBox(itemHitId(pl.item), pl.x - hw, pl.y - hh, 2 * hw, 2 * hh)
        }

        // wet zones: volume 2 around a bath or shower (volume 1 is the bath itself), the splash zone of a washbasin;
        // dotted, stopped by the walls of the room
        for (o in level.objects.filter { it.wet != WetKind.NONE }) {
            val room = Plans.roomAt(level, o.x + o.w / 2, o.y + o.h / 2)
            val e = WetZones.V2
            val l = maxOf(o.x - e, room?.x ?: -1e9); val t = maxOf(o.y - e, room?.y ?: -1e9)
            val r = minOf(o.x + o.w + e, room?.let { it.x + it.w } ?: 1e9); val b = minOf(o.y + o.h + e, room?.let { it.y + it.h } ?: 1e9)
            val pl = sx(l); val pt = sy(t); val pr = sx(r); val pb = sy(b)
            fun dot(x1: Float, y1: Float, x2: Float, y2: Float) = dashed(x1, y1, x2, y2, shapes, 0.7f, 1.2f, 2.2f)
            // only the sides that are not on a wall
            if (room == null || abs(t - room.y) > 1e-6) dot(pl, pt, pr, pt)
            if (room == null || abs(b - room.y - room.h) > 1e-6) dot(pl, pb, pr, pb)
            if (room == null || abs(l - room.x) > 1e-6) dot(pl, pt, pl, pb)
            if (room == null || abs(r - room.x - room.w) > 1e-6) dot(pr, pt, pr, pb)
            val sink = o.wet == WetKind.SINK
            // tag in the free corner of the zone farthest from the walls
            val corners = listOf(pl to pt, pr to pt, pl to pb, pr to pb)
            val ocx = sx(o.x + o.w / 2); val ocy = sy(o.y + o.h / 2)
            val (cx, cy) = corners.maxBy { (x, y) -> abs(x - ocx) + abs(y - ocy) - (if (room != null && (x <= sx(room.x) + 1f || x >= sx(room.x + room.w) - 1f)) 1000f else 0f) - (if (room != null && (y <= sy(room.y) + 1f || y >= sy(room.y + room.h) - 1f)) 1000f else 0f) }
            val tx = cx + if (cx < ocx) 3f else -3f; val ty = cy + if (cy < ocy) 8f else -3f
            shapes += Text(tx, ty, if (sink) "spat" else "V2", 6.5f, bold = true, anchor = if (cx < ocx) Anchor.START else Anchor.END, color = Color.ACCENT)
            boxes += floatArrayOf(if (cx < ocx) tx else tx - 14f, ty - 6f, 14f, 7f)
            if (!sink) {
                val ix = sx(o.x) + 3f; val iy = sy(o.y) + 8f
                shapes += Text(ix, iy, "V1", 6.5f, bold = true, color = Color.ACCENT)
                boxes += floatArrayOf(ix, iy - 6f, 9f, 7f)
            }
        }

        // names of the objects where no symbol is: in the middle, else near an end
        for (o in level.objects) {
            val l = sx(o.x); val t = sy(o.y); val w = (o.w * scale).toFloat(); val h = (o.h * scale).toFloat()
            if (o.kind != ObjectKind.FURNITURE) continue
            val size = minOf(7f, (w - 4f) / maxOf(1, o.name.length) / 0.55f, h * 0.6f)
            if (size < 4f) continue
            val tw = o.name.length * size * 0.55f; val th = size + 2f
            val spots = listOf(t + h / 2, t + th / 2 + 2f, t + h - th / 2 - 2f)
            val best = spots.minBy { cy -> cost(l + w / 2 - tw / 2, cy - th / 2, tw, th, boxes, null) }
            if (cost(l + w / 2 - tw / 2, best - th / 2, tw, th, boxes, null) > 0f) continue
            shapes += Text(l + w / 2, best + size * 0.35f, o.name, size, anchor = Anchor.MIDDLE, color = Color.MUTED)
        }
        for (o in level.objects) boxes += if (o.kind == ObjectKind.FURNITURE) floatArrayOf(sx(o.x), sy(o.y), (o.w * scale).toFloat(), (o.h * scale).toFloat())
        else floatArrayOf(sx(o.x + o.w / 2) - 16f, sy(o.y + o.h / 2) - 13f, 36f + 4.2f * o.name.length, 26f)

        // room names in the free middle of each room, with the floor area
        for (r in level.rooms) {
            val cx = sx(r.x + r.w / 2); val cy = sy(r.y + r.h / 2)
            val w = maxOf(r.name.length * 9.5f * 0.72f, 9 * 7f * 0.55f) + 4f
            val steps = listOf(0f, 0.12f, -0.12f, 0.24f, -0.24f, 0.34f, -0.34f)
            val candidates = steps.flatMap { fy -> steps.map { fx -> fx to fy } }.sortedBy { (fx, fy) -> fx * fx + fy * fy }
            val bounds = floatArrayOf(sx(r.x) + 4f, sy(r.y) + 4f, sx(r.x + r.w) - 4f, sy(r.y + r.h) - 4f)
            val (fx, fy) = candidates.minBy { (fx, fy) ->
                val x = cx + fx * (r.w * scale).toFloat(); val y = cy + fy * (r.h * scale).toFloat()
                cost(x - w / 2, y - 12f, w, 24f, boxes, bounds) + (fx * fx + fy * fy) * 40f
            }
            val x = cx + fx * (r.w * scale).toFloat(); val y = cy + fy * (r.h * scale).toFloat()
            val sel = selected == ROOM_PREFIX + r.id
            boxes += floatArrayOf(x - w / 2, y - 12f, w, 24f)
            shapes += Text(x, y - 2f, r.name.uppercase(), 9.5f, bold = true, anchor = Anchor.MIDDLE, color = if (sel) Color.ACCENT else Color.INK)
            shapes += Text(x, y + 9f, "≈ ${String.format(Locale.ROOT, "%.1f", r.w * r.h).replace('.', ',')} m²", 7f, anchor = Anchor.MIDDLE, color = Color.MUTED)
        }

        // device labels last: they move around symbols, door swings and room names
        for (pl in placed) {
            val label = itemLabel(pl) ?: continue
            val room = Plans.roomAt(level, pl.item.x, pl.item.y)
            val bounds = room?.let { floatArrayOf(sx(it.x) + 3f, sy(it.y) + 3f, sx(it.x + it.w) - 3f, sy(it.y + it.h) - 3f) }
            val color = if (cables == null || layer == PlanLayer.POWER) null else groups[CableRoutes.groupOf(project, pl.block)]
            shapes += label(label, pl, boxes, bounds, if (faint(pl)) Color.FAINT else color ?: Color.ACCENT)
        }

        // scale bar: 0 – 1 – 5 m (or 0 – 1 m when 5 m does not fit)
        val barY = aB - 10f
        val five = if (5 * scale < planR - aL - 120f) 5 else 1
        shapes += Line(aL + 6f, barY, aL + 6f + five * scale, barY, 1.6f)
        for (i in 0..five) {
            val tx = aL + 6f + i * scale
            shapes += Line(tx, barY - 4f, tx, barY + 4f, 1f)
            if (i == 0 || i == 1 || i == five) shapes += Text(tx, barY - 7f, "$i", 7f, anchor = Anchor.MIDDLE, color = Color.MUTED)
        }
        shapes += Text(aL + 14f + five * scale, barY + 3f, "m" + (ratio?.let { "    Schaal 1:$it (A3)" } ?: ""), 8f, color = Color.MUTED)

        if (cables != null) cablePanel(project, level, cables, layer, names, groups, aR - PANEL_W, aT, aR, aB, shapes)
        else panel(project, level, placed, names, pointNo, links.isNotEmpty(), aR - PANEL_W, aT, aR, aB, shapes)
        return Sheet(shapes, hits, scale, ox, oy, ratio ?: 0, fit)
    }

    // ------------------------------------------------------------------ walls, doors, windows

    private fun drawWalls(level: PlanLevel, scale: Float, sx: (Double) -> Float, sy: (Double) -> Float, out: MutableList<Shape>, boxes: MutableList<FloatArray>) {
        val eps = 1e-6
        val rooms = level.rooms
        // every room edge, split into the parts shared with another room (inner wall) and the rest (outer wall)
        val raw = mutableListOf<Wall>()
        for (r in rooms) {
            val edges = listOf(
                Triple(true, r.y, r.x to r.x + r.w), Triple(true, r.y + r.h, r.x to r.x + r.w),
                Triple(false, r.x, r.y to r.y + r.h), Triple(false, r.x + r.w, r.y to r.y + r.h),
            )
            for ((hor, c, ab) in edges) {
                val shared = rooms.filter { it !== r }.flatMap { o ->
                    val oe = if (hor) listOf(o.y to (o.x to o.x + o.w), o.y + o.h to (o.x to o.x + o.w))
                    else listOf(o.x to (o.y to o.y + o.h), o.x + o.w to (o.y to o.y + o.h))
                    oe.filter { abs(it.first - c) < eps }.map { it.second }
                }
                var outer = listOf(ab)
                for (s in shared) outer = outer.flatMap { subtract(it, s) }
                for (s in shared) {
                    val a = maxOf(ab.first, s.first); val b = minOf(ab.second, s.second)
                    if (b - a > eps) raw += Wall(hor, c, a, b, outer = false)
                }
                for (o in outer) raw += Wall(hor, c, o.first, o.second, outer = true)
            }
        }
        // openings cut every wall piece on their line
        val cuts = rooms.flatMap { r -> r.openings.map { o -> val f = o.fitted(r); Triple(r, f, opening(r, f)) } }
        var walls = raw.toList()
        for ((_, _, g) in cuts) {
            walls = walls.flatMap { w ->
                if (w.horizontal != g.horizontal || abs(w.c - g.c) > eps) listOf(w)
                else subtract(w.a to w.b, g.a to g.b).map { (a, b) ->
                    w.copy(a = a, b = b, cutA = w.cutA || abs(a - g.b) < eps, cutB = w.cutB || abs(b - g.a) < eps)
                }
            }
        }
        // inner walls under outer ones are not drawn twice
        walls = walls.filter { w -> w.outer || walls.none { o -> o.outer && o.horizontal == w.horizontal && abs(o.c - w.c) < eps && o.a <= w.a + eps && o.b >= w.b - eps } }
        for (w in walls.sortedBy { it.outer }) {
            val width = if (w.outer) OUTER_WALL else INNER_WALL
            // run on by half the wall thickness so corners close; not into a door or window
            val ext = width / 2 / scale
            val a = if (w.cutA) w.a else w.a - ext
            val b = if (w.cutB) w.b else w.b + ext
            out += if (w.horizontal) Line(sx(a), sy(w.c), sx(b), sy(w.c), width) else Line(sx(w.c), sy(a), sx(w.c), sy(b), width)
        }
        for ((_, o, g) in cuts) {
            val outerWall = raw.any { it.outer && it.horizontal == g.horizontal && abs(it.c - g.c) < eps && it.a < g.b && it.b > g.a }
            val half = (if (outerWall) OUTER_WALL else INNER_WALL) / 2
            if (o.kind == OpeningKind.WINDOW) window(g, half, sx, sy, out) else door(o.side, g, o.flip, sx, sy, out)
            // the swing (or the window frame) is not a place for labels
            val ww = ((g.b - g.a) * scale).toFloat()
            val d = if (o.kind == OpeningKind.DOOR) ww else half * 2
            boxes += when (o.side) {
                WallSide.N -> floatArrayOf(sx(g.a), sy(g.c) - half, ww, d + half)
                WallSide.S -> floatArrayOf(sx(g.a), sy(g.c) - d, ww, d + half)
                WallSide.W -> floatArrayOf(sx(g.c) - half, sy(g.a), d + half, ww)
                WallSide.E -> floatArrayOf(sx(g.c) - d, sy(g.a), d + half, ww)
            }
        }
    }

    /** The wall line of an opening in plan metres. */
    private fun opening(r: PlanRoom, o: com.simpleelektrocad.core.model.PlanOpening): Wall = when (o.side) {
        WallSide.N -> Wall(true, r.y, r.x + o.offset, r.x + o.offset + o.width, false)
        WallSide.S -> Wall(true, r.y + r.h, r.x + o.offset, r.x + o.offset + o.width, false)
        WallSide.W -> Wall(false, r.x, r.y + o.offset, r.y + o.offset + o.width, false)
        WallSide.E -> Wall(false, r.x + r.w, r.y + o.offset, r.y + o.offset + o.width, false)
    }

    private fun subtract(s: Pair<Double, Double>, cut: Pair<Double, Double>): List<Pair<Double, Double>> {
        val eps = 1e-6
        if (cut.second <= s.first + eps || cut.first >= s.second - eps) return listOf(s)
        return listOfNotNull(
            (s.first to cut.first).takeIf { it.second - it.first > eps },
            (cut.second to s.second).takeIf { it.second - it.first > eps },
        )
    }

    /** Window: the frame across the wall and the glass line in the middle. */
    private fun window(g: Wall, half: Float, sx: (Double) -> Float, sy: (Double) -> Float, out: MutableList<Shape>) {
        if (g.horizontal) {
            val y = sy(g.c); val a = sx(g.a); val b = sx(g.b)
            out += Line(a, y - half, b, y - half, 0.8f); out += Line(a, y + half, b, y + half, 0.8f)
            out += Line(a, y, b, y, 0.8f)
            out += Line(a, y - half, a, y + half, 1f); out += Line(b, y - half, b, y + half, 1f)
        } else {
            val x = sx(g.c); val a = sy(g.a); val b = sy(g.b)
            out += Line(x - half, a, x - half, b, 0.8f); out += Line(x + half, a, x + half, b, 0.8f)
            out += Line(x, a, x, b, 0.8f)
            out += Line(x - half, a, x + half, a, 1f); out += Line(x - half, b, x + half, b, 1f)
        }
    }

    /** Door: the leaf standing open into the room and its swing as a dashed quarter circle. */
    private fun door(side: WallSide, g: Wall, flip: Boolean, sx: (Double) -> Float, sy: (Double) -> Float, out: MutableList<Shape>) {
        // inward normal of the wall, in plan metres (y downwards)
        val (nx, ny) = when (side) { WallSide.N -> 0.0 to 1.0; WallSide.S -> 0.0 to -1.0; WallSide.W -> 1.0 to 0.0; WallSide.E -> -1.0 to 0.0 }
        val start = if (g.horizontal) g.a to g.c else g.c to g.a
        val end = if (g.horizontal) g.b to g.c else g.c to g.b
        val (hinge, jamb) = if (flip) end to start else start to end
        val width = g.b - g.a
        val ux = (jamb.first - hinge.first) / width; val uy = (jamb.second - hinge.second) / width
        val leaf = hinge.first + nx * width to hinge.second + ny * width
        out += Line(sx(hinge.first), sy(hinge.second), sx(leaf.first), sy(leaf.second), 1.4f)
        // dashed swing from the leaf to the other jamb
        val n = 14
        val pts = (0..n).map { i ->
            val t = PI / 2 * i / n
            sx(hinge.first + width * (cos(t) * nx + sin(t) * ux)) to sy(hinge.second + width * (cos(t) * ny + sin(t) * uy))
        }
        for (i in 0 until n step 2) out += Line(pts[i].first, pts[i].second, pts[i + 1].first, pts[i + 1].second, 0.7f)
    }

    // ------------------------------------------------------------------ dimensions

    /** Dimension chains: room edges along the bottom and the left, overall sizes on top and right when the chain has parts. */
    private fun dimensions(level: PlanLevel, sx: (Double) -> Float, sy: (Double) -> Float, out: MutableList<Shape>) {
        if (level.rooms.isEmpty()) return
        fun edges(v: List<Double>) = v.map { Math.round(it * 100) / 100.0 }.distinct().sorted()
        val xe = edges(level.rooms.flatMap { listOf(it.x, it.x + it.w) })
        val ye = edges(level.rooms.flatMap { listOf(it.y, it.y + it.h) })
        val top = sy(ye.first()); val bottom = sy(ye.last()); val left = sx(xe.first()); val right = sx(xe.last())
        chain(xe, true, bottom + 22f, bottom + 4f, sx, out)
        if (xe.size > 2) chain(listOf(xe.first(), xe.last()), true, top - 22f, top - 4f, sx, out)
        chain(ye, false, left - 22f, left - 4f, sy, out)
        if (ye.size > 2) chain(listOf(ye.first(), ye.last()), false, right + 22f, right + 4f, sy, out)
    }

    private fun chain(at: List<Double>, horizontal: Boolean, line: Float, from: Float, s: (Double) -> Float, out: MutableList<Shape>) {
        if (at.size < 2) return
        val dir = if (line > from) 1f else -1f
        val a = s(at.first()); val b = s(at.last())
        out += if (horizontal) Line(a, line, b, line, 0.7f) else Line(line, a, line, b, 0.7f)
        for (v in at) {
            val p = s(v)
            // extension line from near the wall to just past the dimension line, and a 45° tick
            out += if (horizontal) Line(p, from, p, line + 3f * dir, 0.5f) else Line(from, p, line + 3f * dir, p, 0.5f)
            out += if (horizontal) Line(p - 3f, line + 3f, p + 3f, line - 3f, 1f) else Line(line - 3f, p + 3f, line + 3f, p - 3f, 1f)
        }
        for ((p, q) in at.zipWithNext()) {
            val mid = (s(p) + s(q)) / 2
            val t = "${m(q - p)} m"
            out += if (horizontal) Text(mid, line - 3f, t, 7.5f, anchor = Anchor.MIDDLE)
            else Text(line - 3f, mid, t, 7.5f, anchor = Anchor.MIDDLE, rotation = -90f)
        }
    }

    // ------------------------------------------------------------------ devices

    /** Schema reference of every block: "A.3", with the sub-board's name in front for sub-boards. */
    private fun references(project: Project): Map<String, String> {
        val names = HashMap<String, String>()
        for (root in project.roots) {
            val num = Numbering.compute(root)
            for ((id, n) in num) {
                val board = root.ancestorsOf(id).lastOrNull { it.type == BlockType.VERDEELBORD }
                val prefix = when {
                    board != null -> board.label.ifBlank { "VB" } + " "
                    project.hasSeveralSupplies && root.id != project.root.id -> project.titleOf(root) + " "
                    else -> ""
                }
                names[id] = prefix + n
            }
        }
        return names
    }

    /**
     * Own point number of every item that shows a point (socket, light, appliance): the n-th item of a block
     * with points 5–8 is point 5 + n (items in level order), so every physical point has its own number.
     */
    private fun pointNumbers(project: Project): Map<String, Int> {
        val pts = project.roots.fold(emptyMap<String, Pair<String, IntRange?>>()) { m, r -> m + Numbering.points(r) }
        val seen = HashMap<String, Int>()
        val out = HashMap<String, Int>()
        for (l in project.plan.levels) for (item in l.items) {
            val block = project.findBlock(item.blockId) ?: continue
            if (Numbering.isCarrier(block.type)) continue
            val range = pts[block.id]?.second ?: continue
            val i = seen.merge(block.id, 1, Int::plus)!! - 1
            out[item.id] = minOf(range.first + i, range.last)
        }
        return out
    }

    /** Consecutive numbers as ranges: 1, 2, 3, 5 → 1..3, 5..5. */
    private fun ranges(numbers: List<Int>): List<IntRange> {
        val out = mutableListOf<IntRange>()
        for (n in numbers.distinct().sorted()) {
            val last = out.lastOrNull()
            if (last != null && last.last + 1 == n) out[out.lastIndex] = last.first..n else out += n..n
        }
        return out
    }

    private fun boardName(project: Project, b: Block): String =
        if (b.type == BlockType.VERDEELBORD) b.label.ifBlank { "VB" }
        else if (project.hasSeveralSupplies) project.titleOf(b) else "BORD"

    /** Puts a wall device against the nearest wall of its room (within 0.8 m), turned to face into the room. */
    private fun place(level: PlanLevel, item: PlanItem, block: Block, scale: Float, sx: (Double) -> Float, sy: (Double) -> Float): Placed {
        val free = Placed(item, block, sx(item.x), sy(item.y), 0, 0f, 0f, false)
        val board = Plans.isBoard(block)
        if (item.free || (block.type !in wallMounted && !board)) return free
        val back = if (block.smart.isNotEmpty()) 14f + OUTER_WALL / 2 else when (block.type) { BlockType.STOPCONTACT -> 9.5f; else -> if (board) 5f else 4.5f } + OUTER_WALL / 2
        val room = Plans.roomAt(level, item.x, item.y) ?: run {
            // outside: on the facade of the nearest room (within 0,4 m), facing out; else free-standing
            val (r, side) = Plans.facade(level, item.x, item.y, 0.4) ?: return free
            val along = when (side) { WallSide.N, WallSide.S -> sx(item.x); else -> sy(item.y) }
            // the device on the outside of wall [side] looks like one inside on the opposite wall
            val (nx, ny, q) = when (side) {
                WallSide.N -> Triple(0f, -1f, 2); WallSide.S -> Triple(0f, 1f, 0)
                WallSide.W -> Triple(-1f, 0f, 1); WallSide.E -> Triple(1f, 0f, 3)
            }
            val (x, y) = when (side) {
                WallSide.N -> along to sy(r.y) - back
                WallSide.S -> along to sy(r.y + r.h) + back
                WallSide.W -> sx(r.x) - back to along
                WallSide.E -> sx(r.x + r.w) + back to along
            }
            return Placed(item, block, x, y, if (block.type == BlockType.STOPCONTACT) q else q + 2, nx, ny, true)
        }
        // nearest wall that has no door or window where the device would sit
        fun inOpening(side: WallSide): Boolean {
            val along = if (side == WallSide.N || side == WallSide.S) item.x - room.x else item.y - room.y
            return room.openings.any { o -> val f = o.fitted(room); f.side == side && along > f.offset - 0.15 && along < f.offset + f.width + 0.15 }
        }
        val d = listOf(
            WallSide.N to item.y - room.y, WallSide.S to room.y + room.h - item.y,
            WallSide.W to item.x - room.x, WallSide.E to room.x + room.w - item.x,
        ).sortedBy { it.second }.firstOrNull { !inOpening(it.first) } ?: return free
        if (d.second > 0.8 && !board) return free
        // distance of the symbol centre from the wall line ([back]): half the wall plus the part of the symbol behind its centre
        val along = when (d.first) { WallSide.N, WallSide.S -> sx(item.x); else -> sy(item.y) }
        // sockets have their back (earth bar) up, switches their lever up: turn so the back is against the wall
        val (nx, ny, q) = when (d.first) {
            WallSide.N -> Triple(0f, 1f, 0); WallSide.E -> Triple(-1f, 0f, 1)
            WallSide.S -> Triple(0f, -1f, 2); WallSide.W -> Triple(1f, 0f, 3)
        }
        val quarter = if (block.type == BlockType.STOPCONTACT) q else q + 2
        val (x, y) = when (d.first) {
            WallSide.N -> along to sy(room.y) + back
            WallSide.S -> along to sy(room.y + room.h) - back
            WallSide.W -> sx(room.x) + back to along
            WallSide.E -> sx(room.x + room.w) - back to along
        }
        return Placed(item, block, x, y, quarter, nx, ny, true)
    }

    /** Label of a device on the room side of its symbol, moved along the wall when it would cover another label. */
    /** Overlap area of a box with the occupied boxes, plus a large penalty for leaving [bounds] (l, t, r, b). */
    private fun cost(x: Float, y: Float, w: Float, h: Float, boxes: List<FloatArray>, bounds: FloatArray?, skip: FloatArray? = null): Float {
        var c = 0f
        for (b in boxes) {
            if (b === skip) continue
            val ox = minOf(x + w, b[0] + b[2]) - maxOf(x, b[0]); val oy = minOf(y + h, b[1] + b[3]) - maxOf(y, b[1])
            if (ox > 0 && oy > 0) c += ox * oy + 20f
        }
        if (bounds != null) {
            // leaving the room costs by how far: a label just touching the wall beats one on a symbol
            val out = maxOf(0f, bounds[0] - x) + maxOf(0f, bounds[1] - y) + maxOf(0f, x + w - bounds[2]) + maxOf(0f, y + h - bounds[3])
            if (out > 0f) c += 40f + out * 8f + if (out > 8f) out * out * 4f else 0f
        }
        return c
    }

    private fun label(text: String, pl: Placed, boxes: MutableList<FloatArray>, bounds: FloatArray?, color: Color): Shape {
        val w = text.length * 7.5f * 0.6f + 2f
        val h = 9f
        val candidates: List<Pair<Float, Float>> = if (pl.onWall) {
            // centre of the label box: into the room, then shifted along the wall
            val d = 17f
            val bx = pl.x + pl.nx * (d + if (pl.nx != 0f) w / 2 - 6f else 0f)
            val by = pl.y + pl.ny * d
            val ax = if (pl.nx == 0f) 1f else 0f; val ay = 1f - ax
            listOf(0f, 1f, -1f, 2f, -2f).flatMap { k ->
                // along the wall, then a little further into the room
                listOf(0f, 12f, 24f).map { deeper ->
                    bx + ax * k * (w / 2 + 8f) + pl.nx * deeper to by + ay * k * 12f + pl.ny * deeper
                }
            }
        } else listOf(
            pl.x + 10f + w / 2 to pl.y + 12f, pl.x + 10f + w / 2 to pl.y - 10f,
            pl.x - 10f - w / 2 to pl.y + 12f, pl.x - 10f - w / 2 to pl.y - 10f,
            pl.x to pl.y + 17f, pl.x to pl.y - 15f,
        )
        val own = boxes.firstOrNull { abs(it[0] + 9f - pl.x) < 0.5f && abs(it[1] + 9f - pl.y) < 0.5f && it[2] == 18f }
        val (cx, cy) = candidates.withIndex().minBy { (i, c) -> cost(c.first - w / 2, c.second - h / 2, w, h, boxes, bounds, own) + i * 0.5f }.value
        boxes += floatArrayOf(cx - w / 2, cy - h / 2, w, h)
        return Text(cx, cy + 3f, text, 7.5f, bold = true, anchor = Anchor.MIDDLE, color = color)
    }

    // ------------------------------------------------------------------ panel: overview, legend, remarks

    private fun panel(project: Project, level: PlanLevel, placed: List<Placed>, names: Map<String, String>, pointNo: Map<String, Int>, lines: Boolean,
                      l: Float, t: Float, r: Float, b: Float, out: MutableList<Shape>) {
        val w = r - l
        // overview of the points per circuit
        val circuitOf = HashMap<String, Block?>()
        fun circuit(id: String) = circuitOf.getOrPut(id) {
            project.roots.firstNotNullOfOrNull { root -> root.ancestorsOf(id).lastOrNull { it.type == BlockType.AUTOMAAT } }
        }
        val tags = tagsOf(project)
        val devices = placed.filter { !Plans.isBoard(it.block) }
        val byCircuit = devices.groupBy { circuit(it.block.id) }.entries
            .sortedBy { (k, _) -> k?.let { names[it.id] } ?: "~" }
        val rows = byCircuit.map { (k, list) ->
            val rooms = list.mapNotNull { Plans.roomAt(level, it.item.x, it.item.y)?.name }.distinct().joinToString(", ").ifBlank { "—" }
            val types = list.groupBy { it.block.type }.entries.joinToString(", ") { (ty, l2) -> "${l2.size}× ${ty.nl.lowercase()}" }
            val kn = k?.let { names[it.id] } ?: "?"
            val range = ranges(list.mapNotNull { pointNo[it.item.id] }).joinToString(", ") { r ->
                if (r.first == r.last) "$kn.${r.first}" else "$kn.${r.first}–$kn.${r.last}"
            }
            // the circuit by its letter, tag and name; below it where its points are
            val title = listOfNotNull(kn, k?.circuitTitle(tags[k.id])?.ifBlank { null }).joinToString("  ")
            Triple(title, rooms, if (range.isEmpty()) types else "$types: $range")
        }
        val colR = 96f
        val textW = w - colR - 12f
        var y = t
        out += Text(l + 6f, y + 13f, "Overzicht punten", 9.5f, bold = true)
        val headTop = y + 18f
        out += Line(l, headTop, r, headTop, 0.8f)
        out += Text(l + 6f, headTop + 11f, "Kring / ruimte", 7.5f, bold = true)
        out += Text(l + colR, headTop + 11f, "Punten", 7.5f, bold = true)
        y = headTop + 15f
        out += Line(l, y, r, y, 0.8f)
        val maxTableY = t + (b - t) * 0.52f
        var shown = 0
        for ((k, rooms, pts) in rows) {
            val lines = wrap(pts, textW, 7f)
            val roomLines = wrap(rooms, colR - 12f, 7f)
            val h = 10f + maxOf(lines.size, roomLines.size) * 9f + 5f
            if (y + h > maxTableY) break
            out += Text(l + 6f, y + 10f, k.fit(w - 12f, 7.5f), 7.5f, bold = true)
            roomLines.forEachIndexed { i, s -> out += Text(l + 6f, y + 20f + i * 9f, s, 7f) }
            lines.forEachIndexed { i, s -> out += Text(l + colR, y + 20f + i * 9f, s, 7f) }
            y += h
            out += Line(l, y, r, y, 0.4f)
            shown++
        }
        if (rows.isEmpty()) { out += Text(l + 6f, y + 11f, "Nog geen punten geplaatst", 7.5f, color = Color.MUTED); y += 16f }
        else if (shown < rows.size) { out += Text(l + 6f, y + 10f, "… nog ${rows.size - shown} kring(en): zie eendraadschema", 7f, color = Color.MUTED); y += 14f }
        out += Rect(l, t, w, y - t, 1f)

        // legend
        y += 12f
        val legendTop = y
        out += Text(l + 6f, y + 13f, "Legende situatieschema (AREI)", 9.5f, bold = true)
        y += 26f
        val used = LinkedHashMap<BlockType, Int>()
        for (p in placed) used.merge(if (Plans.isBoard(p.block)) BlockType.VERDEELBORD else p.block.type, 1, Int::plus)
        val hasDoor = level.rooms.any { r -> r.openings.any { it.kind == OpeningKind.DOOR } }
        val hasWindow = level.rooms.any { r -> r.openings.any { it.kind == OpeningKind.WINDOW } }
        val remarksH = 66f
        for ((type, n) in used) {
            if (y > b - remarksH - 30f) break
            if (type == BlockType.VERDEELBORD) {
                boardSymbol(l + 22f, y, true, out)
                out += Text(l + 46f, y + 3f, "Verdeelbord", 8f)
            } else {
                symbol(type, l + 22f, y, out)
                out += Text(l + 46f, y + 3f, "${legendText(type)} ($n)", 8f)
            }
            y += 22f
        }
        if (lines && y < b - remarksH - 30f) {
            cable(CableRoutes.line(l + 8.0, y + 2.0, l + 36.0, y + 2.0, -6.0).map { (px, py) -> px.toFloat() to py.toFloat() }, out, 1f, Color.ACCENT)
            out += Text(l + 46f, y + 3f, "Kringlijn: punten van dezelfde kring", 8f)
            y += 22f
        }
        if (hasDoor && y < b - remarksH - 30f) {
            out += Line(l + 14f, y + 6f, l + 14f, y - 8f, 1.4f)
            out += Polyline((0..8).map { i -> val a = PI / 2 * i / 8; (l + 14f + 14f * sin(a)).toFloat() to (y + 6f - 14f * cos(a)).toFloat() }, 0.7f)
            out += Line(l + 6f, y + 6f, l + 14f, y + 6f, 2.6f); out += Line(l + 28f, y + 6f, l + 36f, y + 6f, 2.6f)
            out += Text(l + 46f, y + 3f, "Deur (draairichting)", 8f)
            y += 22f
        }
        if (hasWindow && y < b - remarksH - 30f) {
            out += Line(l + 10f, y - 2f, l + 34f, y - 2f, 0.8f); out += Line(l + 10f, y + 2f, l + 34f, y + 2f, 0.8f)
            out += Line(l + 10f, y, l + 34f, y, 0.8f)
            out += Text(l + 46f, y + 3f, "Raam", 8f)
            y += 22f
        }
        if (placed.any { it.block.smart.isNotEmpty() } && y < b - remarksH - 60f) {
            smartSymbol(placed.first { it.block.smart.isNotEmpty() }.block, l + 22f, y + 4f, out)
            out += Text(l + 46f, y + 3f, "Sturingseenheid domotica, bediend:", 8f)
            y += 24f
            for (c in placed.flatMap { it.block.smart }.distinct().sorted()) {
                if (y > b - remarksH - 30f) break
                controlSign(c, l + 22f, y - 2f, out)
                out += Text(l + 46f, y + 1f, c.nl, 8f)
                y += 13f
            }
            y += 6f
        }
        for (kind in level.objects.map { it.kind }.distinct().filter { it != ObjectKind.FURNITURE }.sorted()) {
            if (y > b - remarksH - 30f) break
            supplySymbol(kind, l + 22f, y, out)
            out += Text(l + 46f, y + 3f, when (kind) {
                ObjectKind.METER -> "kWh-teller (aansluiting op het net)"
                ObjectKind.EARTH_SWITCH -> "Aardingsonderbreker"
                else -> "Aardelektrode"
            }, 8f)
            y += 24f
        }
        val wetKinds = level.objects.map { it.wet }.toSet()
        if ((WetKind.BATH in wetKinds || WetKind.SHOWER in wetKinds) && y < b - remarksH - 30f) {
            // the bath (volume 1) and the dotted line of volume 2 around it
            for ((x1, y1, x2, y2) in listOf(listOf(12f, -5f, 30f, -5f), listOf(30f, -5f, 30f, 3f), listOf(30f, 3f, 12f, 3f), listOf(12f, 3f, 12f, -5f)))
                dashed(l + x1, y + y1, l + x2, y + y2, out, 0.8f)
            for ((x1, y1, x2, y2) in listOf(listOf(4f, -11f, 38f, -11f), listOf(38f, -11f, 38f, 9f), listOf(38f, 9f, 4f, 9f), listOf(4f, 9f, 4f, -11f)))
                dashed(l + x1, y + y1, l + x2, y + y2, out, 0.7f, 1.2f, 2.2f)
            out += Text(l + 46f, y + 3f, "Natte zone: V1 = bad/douche, V2 = + 0,60 m (AREI 7.01)", 8f)
            y += 22f
        }
        if (WetKind.SINK in wetKinds && y < b - remarksH - 30f) {
            dashed(l + 6f, y - 2f, l + 34f, y - 2f, out, 0.7f, 1.2f, 2.2f)
            out += Text(l + 10f, y + 7f, "spat", 6.5f, bold = true, color = Color.ACCENT)
            out += Text(l + 46f, y + 3f, "Spatzone lavabo 0,60 m (IP44)", 8f)
            y += 22f
        }
        if (placed.any { it.block.type == BlockType.STOPCONTACT && it.block.splashProof } && y < b - remarksH - 30f) {
            symbol(BlockType.STOPCONTACT, l + 22f, y, out, splashProof = true)
            out += Text(l + 46f, y + 3f, "Contactdoos spatwaterdicht / waterdicht (h)", 8f)
            y += 22f
        }
        if (placed.any { outletsOf(it.block) > 1 } && y < b - remarksH - 30f) {
            multiSymbol(BlockType.STOPCONTACT, 2, l + 22f, y, out)
            out += Text(l + 46f, y + 3f, "2× / 3× = meervoudig (= 1 punt)", 8f)
            y += 22f
        }
        out += Text(l + 10f, y + 3f, "A.3", 8f, bold = true, color = Color.ACCENT)
        out += Text(l + 46f, y + 3f, "Kringletter + puntnummer (eendraadschema)", 8f)
        y += 14f
        out += Rect(l, legendTop, w, y - legendTop, 1f)

        // remarks at the bottom of the panel
        val notes = listOf(
            "Maten indicatief — ter plaatse te bevestigen.",
            "Hoogtes (richtwaarden): schakelaars 1,10 m, stopcontacten 0,25 m (keuken boven werkblad).",
            "Elk punt heeft een eigen nummer; bij een schakelaar staan de punten die hij bedient.",
        )
        var ny = b - remarksH + 10f
        out += Text(l, ny, "Opmerkingen", 8f, bold = true)
        ny += 10f
        for (n in notes) for ((i, s) in wrap(n, w - 10f, 7f).withIndex()) {
            if (ny > b) break
            out += Text(l + if (i == 0) 0f else 7f, ny, (if (i == 0) "• " else "") + s, 7f)
            ny += 9f
        }
    }

    // ------------------------------------------------------------------ cables

    /**
     * The runs of cable. Cables lie in or on the walls: along a wall a run is drawn just inside the room, each circuit
     * a little further from the wall, so parallel cables stay apart. All of them are dashed: walls and symbols are not.
     */
    private fun drawCables(project: Project, level: PlanLevel, view: CableView, names: Map<String, String>, groups: Map<String, Color>, scale: Float,
                           sx: (Double) -> Float, sy: (Double) -> Float, out: MutableList<Shape>, boxes: MutableList<FloatArray>) {
        val circuits = level.cables.map { it.circuitId }.distinct().sortedWith(compareBy({ it != view.circuitId }, { names[it] ?: "~" }))
        // the circuit being laid comes last, on top of the others
        for ((i, id) in circuits.withIndex().reversed()) {
            val active = view.circuitId == null || id == view.circuitId
            val color = if (active) Color.ACCENT else Color.MUTED
            val away = 2.6f * (i % 8)
            fun shown(c: CablePoint): Pair<Float, Float> {
                val (mx, my) = CableRoutes.at(level, c)
                val x = sx(mx) + away; val y = sy(my) + away
                val r = Plans.roomAt(level, mx, my) ?: return x to y
                val dx = minOf(8f + away, (r.w * scale).toFloat() / 3); val dy = minOf(8f + away, (r.h * scale).toFloat() / 3)
                return x.coerceIn(sx(r.x) + dx, sx(r.x + r.w) - dx) to y.coerceIn(sy(r.y) + dy, sy(r.y + r.h) - dy)
            }
            val runs = CableRoutes.ofCircuit(level, id)
            val used = runs.flatMap { it.points }.groupingBy { CableRoutes.at(level, it) }.eachCount()
            val width = if (view.circuitId != null && active) 2f else 1.3f
            var longest: List<Float>? = null; var length = 0f; var letter = color
            for (run in runs) {
                val pts = run.points.map(::shown)
                val colors = CableRoutes.groupsAlong(project, level, run).map { groups[it] ?: color }
                // free arcs go from symbol to symbol
                fun symbolAt(c: CablePoint) = CableRoutes.at(level, c).let { (mx, my) ->
                    val r = Plans.roomAt(level, mx, my)
                    if (r == null) sx(mx) to sy(my) else sx(mx).coerceIn(sx(r.x) + 8f, maxOf(sx(r.x) + 8f, sx(r.x + r.w) - 8f)) to sy(my).coerceIn(sy(r.y) + 8f, maxOf(sy(r.y) + 8f, sy(r.y + r.h) - 8f))
                }
                for (n in 1..run.points.lastIndex) {
                    val arc = run.points[n].arc ?: continue
                    val (ax, ay) = symbolAt(run.points[n - 1]); val (bx, by) = symbolAt(run.points[n])
                    val way = CableRoutes.line(ax.toDouble(), ay.toDouble(), bx.toDouble(), by.toDouble(), arc * scale).map { (x, y) -> x.toFloat() to y.toFloat() }
                    cable(way, out, width, colors[n - 1])
                    for ((a, b) in way.zipWithNext()) {
                        boxes += floatArrayOf(minOf(a.first, b.first) - 1f, minOf(a.second, b.second) - 1f, abs(a.first - b.first) + 2f, abs(a.second - b.second) + 2f)
                    }
                    // the grip to bend it
                    if (view.circuitId != null && active) way[way.size / 2].let { (x, y) -> out += Circle(x, y, 3f, width = 1.4f) }
                }
                // a straight run through a wall may be drawn off its line in the next room: a small step, not a slant
                val pieces = (1..pts.lastIndex).filter { run.points[it].arc == null }.flatMap { n ->
                    val (ax, ay) = CableRoutes.at(level, run.points[n - 1]); val (bx, by) = CableRoutes.at(level, run.points[n])
                    val (pa, pb) = pts[n - 1] to pts[n]
                    when {
                        abs(ay - by) < 0.2 && abs(pa.second - pb.second) > 0.3f -> listOf(pa, pb.first to pa.second, pb)
                        abs(ax - bx) < 0.2 && abs(pa.first - pb.first) > 0.3f -> listOf(pa, pa.first to pb.second, pb)
                        else -> listOf(pa, pb)
                    }.zipWithNext().map { it to colors[n - 1] }
                }
                for ((piece, c) in pieces) {
                    val (a, b) = piece
                    cable(listOf(a, b), out, width, c)
                    // names and numbers keep off the cable
                    if (a.first == b.first || a.second == b.second)
                        boxes += floatArrayOf(minOf(a.first, b.first) - 2f, minOf(a.second, b.second) - 2f, abs(a.first - b.first) + 4f, abs(a.second - b.second) + 4f)
                    val len = kotlin.math.hypot(b.first - a.first, b.second - a.second)
                    if (len > length) { length = len; letter = c; longest = listOf(a.first, a.second, b.first, b.second) }
                }
                for ((n, c) in run.points.withIndex()) {
                    val (x, y) = pts[n]
                    if (c.itemId == null && view.circuitId != null && active) out += Rect(x - 2.5f, y - 2.5f, 5f, 5f, 1.4f, color)
                    // the end of a run without a device: the cable goes to another storey
                    val end = n == 0 || n == run.points.lastIndex
                    if (c.itemId == null && end && used[CableRoutes.at(level, c)] == 1 && project.plan.levels.size > 1) {
                        out += Circle(x, y, 4f, width = 1.2f)
                        out += Text(x + 6f, y - 4f, "andere verdieping", 6.5f, color = colors.getOrNull(maxOf(0, n - 1)) ?: color)
                    }
                }
            }
            // the letter of the circuit beside its longest piece
            longest?.let { (x1, y1, x2, y2) ->
                val flat = abs(x2 - x1) > abs(y2 - y1)
                val spots = listOf(0.5f, 0.3f, 0.7f, 0.15f, 0.85f).map { t -> x1 + (x2 - x1) * t to y1 + (y2 - y1) * t }
                val (x, y) = spots.minBy { (px, py) -> cost(px - 2f, py - 10f, 12f, 12f, boxes, null) }
                val text = (names[id] ?: "?").substringAfterLast(' ')
                // on the side of the middle of the room, away from the wall
                val room = level.rooms.firstOrNull { r -> x > sx(r.x) && x < sx(r.x + r.w) && y > sy(r.y) && y < sy(r.y + r.h) }
                val tx = if (flat) x else if (room != null && x > sx(room.x + room.w / 2)) x - 9f else x + 3f
                val ty = if (!flat) y + 3f else if (room != null && y < sy(room.y + room.h / 2)) y + 9f else y - 2.5f
                out += Text(tx, ty, text, 8f, bold = true, color = letter)
                boxes += floatArrayOf(tx - 1f, ty - 8f, 8f, 9f)
            }
        }
    }

    /** The table of the cable plan: every circuit with its cable, its measured length and the length limit. */
    private fun cablePanel(project: Project, level: PlanLevel, view: CableView, layer: PlanLayer, names: Map<String, String>, groups: Map<String, Color>,
                           l: Float, t: Float, r: Float, b: Float, out: MutableList<Shape>) {
        val w = r - l
        val tags = tagsOf(project)
        val calcs = Calculations.analyze(project).associateBy { it.circuitId }
        val ids = CableRoutes.part(project, level, layer).map { it.circuitId }.distinct().sortedBy { names[it] ?: "~" }
        val remarksH = if (layer == PlanLayer.LIGHT) 101f else 92f
        var y = t
        // the colours of the sheet: under each circuit its groups of lamps, in more columns when there are many
        val wires = if (layer == PlanLayer.LIGHT) CableRoutes.groupMetres(project, level) else emptyMap()
        val groupsOf = ids.associateWith { id -> wires.keys.filter { g -> project.findBlock(id)?.localDescendants()?.any { it.id == g } == true } }
        fun rows(id: String, cols: Int) = (groupsOf.getValue(id).size + cols - 1) / cols
        val cols = (1..3).firstOrNull { n -> ids.sumOf { 37 + rows(it, n) * 10 + if (rows(it, n) > 0) 3 else 0 } + 18f < b - remarksH - 14f - t } ?: 3
        out += Text(l + 6f, y + 13f, "Kabels en lengtes", 9.5f, bold = true)
        y += 18f
        out += Line(l, y, r, y, 0.8f)
        var shown = 0
        for (id in ids) {
            val k = project.findBlock(id) ?: continue
            val m = CableRoutes.measure(project, id) ?: continue
            if (y + 44f > b - remarksH - 14f) break
            val title = listOfNotNull(names[id], k.circuitTitle(tags[id]).ifBlank { null }).joinToString("  ")
            out += Text(l + 6f, y + 11f, title.fit(w - 12f, 8f), 8f, bold = true, color = if (id == view.circuitId) Color.ACCENT else Color.INK)
            out += Text(l + 6f, y + 21f, (if (layer == PlanLayer.ALL) "${k.cableDescription() ?: "kabel ?"} · verste punt ${metres(m.farthestM)} m · totaal ${metres(m.totalM)} m"
            else CableRoutes.metres(project, level, id, layer).let { (len, walls) -> "${k.cableDescription() ?: "kabel ?"} · dit blad ${metres(len)} m (muren ${metres(walls)} m) · kring ${metres(m.totalM)} m" }).fit(w - 12f, 7.5f), 7.5f)
            val max = calcs[id]?.maxLengthM
            val given = k.cableLengthM
            val short = CableRoutes.tooShort(given, m); val long = max != null && m.farthestM > max
            val open = m.open.count { i -> level.items.firstOrNull { it.id == i }?.let { project.findBlock(it.blockId) }?.let { layer == PlanLayer.ALL || CableRoutes.behindSwitch(project, it) == (layer == PlanLayer.LIGHT) } ?: (layer == PlanLayer.ALL) }
            val status = listOfNotNull(
                if (layer == PlanLayer.ALL) null else "verste punt ${metres(m.farthestM)} m",
                given?.let { "in het schema ${metres(it)} m" + if (short) " (te kort)" else "" },
                max?.let { "max. ${metres(kotlin.math.floor(it))} m" + if (long) " (te lang)" else "" },
                if (open > 0) "$open punt(en) zonder kabel" else null,
            ).joinToString(" · ")
            out += Text(l + 6f, y + 31f, status.fit(w - 12f, 7.5f), 7.5f, color = if (short || long || open > 0) Color.ERROR else Color.MUTED)
            y += 37f
            val colW = (w - 12f) / cols
            for ((i, g) in groupsOf.getValue(id).withIndex()) {
                val lead = project.findBlock(g) ?: continue
                val x = l + 6f + colW * (i % cols); val ty = y + 7f + 10f * (i / cols); val color = groups[g] ?: Color.ACCENT
                for (d in 0..2) out += Line(x + 6.6f * d, ty - 2.5f, x + 6.6f * d + CABLE_DASH, ty - 2.5f, 1.3f, color)
                out += Text(x + 23f, ty, names[g] ?: "?", 7.5f, bold = true, color = color)
                val lamps = lead.localDescendants().filter { it.type.isLight }
                val rooms = lamps.map { it.room }.filter { it.isNotBlank() }.distinct().joinToString(", ")
                if (cols == 1) out += Text(x + 62f, ty, rooms.fit(colW - 100f, 7.5f), 7.5f)
                out += Text(x + colW - if (cols == 1) 0f else 8f, ty, "${metres(wires.getValue(g))} m", 7.5f, anchor = Anchor.END)
            }
            if (rows(id, cols) > 0) y += 10f * rows(id, cols) + 3f
            out += Line(l, y, r, y, 0.4f)
            shown++
        }
        if (shown == 0) { out += Text(l + 6f, y + 11f, "Nog geen kabels getekend", 7.5f, color = Color.MUTED); y += 16f }
        else if (shown < ids.size) { out += Text(l + 6f, y + 10f, "… nog ${ids.size - shown} kring(en)", 7f, color = Color.MUTED); y += 14f }
        out += Rect(l, t, w, y - t, 1f)
        val c = project.plan.cabling
        val notes = listOf(
            "Verste punt = kabel van het bord tot het verste punt, met stijgende en dalende stukken; hiermee worden ΔU en Ik berekend.",
            "Kabels op ${metres(c.routeHeightM)} m boven de vloer; per verdieping ${metres(c.storeyM)} m. De stuklijst telt het totaal + ${c.reservePct} %.",
            "Max. = langste kabel waarbij ΔU en de magnetische uitschakeling nog kloppen.",
            when (layer) {
                PlanLayer.POWER -> "Van de schakelaars naar de lampen: zie blad Kabelplan ${PlanLayer.LIGHT.nl}."
                PlanLayer.LIGHT -> "Elke kleur = een groep lampen met haar schakelaar(s). Boog = draad van schakelaar naar lamp of volgende schakelaar, met het stuk langs de muur. Voeding, ook van lampen zonder boog: zie blad Kabelplan stopcontacten."
                else -> null
            },
        ).filterNotNull()
        var ny = b - remarksH + 10f
        out += Text(l, ny, "Opmerkingen", 8f, bold = true)
        ny += 10f
        for (n in notes) for ((i, s) in wrap(n, w - 10f, 7f).withIndex()) {
            if (ny > b) break
            out += Text(l + if (i == 0) 0f else 7f, ny, (if (i == 0) "• " else "") + s, 7f)
            ny += 9f
        }
    }

    private fun legendText(type: BlockType): String = when (type) {
        BlockType.STOPCONTACT -> "Contactdoos met aarding en kinderbescherming"
        BlockType.LICHTPUNT -> "Lichtpunt"
        BlockType.WANDLICHTPUNT -> "Wandlichtpunt"
        BlockType.TL_ARMATUUR -> "Fluorescentie- / ledarmatuur"
        BlockType.PROJECTOR -> "Projector"
        BlockType.NOODVERLICHTING -> "Autonome veiligheidsverlichting"
        BlockType.BEL -> "Bel"
        BlockType.SCHAKELAAR -> "Schakelaar enkelpolig"
        BlockType.WISSELSCHAKELAAR -> "Wisselschakelaar"
        BlockType.KRUISSCHAKELAAR -> "Kruisschakelaar"
        BlockType.DIMMER -> "Dimmer"
        BlockType.DRUKKNOP -> "Drukknop"
        BlockType.BEWEGINGSMELDER -> "Bewegingssensor"
        BlockType.THERMOSTAAT -> "Thermostaat"
        BlockType.TELERUPTOR -> "Impulsschakelaar (teleruptor)"
        BlockType.TIJDSCHAKELAAR -> "Tijdschakelaar (minuterie)"
        BlockType.SCHAKELKLOK -> "Schakelklok"
        BlockType.OMVORMER, BlockType.ZONNEPANELEN, BlockType.THUISBATTERIJ -> type.nl
        BlockType.KOELKAST -> "Koelkast"
        BlockType.DIEPVRIES -> "Diepvriezer"
        else -> "Aansluitpunt ${type.nl.lowercase()}"
    }

    /** Name of the sheet in the title block, short enough to fit: "Situatieschema", "Kabelplan verlichting". */
    fun kind(cables: CableView?, layer: PlanLayer = PlanLayer.ALL): String =
        (if (cables == null) "Situatieschema" else "Kabelplan") + if (layer == PlanLayer.ALL) "" else " ${layer.nl.substringBefore(' ')}"

    /** A whole sheet for the plan screen: frame, title block and the plan of [level] (with [cables]: the cable plan). */
    fun sheet(project: Project, level: PlanLevel, selected: String?, sheetText: String? = null, cables: CableView? = null, layer: PlanLayer = PlanLayer.ALL,
              active: String? = null, extents: List<Double>? = null): Pair<Drawing, Sheet> {
        val kind = kind(cables, layer)
        val plan = layout(project, level, selected = selected, itemHitId = { ITEM_PREFIX + it.id }, roomHits = true, cables = cables, layer = layer,
            screen = true, active = active, extents = extents)
        val frame = SheetFrame.shapes(project, level.name, kind, sheetText ?: kind, plan.ratio.takeIf { it > 0 }?.let { "Schaal 1:$it" } ?: "")
        return Drawing(SheetFrame.PAGE_W, SheetFrame.PAGE_H, frame + plan.shapes, plan.hits, "$kind · ${level.name}") to plan
    }
}
