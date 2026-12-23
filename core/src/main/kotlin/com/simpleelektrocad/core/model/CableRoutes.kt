package com.simpleelektrocad.core.model

import kotlinx.serialization.Serializable
import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.hypot

/**
 * A run of cable of one circuit on a level of the floor plan, in plan metres. A circuit can have several runs:
 * branches start on a point of another run.
 */
@Serializable
data class PlanCable(val id: String = newId(), val circuitId: String, val points: List<CablePoint> = emptyList())

/** A bend of a run, or with [itemId] the device it ends at or passes through: such a point goes along with the device. */
@Serializable
data class CablePoint(val x: Double, val y: Double, val itemId: String? = null)

/**
 * How the runs on the plan become metres of cable.
 *
 * @param routeHeightM height at which the cables run (2,50 m = above the ceiling, 0 = in the floor): every device
 *   adds the rise or drop from there to its own height.
 * @param storeyM height of a storey, added when a circuit goes on on another level.
 * @param reservePct extra on the total for the material list (ends, waste).
 */
@Serializable
data class CableSettings(val routeHeightM: Double = 2.5, val storeyM: Double = 2.8, val reservePct: Int = 10) {
    fun sanitized() = CableSettings(routeHeightM.coerceIn(0.0, 10.0), storeyM.coerceIn(1.5, 10.0), reservePct.coerceIn(0, 50))
}

/** What a pointer is on while cables are edited: bend [index] of a run, or ([insert]) the piece before it. */
data class CableHit(val cableId: String, val index: Int, val insert: Boolean)

/** Laying cables on the floor plan and measuring them. */
object CableRoutes {
    /**
     * Measured cable of a circuit.
     * @param farthestM from the board to the farthest point: the length for the voltage drop and the fault current
     * @param totalM all runs together with their rises
     * @param orderM [totalM] with the reserve, for the material list
     * @param missing points of the circuit on the plan that no run reaches
     */
    data class Measure(val circuitId: String, val farthestM: Double, val totalM: Double, val orderM: Double, val missing: Int)

    /** Height above the floor at which a device is usually connected (m). */
    fun heightOf(b: Block, room: String?): Double = when (b.type) {
        BlockType.STOPCONTACT -> if (kitchens.any { (room ?: "").contains(it, ignoreCase = true) }) 1.10 else 0.25
        BlockType.SCHAKELAAR, BlockType.WISSELSCHAKELAAR, BlockType.KRUISSCHAKELAAR, BlockType.DIMMER, BlockType.DRUKKNOP -> 1.10
        BlockType.LICHTPUNT, BlockType.TL_ARMATUUR, BlockType.NOODVERLICHTING -> 2.50
        BlockType.WANDLICHTPUNT, BlockType.PROJECTOR, BlockType.BEWEGINGSMELDER, BlockType.BEL, BlockType.VENTILATIE -> 2.00
        BlockType.THERMOSTAAT, BlockType.VERDEELBORD, BlockType.AANSLUITING, BlockType.OMVORMER, BlockType.TELERUPTOR,
        BlockType.TIJDSCHAKELAAR, BlockType.SCHAKELKLOK, BlockType.TRANSFORMATOR, BlockType.MODULAIR -> 1.50
        BlockType.LAADPAAL, BlockType.BOILER -> 1.20
        else -> 0.50
    }
    private val kitchens = listOf("keuken", "cuisine", "kitchen", "кухня")

    fun ofCircuit(level: PlanLevel, circuitId: String): List<PlanCable> = level.cables.filter { it.circuitId == circuitId }

    /** Items the cable of [circuit] has to reach: its devices on the plan; the DC side of an inverter has its own cables. */
    private fun targets(circuit: Block): Set<String> =
        circuit.localDescendants().filter { !it.type.isDcSource && !it.type.isDcDevice }.map { it.id }.toSet()

    private fun circuitOf(p: Project, id: String): Block? = p.findBlock(id)?.takeIf { it.type == BlockType.AUTOMAAT }

    /** True when the cable of [circuitId] may end at [item]: a device of the circuit, or the board that feeds it. */
    fun belongs(p: Project, circuitId: String, item: PlanItem): Boolean {
        val k = circuitOf(p, circuitId) ?: return false
        return item.blockId in targets(k) || item.blockId == Plans.boardOf(p, circuitId)?.id
    }

    /** Where a point of a run is now: at its device, else where it was put. */
    fun at(level: PlanLevel, c: CablePoint): Pair<Double, Double> =
        c.itemId?.let { id -> level.items.firstOrNull { it.id == id } }?.let { it.x to it.y } ?: (c.x to c.y)

    // ------------------------------------------------------------------ measuring

    /** Two points are the same node when they are at the same device, or in the same place (1 cm). */
    private fun key(level: PlanLevel, c: CablePoint): String =
        if (c.itemId != null && level.items.any { it.id == c.itemId }) "i:${c.itemId}"
        else "p:${Math.round(c.x * 100)}:${Math.round(c.y * 100)}"

    private class Net(val start: String, val dist: Map<String, Double>, val total: Double, val freeEnds: List<String>)

    private fun net(p: Project, level: PlanLevel, circuitId: String, boardId: String?): Net? {
        val runs = ofCircuit(level, circuitId).filter { it.points.size > 1 }
        if (runs.isEmpty()) return null
        val edges = HashMap<String, MutableList<Pair<String, Double>>>()
        /** The rise or drop from the height of the route to the device of this point. */
        fun rise(c: CablePoint): Double {
            val item = level.items.firstOrNull { it.id == c.itemId } ?: return 0.0
            val b = p.findBlock(item.blockId) ?: return 0.0
            return abs(p.plan.cabling.routeHeightM - heightOf(b, Plans.roomAt(level, item.x, item.y)?.name))
        }
        var total = 0.0
        for (r in runs) for ((a, b) in r.points.zipWithNext()) {
            val (ax, ay) = at(level, a); val (bx, by) = at(level, b)
            val len = hypot(bx - ax, by - ay) + rise(a) + rise(b)
            val ka = key(level, a); val kb = key(level, b)
            if (ka == kb) continue
            total += len
            edges.getOrPut(ka) { mutableListOf() } += kb to len
            edges.getOrPut(kb) { mutableListOf() } += ka to len
        }
        if (edges.isEmpty()) return null
        val start = level.items.firstOrNull { it.blockId == boardId }?.let { "i:${it.id}" }?.takeIf { it in edges } ?: key(level, runs.first().points.first())
        val dist = HashMap<String, Double>()
        val queue = PriorityQueue<Pair<String, Double>>(compareBy { it.second })
        queue += start to 0.0
        while (queue.isNotEmpty()) {
            val (n, d) = queue.poll()
            if (n in dist) continue
            dist[n] = d
            for ((m, l) in edges[n].orEmpty()) if (m !in dist) queue += m to d + l
        }
        return Net(start, dist, total, edges.filter { (k, e) -> k.startsWith("p:") && k != start && e.size == 1 }.keys.toList())
    }

    /** Measures the runs of a circuit over all levels; null when nothing is laid. */
    fun measure(p: Project, circuitId: String): Measure? {
        if (p.plan.levels.none { l -> l.cables.any { it.circuitId == circuitId } }) return null
        val circuit = circuitOf(p, circuitId) ?: return null
        val board = Plans.boardOf(p, circuitId)
        val nets = p.plan.levels.mapIndexedNotNull { i, l -> net(p, l, circuitId, board?.id)?.let { i to it } }
        if (nets.isEmpty()) return null
        // the cable starts on the level of the board (else the first one with cable) and goes up or down from there
        val boardLevel = p.plan.levels.indexOfFirst { l -> l.items.any { it.blockId == board?.id } }.takeIf { it >= 0 } ?: nets.first().first
        val base = nets.firstOrNull { it.first == boardLevel }?.second
        val riser = base?.let { n -> n.freeEnds.mapNotNull { n.dist[it] }.maxOrNull() } ?: 0.0
        var farthest = base?.dist?.values?.maxOrNull() ?: 0.0
        var total = 0.0
        for ((i, n) in nets) {
            val up = abs(i - boardLevel) * p.plan.cabling.storeyM
            total += n.total + up
            if (i != boardLevel) farthest = maxOf(farthest, riser + up + (n.dist.values.maxOrNull() ?: 0.0))
        }
        val need = targets(circuit)
        val missing = p.plan.levels.withIndex().sumOf { (i, l) ->
            val reached = nets.firstOrNull { it.first == i }?.second?.dist?.keys.orEmpty()
            l.items.count { it.blockId in need && "i:${it.id}" !in reached }
        }
        fun r(v: Double) = Math.round(v * 10) / 10.0
        return Measure(circuitId, r(farthest), r(total), r(total * (100 + p.plan.cabling.reservePct) / 100), missing)
    }

    /** [root] with the measured length in every circuit that has runs on the plan and no length of its own. */
    fun withLengths(p: Project, root: Block): Block {
        val ids = p.plan.levels.flatMap { l -> l.cables.map { it.circuitId } }.toSet()
        return ids.fold(root) { r, id ->
            val k = r.find(id) ?: return@fold r
            if (k.cableLengthM != null) r else measure(p, id)?.let { m -> r.update(id) { it.copy(cableLengthM = m.farthestM) } } ?: r
        }
    }

    /** The given length is clearly shorter than the cable on the plan (more than 5 % and half a metre). */
    fun tooShort(givenM: Double?, m: Measure): Boolean = givenM != null && m.farthestM - givenM > maxOf(0.5, m.farthestM * 0.05)

    // ------------------------------------------------------------------ editing

    private fun Project.onLevel(levelId: String, f: (PlanLevel) -> PlanLevel): Project =
        copy(plan = plan.copy(levels = plan.levels.map { if (it.id == levelId) f(it) else it }))

    private fun grid(v: Double) = Math.round(v * 20) / 20.0

    /** The bend between two points that are not in line: the one closest to a wall, where cables usually run. */
    private fun bend(level: PlanLevel, a: Pair<Double, Double>, b: Pair<Double, Double>): CablePoint? {
        if (abs(a.first - b.first) < 0.2 || abs(a.second - b.second) < 0.2) return null
        fun wall(x: Double, y: Double) = Plans.roomAt(level, x, y)?.let { r -> minOf(minOf(x - r.x, r.x + r.w - x), minOf(y - r.y, r.y + r.h - y)) } ?: 50.0
        return listOf(b.first to a.second, a.first to b.second).minByOrNull { (x, y) -> wall(x, y) }!!.let { (x, y) -> CablePoint(x, y) }
    }

    private fun item(level: PlanLevel, id: String?): CablePoint? = level.items.firstOrNull { it.id == id }?.let { CablePoint(it.x, it.y, it.id) }

    /**
     * Continues run [runId] of a circuit to ([x], [y]), or to device [itemId], with a right-angled bend where needed.
     * Without a run a new one starts: at the board when the circuit has no cable yet and its board is on this level,
     * else on the cable under the pointer (a branch), else at the pointer itself (a riser from another level).
     * Returns the project and the id of the run; null when the device belongs to another circuit.
     */
    fun extend(p: Project, levelId: String, circuitId: String, runId: String?, x: Double, y: Double, itemId: String? = null): Pair<Project, String>? {
        val lvl = Plans.level(p, levelId) ?: return null
        circuitOf(p, circuitId) ?: return null
        val device = lvl.items.firstOrNull { it.id == itemId }
        if (device != null && !belongs(p, circuitId, device)) return null
        val run = lvl.cables.firstOrNull { it.id == runId && it.circuitId == circuitId }
        var target = item(lvl, itemId) ?: CablePoint(grid(x), grid(y))
        if (run == null) {
            val board = lvl.items.firstOrNull { it.blockId == Plans.boardOf(p, circuitId)?.id }
            val on = if (device == null) hit(lvl, circuitId, x, y, 0.4) else null
            val from = PlanCable(circuitId = circuitId)
            return when {
                ofCircuit(lvl, circuitId).isEmpty() && board != null && board.id != itemId ->
                    extend(p.onLevel(lvl.id) { it.copy(cables = it.cables + from.copy(points = listOf(item(lvl, board.id)!!))) }, levelId, circuitId, from.id, x, y, itemId)
                on != null -> {
                    // a branch: on the bend that is there, or on a new one in the piece under the pointer
                    val n = if (on.insert) insert(p, levelId, on.cableId, on.index, x, y) else p
                    val c = Plans.level(n, levelId)!!.cables.first { it.id == on.cableId }.points[on.index]
                    n.onLevel(lvl.id) { it.copy(cables = it.cables + from.copy(points = listOf(c))) } to from.id
                }
                else -> p.onLevel(lvl.id) { it.copy(cables = it.cables + from.copy(points = listOf(target))) } to from.id
            }
        }
        val last = run.points.lastOrNull()
        if (last != null) {
            val a = at(lvl, last)
            // nearly in line: exactly in line
            if (target.itemId == null) target = target.copy(x = if (abs(target.x - a.first) < 0.2) a.first else target.x, y = if (abs(target.y - a.second) < 0.2) a.second else target.y)
            if (key(lvl, last) == key(lvl, target)) return p to run.id
        }
        val more = listOfNotNull(last?.let { bend(lvl, at(lvl, it), target.x to target.y) }, target)
        return p.onLevel(lvl.id) { l -> l.copy(cables = l.cables.map { if (it.id == run.id) it.copy(points = it.points + more) else it }) } to run.id
    }

    /** Takes the last point off a run; a run without a piece left disappears. */
    fun removeLast(p: Project, levelId: String, runId: String): Project = p.onLevel(levelId) { l ->
        l.copy(cables = l.cables.mapNotNull { c -> if (c.id != runId) c else c.copy(points = c.points.dropLast(1)).takeIf { it.points.size > 1 } })
    }

    fun removeAll(p: Project, levelId: String, circuitId: String): Project =
        p.onLevel(levelId) { l -> l.copy(cables = l.cables.filter { it.circuitId != circuitId }) }

    /** Puts a new bend in the piece that ends at point [index] of a run. */
    fun insert(p: Project, levelId: String, cableId: String, index: Int, x: Double, y: Double): Project = p.onLevel(levelId) { l ->
        l.copy(cables = l.cables.map { c ->
            if (c.id != cableId || index !in 1..c.points.lastIndex) c else {
                val (ax, ay) = at(l, c.points[index - 1]); val (bx, by) = at(l, c.points[index])
                val (px, py) = project(x, y, ax, ay, bx, by)
                c.copy(points = c.points.take(index) + CablePoint(px, py) + c.points.drop(index))
            }
        })
    }

    /** Moves bend [index] of a run to ([x], [y]); it sticks to the lines of its neighbours. Branches on it go along. */
    fun moveBend(p: Project, levelId: String, cableId: String, index: Int, x: Double, y: Double): Project = p.onLevel(levelId) { l ->
        val c = l.cables.firstOrNull { it.id == cableId } ?: return@onLevel l
        val old = c.points.getOrNull(index)?.takeIf { it.itemId == null } ?: return@onLevel l
        val near = listOfNotNull(c.points.getOrNull(index - 1), c.points.getOrNull(index + 1)).map { at(l, it) }
        fun stick(v: Double, lines: List<Double>) = lines.minByOrNull { abs(it - v) }?.takeIf { abs(it - v) < 0.15 } ?: grid(v)
        val nx = stick(x, near.map { it.first }); val ny = stick(y, near.map { it.second })
        val k = key(l, old)
        l.copy(cables = l.cables.map { o -> if (o.circuitId != c.circuitId) o else o.copy(points = o.points.map { if (it.itemId == null && key(l, it) == k) it.copy(x = nx, y = ny) else it }) })
    }

    private fun project(x: Double, y: Double, ax: Double, ay: Double, bx: Double, by: Double): Pair<Double, Double> {
        val d = (bx - ax) * (bx - ax) + (by - ay) * (by - ay)
        if (d < 1e-9) return ax to ay
        val t = (((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / d).coerceIn(0.0, 1.0)
        return ax + t * (bx - ax) to ay + t * (by - ay)
    }

    /** The bend of a run of [circuitId] within [tol] metres of ([x], [y]), else the piece of cable there. */
    fun hit(level: PlanLevel, circuitId: String, x: Double, y: Double, tol: Double): CableHit? {
        val runs = ofCircuit(level, circuitId)
        runs.flatMap { c -> c.points.mapIndexed { i, pt -> val (px, py) = at(level, pt); hypot(px - x, py - y) to CableHit(c.id, i, false) } }
            .minByOrNull { it.first }?.takeIf { it.first <= tol }?.let { return it.second }
        return runs.flatMap { c -> c.points.zipWithNext().mapIndexed { i, (a, b) ->
            val (ax, ay) = at(level, a); val (bx, by) = at(level, b)
            val (px, py) = project(x, y, ax, ay, bx, by)
            hypot(px - x, py - y) to CableHit(c.id, i + 1, true)
        } }.minByOrNull { it.first }?.takeIf { it.first <= tol }?.second
    }

    /** What dragging at ([x], [y]) does to the cable of a circuit; null on a device: that end belongs to the device. */
    fun grip(level: PlanLevel, circuitId: String, x: Double, y: Double, tol: Double): PlanTarget.Cable? {
        val h = hit(level, circuitId, x, y, tol) ?: return null
        val c = level.cables.first { it.id == h.cableId }
        if (h.insert) return PlanTarget.Cable(c.id, h.index, true, x, y)
        val b = c.points[h.index]
        return if (b.itemId != null) null else PlanTarget.Cable(c.id, h.index, false, b.x, b.y)
    }

    /** Drags [t] by ([dx], [dy]) metres. */
    fun drag(p: Project, levelId: String, t: PlanTarget.Cable, dx: Double, dy: Double): Project =
        moveBend(if (t.insert) insert(p, levelId, t.cableId, t.index, t.x, t.y) else p, levelId, t.cableId, t.index, t.x + dx, t.y + dy)

    /**
     * Proposes the runs of a circuit on a level (replacing those that are there): from the board, every device is joined
     * to the nearest point already reached, with right-angled bends. When the board is on another level the cable comes
     * up straight above it. Nothing changes when there is nothing to join.
     */
    fun auto(p: Project, levelId: String, circuitId: String): Project {
        val lvl = Plans.level(p, levelId) ?: return p
        val circuit = circuitOf(p, circuitId) ?: return p
        val board = Plans.boardOf(p, circuitId)
        val need = targets(circuit)
        val open = lvl.items.filter { it.blockId in need }.map { CablePoint(it.x, it.y, it.id) }.toMutableList()
        if (open.isEmpty()) return p
        val start = lvl.items.firstOrNull { it.blockId == board?.id }?.let { CablePoint(it.x, it.y, it.id) }
            ?: p.plan.levels.firstNotNullOfOrNull { l -> l.items.firstOrNull { it.blockId == board?.id } }?.let { CablePoint(it.x, it.y) }
            ?: open.removeAt(0)
        if (open.isEmpty()) return p
        val reached = mutableListOf(start)
        val runs = mutableListOf<PlanCable>()
        while (open.isNotEmpty()) {
            val (a, b) = reached.flatMap { r -> open.map { r to it } }.minByOrNull { (r, o) -> abs(r.x - o.x) + abs(r.y - o.y) }!!
            open.remove(b); reached += b
            val piece = listOfNotNull(bend(lvl, a.x to a.y, b.x to b.y), b)
            val i = runs.indexOfFirst { it.points.last() == a }
            if (i >= 0) runs[i] = runs[i].copy(points = runs[i].points + piece) else runs += PlanCable(circuitId = circuitId, points = listOf(a) + piece)
        }
        return removeAll(p, lvl.id, circuitId).onLevel(lvl.id) { it.copy(cables = it.cables + runs) }
    }

    /**
     * Keeps the runs in step with the schema: runs of deleted circuits go, a point at a device that is gone or moved to
     * another circuit becomes a plain bend (at the end of a run it is dropped).
     */
    fun clean(p: Project): Project {
        if (p.plan.levels.all { it.cables.isEmpty() }) return p
        val levels = p.plan.levels.map { l ->
            l.copy(cables = l.cables.filter { circuitOf(p, it.circuitId) != null }.map { c ->
                fun lost(pt: CablePoint) = pt.itemId != null && l.items.firstOrNull { it.id == pt.itemId }?.let { belongs(p, c.circuitId, it) } != true
                val kept = c.points.dropLastWhile(::lost)
                c.copy(points = kept.map { pt ->
                    val (x, y) = at(l, pt)
                    CablePoint(x, y, if (lost(pt)) null else pt.itemId)
                })
            }.filter { it.points.isNotEmpty() })
        }
        return if (levels == p.plan.levels) p else p.copy(plan = p.plan.copy(levels = levels))
    }
}
