package com.simpleelektrocad.core.model

import kotlinx.serialization.Serializable
import kotlin.math.hypot

/** Which circuit lines (kringlijnen) the situatieschema shows. */
@Serializable
enum class CircuitLines { ALL, ACTIVE, NONE }

/** Two points of the same circuit joined on the situatieschema; [groupId]: the switch whose lamps they are, null for the supply. */
data class CircuitLink(val circuitId: String, val groupId: String?, val from: PlanItem, val to: PlanItem)

/**
 * Lines that show which points belong together: from a switch to its lamps, and along the other points of a circuit.
 * They show the connection, not the way of the cable: that is on the cable plan ([CableRoutes]).
 */
object CircuitLinks {
    /** The breaker that feeds block [id]. */
    fun circuitOf(p: Project, id: String): String? =
        p.rootOf(id)?.ancestorsOf(id)?.lastOrNull { it.type == BlockType.AUTOMAAT }?.id

    fun of(p: Project, level: PlanLevel, layer: PlanLayer = PlanLayer.ALL): List<CircuitLink> {
        class Point(val item: PlanItem, val block: Block, val circuit: String)
        val points = level.items.mapNotNull { i ->
            val b = p.findBlock(i.blockId)?.takeIf { !Plans.isBoard(it) && CableRoutes.shows(p, layer, it) } ?: return@mapNotNull null
            Point(i, b, circuitOf(p, b.id) ?: return@mapNotNull null)
        }
        fun away(a: Point, b: Point) = hypot(a.item.x - b.item.x, a.item.y - b.item.y)
        val out = mutableListOf<CircuitLink>()
        for ((circuit, all) in points.groupBy { it.circuit }) {
            /** From the last point on to the nearest one that is left. */
            fun chain(first: Point, rest: List<Point>, group: String?) {
                val left = rest.toMutableList()
                var at = first
                while (left.isNotEmpty()) {
                    val next = left.minBy { away(at, it) }
                    out += CircuitLink(circuit, group, at.item, next.item)
                    left -= next; at = next
                }
            }
            val groups = all.groupBy { CableRoutes.groupOf(p, it.block) }
            for ((group, members) in groups) {
                if (group == null) continue
                val (switches, lamps) = members.partition { it.block.type.isSwitch }
                val lead = switches.firstOrNull { it.block.id == group } ?: switches.firstOrNull()
                if (lead == null) { chain(lamps.first(), lamps.drop(1), group); continue }
                chain(lead, lamps, group)
                // the other switches of a two-way circuit go to the nearest lamp
                for (s in switches - lead) (lamps.ifEmpty { listOf(lead) }).minBy { away(s, it) }.let { out += CircuitLink(circuit, group, s.item, it.item) }
            }
            // sockets, appliances and lamps without a switch: start at an end of the row, the point farthest from the middle
            val others = groups[null] ?: continue
            val mx = others.map { it.item.x }.average(); val my = others.map { it.item.y }.average()
            val first = others.maxBy { hypot(it.item.x - mx, it.item.y - my) }
            chain(first, others - first, null)
        }
        return out
    }
}
