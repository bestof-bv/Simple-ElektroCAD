package com.simpleelektrocad.core.ai

import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Standards
import com.simpleelektrocad.core.rules.RuleEngine

/**
 * Builds a complete, AREI-conform eendraadschema from a [HouseSpec]:
 *  - connection + 300 mA main RCD,
 *  - 30 mA RCD for bathroom and wet appliances,
 *  - socket circuits packed per room with ≤ 8 sockets, 20 A / 2,5 mm²,
 *  - lighting circuits 16 A / 1,5 mm² with switches per room,
 *  - one dedicated circuit per large appliance,
 * and finally runs the rule engine's auto-fix to guarantee a clean result.
 */
object SchemaGenerator {

    fun generate(spec: HouseSpec): Block {
        val poles = if (spec.threePhase) 4 else 2
        val main = Block.create(BlockType.DIFFERENTIEEL).copy(
            label = "Hoofddifferentieel", ampere = maxOf(40, spec.mainAmpere), sensitivityMa = 300, rcdType = "A", poles = poles,
        )
        val wet = Block.create(BlockType.DIFFERENTIEEL).copy(
            label = "Differentieel 30mA (natte ruimtes)", ampere = 40, sensitivityMa = 30, rcdType = "A",
        )
        val mainCircuits = mutableListOf<Block>()
        val wetCircuits = mutableListOf<Block>()

        fun addCircuit(k: Block, wetZone: Boolean) { if (wetZone) wetCircuits += k else mainCircuits += k }

        // --- sockets: pack per room, wet rooms separately
        data class SocketGroup(val room: String, val count: Int)
        val dryGroups = mutableListOf<SocketGroup>()
        val wetGroups = mutableListOf<SocketGroup>()
        // --- lights
        data class LightGroup(val room: String, val lights: Int, val switches: Int, val twoWay: Int = 0, val intermediate: Int = 0)
        val dryLights = mutableListOf<LightGroup>()
        val wetLights = mutableListOf<LightGroup>()

        for (room in spec.rooms) {
            val isWet = Standards.isWetRoom(room.name)
            var lights = 0
            var switches = 0
            var twoWay = 0
            var intermediate = 0
            for (item in room.items) {
                when {
                    item.type == BlockType.STOPCONTACT ->
                        (if (isWet) wetGroups else dryGroups) += SocketGroup(room.name, item.count)
                    item.type == BlockType.LICHTPUNT -> lights += item.count
                    item.type == BlockType.SCHAKELAAR -> switches += item.count
                    item.type == BlockType.WISSELSCHAKELAAR -> twoWay += item.count
                    item.type == BlockType.KRUISSCHAKELAAR -> intermediate += item.count
                    item.type.needsDedicatedCircuit -> repeat(item.count) {
                        val app = Block.create(item.type).copy(room = room.name, poles = if ((item.type == BlockType.KOOKFORNUIS || item.type == BlockType.SAUNA) && spec.threePhase) 4 else 2)
                        val k = Block.dedicatedCircuit(app).let {
                            if (app.poles >= 3) it.copy(ampere = 16, cableSection = 2.5, poles = app.poles) else it
                        }
                        addCircuit(k, isWet || item.type.needs30mA)
                    }
                    else -> repeat(item.count) {
                        // other small fixed consumers get a simple 16 A circuit
                        val (a, s) = Standards.recommendedCircuit(item.type)
                        addCircuit(
                            Block.create(BlockType.AUTOMAAT).copy(ampere = a, cableSection = s, children = listOf(Block.create(item.type).copy(room = room.name))),
                            isWet,
                        )
                    }
                }
            }
            // a single two-way switch is an ordinary switch; intermediate switches need a pair of two-way switches
            if (twoWay == 1) { switches += 1; twoWay = 0 }
            if (twoWay == 0) intermediate = 0
            if (lights > 0 || switches > 0 || twoWay > 0) {
                val plain = if (twoWay >= 2) switches else maxOf(switches, 1)
                (if (isWet) wetLights else dryLights) += LightGroup(room.name, maxOf(lights, 1), plain, twoWay, intermediate)
            }
        }

        fun packSockets(groups: List<SocketGroup>, wetZone: Boolean) {
            var current = mutableListOf<Block>()
            var n = 0
            fun flush() {
                if (current.isNotEmpty()) addCircuit(
                    Block.create(BlockType.AUTOMAAT).copy(ampere = 20, cableSection = 2.5, children = current.toList()), wetZone,
                )
                current = mutableListOf(); n = 0
            }
            for (g in groups) {
                var left = g.count
                while (left > 0) {
                    if (n == Standards.MAX_SOCKETS_PER_CIRCUIT) flush()
                    val take = minOf(left, Standards.MAX_SOCKETS_PER_CIRCUIT - n)
                    // each socket outlet point is a separate block so it is numbered on the drawing
                    current += Block.create(BlockType.STOPCONTACT).copy(room = g.room, count = take)
                    n += take; left -= take
                }
                // keep kitchens on their own circuit(s): heavy use
                if (g.room.lowercase().let { it.contains("keuken") || it.contains("kitchen") || it.contains("кухн") }) flush()
            }
            flush()
        }

        fun packLights(groups: List<LightGroup>, wetZone: Boolean) {
            var current = mutableListOf<Block>()
            var n = 0
            fun flush() {
                if (current.isNotEmpty()) addCircuit(
                    Block.create(BlockType.AUTOMAAT).copy(ampere = 16, cableSection = 1.5, children = current.toList()), wetZone,
                )
                current = mutableListOf(); n = 0
            }
            for (g in groups) {
                if (n + g.lights > Standards.PRACTICAL_LIGHTS_PER_CIRCUIT) flush()
                // a pair of two-way switches (with intermediate switches between them) takes its share of the lights
                val points = g.switches + if (g.twoWay >= 2) 1 else 0
                var lightsLeft = g.lights
                if (g.twoWay >= 2) {
                    val cnt = (g.lights + points - 1) / points
                    lightsLeft -= cnt
                    val lightsBlocks = if (cnt > 0) listOf(Block.create(BlockType.LICHTPUNT).copy(room = g.room, count = cnt)) else emptyList()
                    var chain = Block.create(BlockType.WISSELSCHAKELAAR).copy(room = g.room, children = lightsBlocks)
                    repeat(g.intermediate) { chain = Block.create(BlockType.KRUISSCHAKELAAR).copy(room = g.room, children = listOf(chain)) }
                    current += Block.create(BlockType.WISSELSCHAKELAAR).copy(room = g.room, children = listOf(chain))
                }
                if (g.switches == 0) { n += g.lights; continue }
                // distribute the remaining lights over the ordinary switches
                val per = lightsLeft / g.switches
                var rest = lightsLeft % g.switches
                repeat(g.switches) {
                    val cnt = per + if (rest-- > 0) 1 else 0
                    val lightsBlocks = if (cnt > 0) listOf(Block.create(BlockType.LICHTPUNT).copy(room = g.room, count = cnt)) else emptyList()
                    current += Block.create(BlockType.SCHAKELAAR).copy(room = g.room, children = lightsBlocks)
                }
                n += g.lights
            }
            flush()
        }

        packSockets(dryGroups, false)
        packLights(dryLights, false)
        packSockets(wetGroups, true)
        packLights(wetLights, true)

        // laadpaal: give it its own 30 mA type A RCD as is common practice
        val ev = wetCircuits.filter { k -> k.children.any { it.type == BlockType.LAADPAAL } }
        wetCircuits.removeAll(ev)
        val evRcds = ev.map {
            Block.create(BlockType.DIFFERENTIEEL).copy(label = "Differentieel laadpaal", ampere = 40, sensitivityMa = 30, rcdType = "A", children = listOf(it))
        }

        val mainChildren = mutableListOf<Block>()
        if (wetCircuits.isNotEmpty()) mainChildren += wet.copy(children = wetCircuits)
        mainChildren += evRcds
        mainChildren += mainCircuits

        val root = Block.create(BlockType.AANSLUITING).copy(
            label = if (spec.threePhase) "Netaansluiting 3N400V" else "Netaansluiting 2x230V",
            ampere = spec.mainAmpere, poles = poles,
            children = listOf(main.copy(children = mainChildren)),
        )
        return RuleEngine.autoFix(root)
    }
}
