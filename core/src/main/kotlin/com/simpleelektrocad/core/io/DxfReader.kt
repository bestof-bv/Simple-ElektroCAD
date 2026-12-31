package com.simpleelektrocad.core.io

import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.model.PlanUnderlay
import com.simpleelektrocad.core.model.UnderlayLayer
import java.io.BufferedReader
import java.io.InputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Reads the lines of an ASCII DXF drawing as an underlay for the floor plan: LINE, LWPOLYLINE, POLYLINE, ARC, CIRCLE,
 * ELLIPSE and SPLINE, also inside blocks. Texts, dimensions and hatches are left out: they are not needed to draw
 * the walls over. Layers that are off or frozen in the drawing are left out as well.
 */
object DxfReader {
    /** Points kept in the project; of a larger drawing the shortest lines (details) go first. */
    const val MAX_POINTS = 80_000
    /** Points read before giving up on more copies of blocks. */
    private const val HARD_LIMIT = 3_000_000
    private const val MAX_DEPTH = 12

    /** @param skipped lines left out because the drawing is too large; @param guessed the unit was not in the file */
    class Result(val underlay: PlanUnderlay, val skipped: Int, val guessed: Boolean)

    private class Path(val layer: String, val pts: DoubleArray)
    private class Insert(val layer: String, val block: String, val x: Double, val y: Double, val sx: Double, val sy: Double,
                         val rot: Double, val cols: Int, val rows: Int, val dx: Double, val dy: Double, val mirrored: Boolean)
    private class Block(val x: Double, val y: Double) { val paths = ArrayList<Path>(); val inserts = ArrayList<Insert>() }

    /** Group codes of one entity. */
    private class Entity(val type: String) {
        val codes = ArrayList<Int>(); val values = ArrayList<String>()
        fun str(c: Int): String? = codes.indexOf(c).let { if (it < 0) null else values[it] }
        fun num(c: Int): Double? = str(c)?.toDoubleOrNull()?.takeIf { it.isFinite() }
        fun num(c: Int, d: Double): Double = num(c) ?: d
        fun int(c: Int): Int = num(c)?.toInt() ?: 0
        fun all(c: Int): DoubleArray { val o = ArrayList<Double>(); for (i in codes.indices) if (codes[i] == c) values[i].toDoubleOrNull()?.let(o::add); return o.toDoubleArray() }
        val layer get() = str(8) ?: "0"
        val visible get() = int(67) == 0 && int(60) == 0
        /** Drawn on the back of the plane: x is mirrored. */
        val mirrored get() = num(230, 1.0) < 0
    }

    /** Metres per unit of \$INSUNITS. */
    private val units = mapOf(1 to 0.0254, 2 to 0.3048, 4 to 0.001, 5 to 0.01, 6 to 1.0, 10 to 0.9144, 14 to 0.1)

    fun read(name: String, input: InputStream): Result {
        val r = input.bufferedReader(Charsets.UTF_8)
        val hiddenLayers = HashSet<String>()
        val blocks = HashMap<String, Block>()
        val model = Block(0.0, 0.0)
        var unit = 0
        var section = ""
        var block: Block? = null
        var inBlockHead = false
        var poly: Entity? = null; val vertices = ArrayList<Entity>()

        fun take(e: Entity) {
            val to = when (section) { "ENTITIES" -> model; "BLOCKS" -> block ?: return; else -> return }
            when (e.type) {
                "POLYLINE" -> { poly = e; vertices.clear(); return }
                "VERTEX" -> { if (poly != null) vertices += e; return }
                "SEQEND" -> { poly?.let { p -> if (p.visible) polyline(p, vertices)?.let(to.paths::add) }; poly = null; return }
            }
            if (!e.visible) return
            if (e.type == "INSERT") to.inserts += Insert(e.layer, e.str(2) ?: return, e.num(10, 0.0), e.num(20, 0.0), e.num(41, 1.0), e.num(42, 1.0),
                Math.toRadians(e.num(50, 0.0)), e.int(70).coerceIn(1, 200), e.int(71).coerceIn(1, 200), e.num(44, 0.0), e.num(45, 0.0), e.mirrored)
            else entity(e)?.let(to.paths::add)
        }

        var cur: Entity? = null
        fun finish() {
            val e = cur ?: return
            cur = null
            when {
                e.type == "SECTION" -> section = e.str(2)?.trim() ?: ""
                e.type == "ENDSEC" -> section = ""
                section == "HEADER" -> {}
                section == "TABLES" && e.type == "LAYER" -> if (e.num(62, 7.0) < 0 || e.int(70) and 1 != 0) e.str(2)?.let(hiddenLayers::add)
                section == "BLOCKS" && e.type == "BLOCK" -> block = Block(e.num(10, 0.0), e.num(20, 0.0)).also { b -> e.str(2)?.let { blocks[it] = b } }
                section == "BLOCKS" && e.type == "ENDBLK" -> block = null
                else -> take(e)
            }
        }
        var header = ""
        var any = false
        while (true) {
            val (code, value) = pair(r) ?: break
            if (code == 0) { finish(); any = true; if (value == "EOF") break; cur = Entity(value) }
            else if (section == "HEADER") { if (code == 9) header = value else if (header == "\$INSUNITS" && code == 70) unit = value.toIntOrNull() ?: 0 }
            else {
                val e = cur ?: continue
                e.codes += code; e.values += value
                // the header variables follow the section name without a new entity
                if (e.type == "SECTION" && code == 2) section = value
            }
        }
        finish()
        if (!any) error(tr("Это не файл DXF или он повреждён."))
        return build(name, model, blocks, hiddenLayers, unit)
    }

    /** The next group code with its value; null at the end of the file. */
    private fun pair(r: BufferedReader): Pair<Int, String>? {
        while (true) {
            val c = r.readLine() ?: return null
            if (c.isBlank()) continue
            val v = r.readLine() ?: return null
            return (c.trim().trimStart('\uFEFF').toIntOrNull() ?: error(tr("Это не файл DXF или он повреждён."))) to v.trim()
        }
    }

    // ------------------------------------------------------------------ entities

    private fun entity(e: Entity): Path? {
        val pts: DoubleArray = when (e.type) {
            "LINE" -> return Path(e.layer, doubleArrayOf(e.num(10) ?: return null, e.num(20) ?: return null, e.num(11) ?: return null, e.num(21) ?: return null))
            "LWPOLYLINE" -> {
                // a bulge (42) belongs to the last vertex before it
                val xs = ArrayList<Double>(); val ys = ArrayList<Double>(); val bs = ArrayList<Double>()
                for (i in e.codes.indices) when (e.codes[i]) {
                    10 -> { xs += e.values[i].toDoubleOrNull() ?: return null; bs += 0.0 }
                    20 -> ys += e.values[i].toDoubleOrNull() ?: return null
                    42 -> if (bs.isNotEmpty()) bs[bs.lastIndex] = e.values[i].toDoubleOrNull() ?: 0.0
                }
                if (xs.size != ys.size) return null
                bulged(xs, ys, bs, e.int(70) and 1 != 0)
            }
            "ARC" -> {
                val a = e.num(50, 0.0); var b = e.num(51, 360.0)
                while (b <= a) b += 360.0
                arc(e.num(10) ?: return null, e.num(20) ?: return null, e.num(40) ?: return null, Math.toRadians(a), Math.toRadians(b))
            }
            "CIRCLE" -> arc(e.num(10) ?: return null, e.num(20) ?: return null, e.num(40) ?: return null, 0.0, 2 * PI)
            "ELLIPSE" -> {
                val cx = e.num(10) ?: return null; val cy = e.num(20) ?: return null
                val ax = e.num(11) ?: return null; val ay = e.num(21) ?: return null; val k = e.num(40, 1.0)
                val a = e.num(41, 0.0); var b = e.num(42, 2 * PI)
                if (b <= a) b += 2 * PI
                val n = steps(b - a)
                // like a line, an ellipse is given in the coordinates of the drawing: never mirrored
                val m = if (e.mirrored) -1.0 else 1.0
                return Path(e.layer, DoubleArray(2 * n + 2) { i ->
                    val t = a + (b - a) * (i / 2) / n
                    if (i % 2 == 0) cx + ax * cos(t) - m * ay * k * sin(t) else cy + ay * cos(t) + m * ax * k * sin(t)
                })
            }
            "SPLINE" -> return spline(e)?.let { Path(e.layer, it) }
            else -> return null
        }
        if (e.mirrored) for (i in pts.indices step 2) pts[i] = -pts[i]
        return Path(e.layer, pts)
    }

    private fun polyline(p: Entity, vertices: List<Entity>): Path? {
        val flags = p.int(70)
        if (flags and (16 or 64) != 0) return null // meshes
        val v = vertices.filter { it.int(70) and 16 == 0 } // without the control points of a smoothed line
        val pts = bulged(v.map { it.num(10, 0.0) }, v.map { it.num(20, 0.0) }, v.map { it.num(42, 0.0) }, flags and 1 != 0)
        if (p.mirrored) for (i in pts.indices step 2) pts[i] = -pts[i]
        return Path(p.layer, pts)
    }

    private fun steps(angle: Double) = ceil(abs(angle) / (PI / 16)).toInt().coerceIn(2, 64)

    private fun arc(cx: Double, cy: Double, r: Double, a: Double, b: Double): DoubleArray {
        val n = steps(b - a)
        return DoubleArray(2 * n + 2) { i -> val t = a + (b - a) * (i / 2) / n; if (i % 2 == 0) cx + r * cos(t) else cy + r * sin(t) }
    }

    /** A line through the points; a bulge is the tangent of a quarter of the angle of the arc to the next point. */
    private fun bulged(xs: List<Double>, ys: List<Double>, bulges: List<Double>, closed: Boolean): DoubleArray {
        val out = ArrayList<Double>()
        val n = xs.size
        for (i in 0 until n) {
            out += xs[i]; out += ys[i]
            val j = if (i + 1 < n) i + 1 else if (closed) 0 else break
            val b = bulges[i]
            if (abs(b) > 1e-6) {
                val dx = xs[j] - xs[i]; val dy = ys[j] - ys[i]
                val angle = 4 * atan(b)
                // the middle of the arc lies beside the middle of the chord
                val k = (1 - b * b) / (4 * b)
                val cx = (xs[i] + xs[j]) / 2 - dy * k; val cy = (ys[i] + ys[j]) / 2 + dx * k
                val m = steps(angle)
                for (s in 1 until m) {
                    val t = angle * s / m; val rx = xs[i] - cx; val ry = ys[i] - cy
                    out += cx + rx * cos(t) - ry * sin(t); out += cy + rx * sin(t) + ry * cos(t)
                }
            }
        }
        if (closed && n > 1) { out += xs[0]; out += ys[0] }
        return out.toDoubleArray()
    }

    private fun spline(e: Entity): DoubleArray? {
        val fx = e.all(11); val fy = e.all(21)
        val cx = e.all(10); val cy = e.all(20); val knots = e.all(40); val d = e.int(71)
        val n = cx.size
        if (n != cy.size || d !in 1..10 || knots.size != n + d + 1 || n <= d)
            return if (fx.size >= 2 && fx.size == fy.size) DoubleArray(2 * fx.size) { if (it % 2 == 0) fx[it / 2] else fy[it / 2] } else null
        val ws = e.all(41).takeIf { it.size == n } ?: DoubleArray(n) { 1.0 }
        val from = knots[d]; val to = knots[n]
        val m = (n * 6).coerceIn(8, 400)
        val out = DoubleArray(2 * m + 2)
        for (i in 0..m) {
            // de Boor, on the weighted points
            val t = from + (to - from) * i / m
            var k = d
            while (k < n - 1 && t >= knots[k + 1]) k++
            val px = DoubleArray(d + 1) { cx[it + k - d] * ws[it + k - d] }
            val py = DoubleArray(d + 1) { cy[it + k - d] * ws[it + k - d] }
            val pw = DoubleArray(d + 1) { ws[it + k - d] }
            for (r in 1..d) for (j in d downTo r) {
                val lo = knots[j + k - d]; val span = knots[j + 1 + k - r] - lo
                val a = if (span == 0.0) 0.0 else (t - lo) / span
                px[j] = (1 - a) * px[j - 1] + a * px[j]; py[j] = (1 - a) * py[j - 1] + a * py[j]; pw[j] = (1 - a) * pw[j - 1] + a * pw[j]
            }
            out[2 * i] = px[d] / pw[d]; out[2 * i + 1] = py[d] / pw[d]
        }
        return out
    }

    // ------------------------------------------------------------------ from the drawing to the plan

    private fun build(name: String, model: Block, blocks: Map<String, Block>, hidden: Set<String>, unit: Int): Result {
        val all = ArrayList<Path>()
        var points = 0
        // a, b, c, d, e, f: x' = a·x + c·y + e, y' = b·x + d·y + f
        fun add(b: Block, m: DoubleArray, layer: String?, depth: Int) {
            for (p in b.paths) {
                if (points > HARD_LIMIT) return
                val l = if (p.layer == "0" && layer != null) layer else p.layer
                if (l in hidden || l.equals("Defpoints", ignoreCase = true) || p.pts.size < 4 || p.pts.any { !it.isFinite() }) continue
                points += p.pts.size / 2
                all += Path(l, DoubleArray(p.pts.size) { i ->
                    if (i % 2 == 0) m[0] * p.pts[i] + m[2] * p.pts[i + 1] + m[4] else m[1] * p.pts[i - 1] + m[3] * p.pts[i] + m[5]
                })
            }
            if (depth >= MAX_DEPTH) return
            for (ins in b.inserts) {
                val sub = blocks[ins.block] ?: continue
                val l = if (ins.layer == "0" && layer != null) layer else ins.layer
                if (l in hidden) continue
                val c = cos(ins.rot); val s = sin(ins.rot)
                for (row in 0 until ins.rows) for (col in 0 until ins.cols) {
                    if (points > HARD_LIMIT) return
                    val ox = ins.x + c * ins.dx * col - s * ins.dy * row; val oy = ins.y + s * ins.dx * col + c * ins.dy * row
                    val n = doubleArrayOf(c * ins.sx, s * ins.sx, -s * ins.sy, c * ins.sy, 0.0, 0.0)
                    n[4] = ox - n[0] * sub.x - n[2] * sub.y; n[5] = oy - n[1] * sub.x - n[3] * sub.y
                    if (ins.mirrored) { n[0] = -n[0]; n[2] = -n[2]; n[4] = -n[4] }
                    add(sub, doubleArrayOf(
                        m[0] * n[0] + m[2] * n[1], m[1] * n[0] + m[3] * n[1], m[0] * n[2] + m[2] * n[3], m[1] * n[2] + m[3] * n[3],
                        m[0] * n[4] + m[2] * n[5] + m[4], m[1] * n[4] + m[3] * n[5] + m[5]), l, depth + 1)
                }
            }
        }
        add(model, doubleArrayOf(1.0, 0.0, 0.0, 1.0, 0.0, 0.0), null, 0)
        if (all.isEmpty()) error(tr("В файле DXF нет линий, которые можно показать."))

        // a few stray lines far away must not shrink the plan to a dot: keep what lies around the bulk of the points
        fun range(axis: Int): Pair<Double, Double> {
            val v = DoubleArray(all.size) { all[it].pts[axis] }.also { it.sort() }
            val lo = v[(v.size * 0.05).toInt()]; val hi = v[((v.size - 1) * 0.95).toInt()]
            // a drawing of a few lines or all in one spot: everything
            if (v.size < 20 || hi - lo < 1e-9) return -Double.MAX_VALUE to Double.MAX_VALUE
            return lo - (hi - lo) to hi + (hi - lo)
        }
        val (x0, x1) = range(0); val (y0, y1) = range(1)
        var kept: List<Path> = all.filter { p -> p.pts.indices.step(2).all { p.pts[it] in x0..x1 && p.pts[it + 1] in y0..y1 } }
        if (kept.isEmpty()) kept = all
        var skipped = 0
        if (kept.sumOf { it.pts.size / 2 } > MAX_POINTS) {
            fun size(p: Path): Double {
                var l = Double.MAX_VALUE; var r = -l; var t = l; var b = -l
                for (i in p.pts.indices step 2) { l = minOf(l, p.pts[i]); r = maxOf(r, p.pts[i]); t = minOf(t, p.pts[i + 1]); b = maxOf(b, p.pts[i + 1]) }
                return hypot(r - l, b - t)
            }
            var n = 0
            val large = kept.map { it to size(it) }.sortedByDescending { it.second }.map { it.first }.takeWhile { n += it.pts.size / 2; n <= MAX_POINTS }
            skipped = kept.size - large.size
            kept = large
        }
        if (kept.isEmpty()) error(tr("В файле DXF нет линий, которые можно показать."))

        var l = Double.MAX_VALUE; var r = -l; var t = l; var b = -l
        for (p in kept) for (i in p.pts.indices step 2) { l = minOf(l, p.pts[i]); r = maxOf(r, p.pts[i]); t = minOf(t, p.pts[i + 1]); b = maxOf(b, p.pts[i + 1]) }
        val size = maxOf(r - l, b - t)
        if (size <= 0) error(tr("В файле DXF нет линий, которые можно показать."))
        // the unit in the file is often left at its default: believe it only when it gives the size of a building
        val given = units[unit]?.takeIf { size * it in 2.0..500.0 }
        val k = given ?: if (size <= 200) 1.0 else if (size <= 6000) 0.01 else 0.001
        val cx = (l + r) / 2; val cy = (t + b) / 2
        val layers = kept.groupBy { it.layer }.map { (layer, paths) ->
            UnderlayLayer(layer, buildString {
                for (p in paths) {
                    val start = length
                    var px = 0L; var py = 0L; var n = 0
                    for (i in p.pts.indices step 2) {
                        // y goes up in the drawing and down on the plan
                        val x = Math.round((p.pts[i] - cx) * k * 1000); val y = Math.round((cy - p.pts[i + 1]) * k * 1000)
                        if (n > 0 && x == px && y == py) continue
                        if (n > 0) append(' ') else if (start > 0) append(';')
                        append(x - px).append(' ').append(y - py)
                        px = x; py = y; n++
                    }
                    if (n < 2) setLength(start)
                }
            })
        }.filter { it.lines.isNotEmpty() }.sortedBy { it.name.lowercase() }
        if (layers.isEmpty()) error(tr("В файле DXF нет линий, которые можно показать."))
        return Result(PlanUnderlay(name, 0.0, 0.0, (r - l) * k, (b - t) * k, opacity = 50, layers = layers), skipped, given == null)
    }
}
