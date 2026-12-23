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

/**
 * A bend of a run, or with [itemId] the device it ends at or passes through: such a point goes along with the device.
 * With [arc] the piece that ends here is no straight line but a free arc over the ceiling, as from a switch to its
 * light: how far (m) its middle lies from the straight line, to the right of the direction of the run or (negative) left.
 */
@Serializable
data class CablePoint(val x: Double, val y: Double, val itemId: String? = null, val arc: Double? = null)

/**
 * How the runs on the plan become metres of cable.
 *
 * @param routeHeightM height at which the cables run (2,50 m = above the ceiling, 0 = in the floor): every device
 *   adds the rise or drop from there to its own height.
 * @param storeyM height of a storey, added when a circuit goes on on another level.
 * @param reservePct extra on the total for the material list (ends, waste).
 * @param viaDoors a proposed cable goes through the doorways and the corridor; false: straight on, through the walls.
 */
@Serializable
data class CableSettings(val routeHeightM: Double = 2.5, val storeyM: Double = 2.8, val reservePct: Int = 10, val viaDoors: Boolean = true) {
    fun sanitized() = copy(routeHeightM = routeHeightM.coerceIn(0.0, 10.0), storeyM = storeyM.coerceIn(1.5, 10.0), reservePct = reservePct.coerceIn(0, 50))
}

/**
 * Part of the plan that is designed and printed on a sheet of its own: the power cables from the board to the sockets,
 * the appliances and the switches, or the wires from the switches to their lights. The switches are on both.
 */
enum class PlanLayer(val nl: String, val ru: String) {
    ALL("alles", "всё"), POWER("stopcontacten en schakelaars", "розетки и выключатели"), LIGHT("verlichting", "свет");

    /** Types to choose from when designing this part. */
    fun offers(t: BlockType): Boolean = when (this) {
        ALL -> true
        POWER -> !t.isLight
        LIGHT -> t.isLight || t.isSwitch || t == BlockType.VENTILATIE || t == BlockType.VERDEELBORD
    }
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
     * @param wallM the part of [totalM] that goes up and down the walls
     * @param open the points counted in [missing] (item ids)
     */
    data class Measure(val circuitId: String, val farthestM: Double, val totalM: Double, val orderM: Double, val missing: Int, val wallM: Double = 0.0, val open: Set<String> = emptySet())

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

    // ------------------------------------------------------------------ free arcs

    /** The piece of a run between two points as a line of short pieces: the arc of [CablePoint.arc], else straight on. */
    fun line(ax: Double, ay: Double, bx: Double, by: Double, arc: Double?): List<Pair<Double, Double>> {
        val len = hypot(bx - ax, by - ay)
        if (arc == null || abs(arc) < 1e-6 || len < 1e-6) return listOf(ax to ay, bx to by)
        val nx = -(by - ay) / len; val ny = (bx - ax) / len
        return (0..ARC_STEPS).map { i ->
            val t = i.toDouble() / ARC_STEPS; val h = arc * 4 * t * (1 - t)
            ax + (bx - ax) * t + nx * h to ay + (by - ay) * t + ny * h
        }
    }

    private fun line(level: PlanLevel, a: CablePoint, b: CablePoint): List<Pair<Double, Double>> {
        val (ax, ay) = at(level, a); val (bx, by) = at(level, b)
        return line(ax, ay, bx, by, b.arc)
    }

    private fun length(l: List<Pair<Double, Double>>) = l.zipWithNext().sumOf { (a, b) -> hypot(b.first - a.first, b.second - a.second) }

    private const val ARC_STEPS = 16

    /** Loads that hang on the wire of a switch: the lights and a fan. */
    private fun switched(b: Block) = b.type.isLight || b.type == BlockType.VENTILATIE

    /**
     * What follows on the wire behind each switch on the level: from a two-way switch to the intermediate ones and the
     * second two-way switch, one after the other, and from the (last) switch to its lights, from light to light.
     */
    private fun wires(level: PlanLevel, circuit: Block): List<Pair<PlanItem, PlanItem>> {
        fun items(b: Block) = level.items.filter { it.blockId == b.id }
        val out = mutableListOf<Pair<PlanItem, PlanItem>>()
        for (s in circuit.localDescendants().filter { it.type.isSwitch }) {
            val from = items(s).firstOrNull() ?: continue
            s.children.filter { it.type.isMultiWay }.forEach { next -> items(next).firstOrNull()?.let { out += from to it } }
            val lights = s.children.filter(::switched).flatMap(::items).toMutableList()
            var last = from
            while (lights.isNotEmpty()) {
                val next = lights.minBy { hypot(it.x - last.x, it.y - last.y) }
                lights -= next; out += last to next; last = next
            }
        }
        return out
    }

    /** True when the wire between two devices is a free arc: they are on one wire ([wired]) and in one room. */
    private fun free(p: Project, level: PlanLevel, a: PlanItem, b: PlanItem): Boolean =
        Plans.roomAt(level, a.x, a.y)?.id == Plans.roomAt(level, b.x, b.y)?.id && wired(p, a, b)

    /** A switch with its light or the next switch, or two lights of one switch. */
    private fun wired(p: Project, a: PlanItem, b: PlanItem): Boolean {
        val x = p.findBlock(a.blockId) ?: return false; val y = p.findBlock(b.blockId) ?: return false
        fun on(sw: Block, l: Block) = sw.type.isSwitch && sw.children.any { it.id == l.id } && (switched(l) || l.type.isMultiWay)
        return on(x, y) || on(y, x) || switched(x) && switched(y) && p.rootOf(x.id)?.parentOf(x.id)?.let { on(it, y) } == true
    }

    /** The arc from [a] to [b]: a fifth of the distance, on the side where it stays in the room and clear of other devices. */
    private fun arc(level: PlanLevel, a: PlanItem, b: PlanItem): Double {
        val size = (hypot(b.x - a.x, b.y - a.y) * 0.2).coerceIn(0.15, 0.8)
        val room = Plans.roomAt(level, a.x, a.y)
        val others = level.items.filter { it.id != a.id && it.id != b.id }
        return listOf(size, -size, size / 2, -size / 2).minBy { h ->
            val l = line(a.x, a.y, b.x, b.y, h).drop(1).dropLast(1)
            l.count { (x, y) -> room != null && !room.contains(x, y) } * 10.0 + others.count { o -> l.any { (x, y) -> hypot(x - o.x, y - o.y) < 0.3 } } * 5.0 +
                // of two equal sides the one towards the middle of the room
                (room?.let { r -> l[l.size / 2].let { (x, y) -> hypot(x - r.x - r.w / 2, y - r.y - r.h / 2) } } ?: 0.0) * 0.1 + (if (abs(h) < size) 1.0 else 0.0)
        }.let { Math.round(it * 100) / 100.0 }
    }

    // ------------------------------------------------------------------ power and light

    /** True for a device that gets its wire from a switch: a light, or the next switch of a two-way circuit. */
    fun behindSwitch(p: Project, b: Block): Boolean =
        (switched(b) || b.type.isMultiWay) && p.rootOf(b.id)?.parentOf(b.id)?.type?.isSwitch == true

    /** True when a device stands on the sheet of [layer]. Switches, the board and lights without a switch stand on both. */
    fun shows(p: Project, layer: PlanLayer, b: Block): Boolean = when (layer) {
        PlanLayer.ALL -> true
        PlanLayer.POWER -> b.type.isSwitch || !behindSwitch(p, b)
        PlanLayer.LIGHT -> b.type.isSwitch || b.type.isLight || Plans.isBoard(b) || behindSwitch(p, b)
    }

    /** The switch that leads the group of lamps [b] is in: the first one of a two-way circuit. Null for a device without a switch. */
    fun groupOf(p: Project, b: Block): String? {
        val root = p.rootOf(b.id) ?: return null
        var lead: Block = if (b.type.isSwitch) b else root.parentOf(b.id)?.takeIf { it.type.isSwitch && switched(b) } ?: return null
        while (true) lead = root.parentOf(lead.id)?.takeIf { it.type.isSwitch } ?: return lead.id
    }

    /** The groups of lamps of the project by their leading switch, in the order of the schema. */
    fun groups(p: Project): List<String> = p.roots.flatMap { r -> r.descendants() }
        .filter { b -> behindSwitch(p, b) }.mapNotNull { groupOf(p, it) }.distinct()

    /**
     * A colour number below [count] for every group of lamps. The first groups get a number each; when there are more, a
     * number comes back where its switch is farthest from the ones that have it already.
     */
    fun groupColors(p: Project, count: Int): Map<String, Int> {
        val places = p.plan.levels.flatMap { l -> l.items.map { it.blockId to (l.id to it) } }.groupBy({ it.first }, { it.second })
        val out = LinkedHashMap<String, Int>()
        for (g in groups(p)) {
            fun distance(o: String): Double = places[g].orEmpty().flatMap { (l, a) ->
                places[o].orEmpty().filter { it.first == l }.map { (_, b) -> hypot(a.x - b.x, a.y - b.y) }
            }.minOrNull() ?: 1000.0
            out[g] = if (out.size < count) out.size
            else (0 until count).maxBy { n -> out.filterValues { it == n }.keys.minOf(::distance) }
        }
        return out
    }

    /** The group of lamps each piece of a run belongs to; null for a piece of the power cable. */
    fun groupsAlong(p: Project, level: PlanLevel, c: PlanCable): List<String?> {
        val out = MutableList<String?>(maxOf(0, c.points.size - 1)) { null }
        fun item(i: Int) = level.items.firstOrNull { it.id == c.points[i].itemId }
        val stops = c.points.indices.filter { item(it) != null }
        for ((i, j) in stops.zipWithNext()) if (wired(p, item(i)!!, item(j)!!)) {
            val group = p.findBlock(item(j)!!.blockId)?.let { groupOf(p, it) }
            for (k in i until j) out[k] = group
        }
        return out
    }

    /** What each piece of a run belongs to: [PlanLayer.LIGHT] between devices on the wire of a switch, else [PlanLayer.POWER]. */
    private fun layers(p: Project, level: PlanLevel, c: PlanCable): List<PlanLayer> =
        groupsAlong(p, level, c).map { if (it == null) PlanLayer.POWER else PlanLayer.LIGHT }

    /** Metres of wire on [level] of each group of lamps. */
    fun groupMetres(p: Project, level: PlanLevel): Map<String, Double> {
        val out = LinkedHashMap<String, Double>()
        for (c in level.cables) groupsAlong(p, level, c).forEachIndexed { i, g ->
            if (g != null) out[g] = (out[g] ?: 0.0) + piece(p, level, c.points[i], c.points[i + 1]).first
        }
        return out.mapValues { Math.round(it.value * 10) / 10.0 }
    }

    /** True when the piece of [c] that ends at point [index] belongs to [layer]. */
    fun inLayer(p: Project, level: PlanLevel, c: PlanCable, index: Int, layer: PlanLayer): Boolean =
        layer == PlanLayer.ALL || layers(p, level, c).getOrNull(index - 1) == layer

    /** The runs of [level] as far as they belong to [layer]; a run that is cut in parts gives several. */
    fun part(p: Project, level: PlanLevel, layer: PlanLayer): List<PlanCable> = if (layer == PlanLayer.ALL) level.cables else level.cables.flatMap { c ->
        val l = layers(p, level, c)
        val out = mutableListOf<PlanCable>()
        var from = -1
        for (i in 0..l.size) {
            if (i < l.size && l[i] == layer) { if (from < 0) from = i }
            else if (from >= 0) {
                out += c.copy(id = if (out.isEmpty()) c.id else "${c.id}-${out.size}", points = c.points.subList(from, i + 1).mapIndexed { n, pt -> if (n == 0) pt.copy(arc = null) else pt })
                from = -1
            }
        }
        out
    }

    /** Metres of cable of a circuit on the sheet of [layer], and how many of them go up and down the walls. */
    fun metres(p: Project, level: PlanLevel, circuitId: String, layer: PlanLayer): Pair<Double, Double> {
        val pieces = part(p, level, layer).filter { it.circuitId == circuitId }.flatMap { it.points.zipWithNext() }.map { (a, b) -> piece(p, level, a, b) }
        return Math.round(pieces.sumOf { it.first } * 10) / 10.0 to Math.round(pieces.sumOf { it.second } * 10) / 10.0
    }

    // ------------------------------------------------------------------ measuring

    /** Height of the ceiling lights (m), as in [heightOf]. */
    private const val CEILING = 2.5

    /** Two points are the same node when they are at the same device, or in the same place (1 cm). */
    private fun key(level: PlanLevel, c: CablePoint): String =
        if (c.itemId != null && level.items.any { it.id == c.itemId }) "i:${c.itemId}"
        else "p:${Math.round(c.x * 100)}:${Math.round(c.y * 100)}"

    private class Net(val start: String, val dist: Map<String, Double>, val total: Double, val walls: Double, val freeEnds: List<String>)

    /** Length of the piece between two points with the way up and down the walls at its devices, and that way alone. */
    private fun piece(p: Project, level: PlanLevel, a: CablePoint, b: CablePoint): Pair<Double, Double> {
        fun device(c: CablePoint) = level.items.firstOrNull { it.id == c.itemId }?.let { i -> p.findBlock(i.blockId)?.let { i to it } }
        val x = device(a); val y = device(b)
        // the arc to a light lies on the ceiling, also when the other cables are in the floor
        val height = p.plan.cabling.routeHeightM.let { h -> if (b.arc != null && (x?.second?.type?.isLight == true || y?.second?.type?.isLight == true)) maxOf(h, CEILING) else h }
        val up = listOfNotNull(x, y).sumOf { (i, d) -> abs(height - heightOf(d, Plans.roomAt(level, i.x, i.y)?.name)) }
        return length(line(level, a, b)) + up to up
    }

    private fun net(p: Project, level: PlanLevel, circuitId: String, boardId: String?): Net? {
        val runs = ofCircuit(level, circuitId).filter { it.points.size > 1 }
        if (runs.isEmpty()) return null
        val edges = HashMap<String, MutableList<Pair<String, Double>>>()
        var total = 0.0; var walls = 0.0
        for (r in runs) for ((a, b) in r.points.zipWithNext()) {
            val (len, up) = piece(p, level, a, b)
            val ka = key(level, a); val kb = key(level, b)
            if (ka == kb) continue
            total += len; walls += up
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
        return Net(start, dist, total, walls, edges.filter { (k, e) -> k.startsWith("p:") && k != start && e.size == 1 }.keys.toList())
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
        val open = p.plan.levels.withIndex().flatMap { (i, l) ->
            val reached = nets.firstOrNull { it.first == i }?.second?.dist?.keys.orEmpty()
            l.items.filter { it.blockId in need && "i:${it.id}" !in reached }.map { it.id }
        }.toSet()
        fun r(v: Double) = Math.round(v * 10) / 10.0
        return Measure(circuitId, r(farthest), r(total), r(total * (100 + p.plan.cabling.reservePct) / 100), open.size, r(nets.sumOf { it.second.walls }), open)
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
        val a = last?.let { at(lvl, it) }
        val from = lvl.items.firstOrNull { it.id == last?.itemId }
        // from a switch to its light or the next switch: a free arc; to another device: the way through the doorways, as in a proposal
        val more = (if (from != null && device != null && free(p, lvl, from, device)) listOf(target.copy(arc = arc(lvl, from, device))) else if (a != null && device != null && p.plan.cabling.viaDoors && lvl.rooms.isNotEmpty()) {
            val paths = CablePaths(lvl, listOf(a, target.x to target.y))
            paths.way(mapOf(paths.node(a.first, a.second) to 0.0), setOf(paths.node(target.x, target.y)))
                ?.let { way -> tidy(lvl, way.mapIndexed { i, n -> if (i == way.lastIndex) target else CablePoint(paths.x(n), paths.y(n), if (i == 0) last.itemId else null) }).drop(1) }
        } else null) ?: listOfNotNull(a?.let { bend(lvl, it, target.x to target.y) }, target)
        return p.onLevel(lvl.id) { l -> l.copy(cables = l.cables.map { if (it.id == run.id) it.copy(points = it.points + more) else it }) } to run.id
    }

    /** Takes the last point off a run; a run without a piece left disappears. */
    fun removeLast(p: Project, levelId: String, runId: String): Project = p.onLevel(levelId) { l ->
        l.copy(cables = l.cables.mapNotNull { c -> if (c.id != runId) c else c.copy(points = c.points.dropLast(1)).takeIf { it.points.size > 1 } })
    }

    /** Takes away the cable of a circuit on a level, or only its power cables or the wires behind its switches. */
    fun removeAll(p: Project, levelId: String, circuitId: String, layer: PlanLayer = PlanLayer.ALL): Project = p.onLevel(levelId) { l ->
        val rest = when (layer) { PlanLayer.ALL -> null; PlanLayer.POWER -> PlanLayer.LIGHT; PlanLayer.LIGHT -> PlanLayer.POWER }
        l.copy(cables = l.cables.filter { it.circuitId != circuitId } + (rest?.let { r -> part(p, l, r).filter { it.circuitId == circuitId } } ?: emptyList()))
    }

    /** Puts a new bend in the piece that ends at point [index] of a run. */
    fun insert(p: Project, levelId: String, cableId: String, index: Int, x: Double, y: Double): Project = p.onLevel(levelId) { l ->
        l.copy(cables = l.cables.map { c ->
            if (c.id != cableId || index !in 1..c.points.lastIndex) c else {
                val (ax, ay) = at(l, c.points[index - 1]); val (bx, by) = at(l, c.points[index])
                val end = c.points[index]; val arc = end.arc
                if (arc == null) {
                    val (px, py) = project(x, y, ax, ay, bx, by)
                    c.copy(points = c.points.take(index) + CablePoint(px, py) + c.points.drop(index))
                } else {
                    // on an arc: at its nearest point, and both halves stay arcs
                    val way = line(ax, ay, bx, by, arc)
                    val i = if (way.size < 3) null else (1 until way.lastIndex).minBy { hypot(way[it].first - x, way[it].second - y) }
                    val t = i?.let { it.toDouble() / way.lastIndex } ?: 0.5
                    val (px, py) = i?.let { way[it] } ?: ((ax + bx) / 2 to (ay + by) / 2)
                    c.copy(points = c.points.take(index) + CablePoint(px, py, arc = arc * t * t) + end.copy(arc = arc * (1 - t) * (1 - t)) + c.points.drop(index + 1))
                }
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

    /**
     * The bend of a run of [circuitId] within [tol] metres of ([x], [y]), else the piece of cable there.
     * @param piece which pieces count (run and the index of the point where the piece ends)
     */
    fun hit(level: PlanLevel, circuitId: String, x: Double, y: Double, tol: Double, piece: (PlanCable, Int) -> Boolean = { _, _ -> true }): CableHit? {
        val runs = ofCircuit(level, circuitId)
        runs.flatMap { c -> c.points.mapIndexed { i, pt -> val (px, py) = at(level, pt); hypot(px - x, py - y) to CableHit(c.id, i, false) }
            .filter { (_, h) -> c.points.size < 2 || h.index > 0 && piece(c, h.index) || h.index < c.points.lastIndex && piece(c, h.index + 1) } }
            .minByOrNull { it.first }?.takeIf { it.first <= tol }?.let { return it.second }
        return runs.flatMap { c -> c.points.zipWithNext().mapIndexed { i, (a, b) ->
            line(level, a, b).zipWithNext().minOf { (u, v) ->
                val (px, py) = project(x, y, u.first, u.second, v.first, v.second)
                hypot(px - x, py - y)
            } to CableHit(c.id, i + 1, true)
        }.filter { piece(c, it.second.index) } }.minByOrNull { it.first }?.takeIf { it.first <= tol }?.second
    }

    /** What dragging at ([x], [y]) does to the cable of a circuit; null on a device: that end belongs to the device. */
    fun grip(level: PlanLevel, circuitId: String, x: Double, y: Double, tol: Double, piece: (PlanCable, Int) -> Boolean = { _, _ -> true }): PlanTarget.Cable? {
        val h = hit(level, circuitId, x, y, tol, piece) ?: return null
        val c = level.cables.first { it.id == h.cableId }
        if (h.insert) return PlanTarget.Cable(c.id, h.index, true, x, y)
        val b = c.points[h.index]
        return if (b.itemId != null) null else PlanTarget.Cable(c.id, h.index, false, b.x, b.y)
    }

    /** Drags [t] by ([dx], [dy]) metres; a free arc bends along with the pointer. */
    fun drag(p: Project, levelId: String, t: PlanTarget.Cable, dx: Double, dy: Double): Project =
        if (t.insert && Plans.level(p, levelId)?.cables?.firstOrNull { it.id == t.cableId }?.points?.getOrNull(t.index)?.arc != null)
            p.onLevel(levelId) { l -> l.copy(cables = l.cables.map { c ->
                if (c.id != t.cableId) c else {
                    val (ax, ay) = at(l, c.points[t.index - 1]); val (bx, by) = at(l, c.points[t.index])
                    val len = hypot(bx - ax, by - ay)
                    if (len < 1e-6) c else {
                        val off = ((by - ay) * -(t.x + dx - ax) + (bx - ax) * (t.y + dy - ay)) / len
                        c.copy(points = c.points.mapIndexed { i, pt -> if (i == t.index) pt.copy(arc = grid(off.coerceIn(-len, len))) else pt })
                    }
                }
            }) }
        else moveBend(if (t.insert) insert(p, levelId, t.cableId, t.index, t.x, t.y) else p, levelId, t.cableId, t.index, t.x + dx, t.y + dy)

    /**
     * Proposes the runs of a circuit on a level (replacing those that are there): from the board, every device is joined
     * to the nearest point already reached, through the doorways and the corridor ([CableSettings.viaDoors]) or straight
     * through the walls, with right-angled bends. When the board is on another level the cable comes up straight above it.
     * The wire behind a switch is no part of that: from the switch to its lights, and through two-way and intermediate
     * switches one after the other, it goes as a free arc over the ceiling (to another room: through the doorways).
     * Nothing changes when there is nothing to join.
     * @param layer lay only the power cables, or only the wires behind the switches; the other cables stay
     */
    fun auto(p: Project, levelId: String, circuitId: String, layer: PlanLayer = PlanLayer.ALL): Project {
        val lvl = Plans.level(p, levelId) ?: return p
        val circuit = circuitOf(p, circuitId) ?: return p
        val board = Plans.boardOf(p, circuitId)
        val need = targets(circuit)
        val wires = wires(lvl, circuit)
        val behind = wires.map { it.second.id }.toSet()
        if (layer == PlanLayer.LIGHT) {
            if (wires.isEmpty()) return p
            // a power cable that already passes the lights would double their wires: lay the circuit anew
            if (part(p, lvl, PlanLayer.POWER).any { c -> c.circuitId == circuitId && c.points.any { it.itemId in behind } }) return auto(p, levelId, circuitId)
            return wire(removeAll(p, lvl.id, circuitId, layer), lvl.id, circuitId, wires)
        }
        val open = lvl.items.filter { it.blockId in need && it.id !in behind }.map { CablePoint(it.x, it.y, it.id) }.toMutableList()
        if (open.isEmpty()) return p
        val start = lvl.items.firstOrNull { it.blockId == board?.id }?.let { CablePoint(it.x, it.y, it.id) }
            ?: p.plan.levels.firstNotNullOfOrNull { l -> l.items.firstOrNull { it.blockId == board?.id } }?.let { CablePoint(it.x, it.y) }
            ?: open.removeAt(0)
        if (open.isEmpty() && (wires.isEmpty() || layer == PlanLayer.POWER)) return p
        val feed = if (open.isEmpty()) emptyList() else if (p.plan.cabling.viaDoors && lvl.rooms.isNotEmpty()) throughDoors(lvl, circuitId, start, open) else straight(lvl, circuitId, start, open)
        // the feed first: it starts at the board
        val n = removeAll(p, lvl.id, circuitId, layer).onLevel(lvl.id) { it.copy(cables = feed + it.cables) }
        return if (layer == PlanLayer.POWER) n else wire(n, lvl.id, circuitId, wires)
    }

    /** Lays the wires behind the switches: each goes on where the one before it ended. */
    private fun wire(p: Project, levelId: String, circuitId: String, wires: List<Pair<PlanItem, PlanItem>>): Project {
        var n = p
        val runs = mutableListOf<String>()
        for ((a, b) in wires) {
            val run = runs.firstOrNull { id -> Plans.level(n, levelId)!!.cables.first { it.id == id }.points.last().itemId == a.id }
                ?: PlanCable(circuitId = circuitId, points = listOf(CablePoint(a.x, a.y, a.id))).also { c -> n = n.onLevel(levelId) { it.copy(cables = it.cables + c) } }.id.also { runs += it }
            n = extend(n, levelId, circuitId, run, b.x, b.y, b.id)?.first ?: n
        }
        return n.onLevel(levelId) { l -> l.copy(cables = l.cables.filter { it.circuitId != circuitId || it.points.size > 1 }) }
    }

    /** Every device joined to the nearest point already reached, straight through the walls. */
    private fun straight(lvl: PlanLevel, circuitId: String, start: CablePoint, devices: List<CablePoint>): List<PlanCable> {
        val open = devices.toMutableList()
        val reached = mutableListOf(start)
        val runs = mutableListOf<PlanCable>()
        while (open.isNotEmpty()) {
            val (a, b) = reached.flatMap { r -> open.map { r to it } }.minByOrNull { (r, o) -> abs(r.x - o.x) + abs(r.y - o.y) }!!
            open.remove(b); reached += b
            val piece = listOfNotNull(bend(lvl, a.x to a.y, b.x to b.y), b)
            val i = runs.indexOfFirst { it.points.last() == a }
            if (i >= 0) runs[i] = runs[i].copy(points = runs[i].points + piece) else runs += PlanCable(circuitId = circuitId, points = listOf(a) + piece)
        }
        return runs
    }

    /** Lays what [withoutCable] finds, and leaves the cables that are there; returns the number of circuits. */
    fun autoAll(p: Project, levelId: String, layer: PlanLayer = PlanLayer.ALL): Pair<Project, Int> {
        val open = withoutCable(p, levelId, layer)
        val parts = if (layer == PlanLayer.ALL) listOf(PlanLayer.POWER, PlanLayer.LIGHT) else listOf(layer)
        return parts.fold(p) { q, l -> withoutCable(q, levelId, l).fold(q) { r, id -> auto(r, levelId, id, l) } } to open.size
    }

    /** Circuits with devices to join on a level where they have no power cable, or no wires behind the switches yet. */
    fun withoutCable(p: Project, levelId: String, layer: PlanLayer = PlanLayer.ALL): List<String> {
        val lvl = Plans.level(p, levelId) ?: return emptyList()
        val power = part(p, lvl, PlanLayer.POWER).map { it.circuitId }.toSet()
        val light = part(p, lvl, PlanLayer.LIGHT).map { it.circuitId }.toSet()
        return p.roots.flatMap { it.circuits() }.filter { k ->
            val wires = wires(lvl, k); val behind = wires.map { it.second.id }.toSet()
            val need = targets(k); val board = Plans.boardOf(p, k.id)?.id
            // from the board (on any level) to a device, or between two devices
            val ends = lvl.items.count { it.blockId in need && it.id !in behind }
            val reached = lvl.cables.filter { it.circuitId == k.id }.flatMap { c -> c.points.mapNotNull { it.itemId } }.toSet()
            (layer != PlanLayer.LIGHT && k.id !in power && (ends > 1 || ends == 1 && p.plan.levels.any { l -> l.items.any { it.blockId == board } })) ||
                (layer != PlanLayer.POWER && k.id !in light && behind.any { it !in reached })
        }.map { it.id }
    }

    /** Holes to drill for the cable of a circuit on a level: where it goes to another room or outdoors beside a doorway. */
    fun holes(level: PlanLevel, circuitId: String): Int =
        CablePaths(level, emptyList()).holes(ofCircuit(level, circuitId).flatMap { c -> c.points.zipWithNext().flatMap { (a, b) -> line(level, a, b).zipWithNext() } })

    private fun throughDoors(level: PlanLevel, circuitId: String, start: CablePoint, open: List<CablePoint>): List<PlanCable> {
        val paths = CablePaths(level, (open + start).map { it.x to it.y })
        fun node(c: CablePoint) = paths.node(c.x, c.y)
        val devices = (open + start).groupBy(::node)
        val left = open.map(::node).toMutableSet()
        val runs = mutableListOf<MutableList<Int>>()
        val joints = mutableSetOf(node(start))
        // cheapest at a device, where the cable is connected anyway; a junction box on the way costs a metre
        val reached = hashMapOf(node(start) to 0.0)
        left -= node(start)
        while (left.isNotEmpty()) {
            val way = paths.way(reached, left) ?: break
            val run = runs.firstOrNull { it.last() == way.first() }
            if (run != null) run += way.drop(1) else { runs += way.toMutableList(); joints += way.first() }
            for (n in way) if (n in left) { left -= n; reached[n] = 0.0 } else reached.putIfAbsent(n, 1.0)
        }
        fun points(n: Int): List<CablePoint> = devices[n] ?: listOf(CablePoint(paths.x(n), paths.y(n)))
        val fixed = joints.map { paths.x(it) to paths.y(it) }.toSet()
        val laid = runs.map { r -> PlanCable(circuitId = circuitId, points = tidy(level, r.flatMapIndexed { i, n -> if (i == 0) points(n).takeLast(1) else points(n) }, fixed)) }.toMutableList()
        // devices in one place (above each other) hang on one another
        devices[node(start)]?.filter { it.itemId != null && it != start && it != laid.firstOrNull()?.points?.first() }?.forEach { laid += PlanCable(circuitId = circuitId, points = listOf(start, it)) }
        return laid.filter { it.points.size > 1 }
    }

    /** Leaves out the points in a straight line and steps of less than 20 cm; devices, doorways and [fixed] points stay. */
    private fun tidy(level: PlanLevel, points: List<CablePoint>, fixed: Set<Pair<Double, Double>> = emptySet()): List<CablePoint> {
        fun keep(c: CablePoint) = c.itemId != null || (c.x to c.y) in fixed
        fun pass(l: List<CablePoint>, drop: (CablePoint, CablePoint, CablePoint) -> Boolean): List<CablePoint> {
            val out = mutableListOf<CablePoint>()
            for ((i, c) in l.withIndex()) if (i == 0 || i == l.lastIndex || keep(c) || !drop(out.last(), c, l[i + 1])) out += c
            return out
        }
        fun straight(a: CablePoint, b: CablePoint, c: CablePoint) = (abs(a.x - b.x) < 1e-6 && abs(b.x - c.x) < 1e-6) || (abs(a.y - b.y) < 1e-6 && abs(b.y - c.y) < 1e-6)
        val lines = pass(points, ::straight)
        return pass(lines) { a, b, c ->
            fun step(p: CablePoint, q: CablePoint) = hypot(q.x - p.x, q.y - p.y) < 0.2 && Plans.roomAt(level, p.x, p.y) == Plans.roomAt(level, q.x, q.y)
            step(a, b) || step(b, c)
        }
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
                    pt.copy(x = x, y = y, itemId = if (lost(pt)) null else pt.itemId)
                })
            }.filter { it.points.isNotEmpty() })
        }
        return if (levels == p.plan.levels) p else p.copy(plan = p.plan.copy(levels = levels))
    }
}
