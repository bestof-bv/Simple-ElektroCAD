package com.simpleelektrocad.core.ai

import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.walk
import com.simpleelektrocad.core.model.Macros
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

    /** A kit without the values nobody described, and without the branches whose source is [unwanted]. */
    private fun Block.withoutSources(unwanted: (BlockType) -> Boolean): Block = copy(
        panels = null, panelWp = null, capacityKwh = null,
        label = if (type == BlockType.ZONNEPANELEN) "" else label,
        children = children.filter { c -> c.walk().none { unwanted(it.type) } || c.walk().any { it.type == BlockType.OMVORMER } }.map { it.withoutSources(unwanted) },
    )

    fun generate(spec: HouseSpec): Block {
        val poles = if (spec.threePhase) 4 else 2
        val main = Block.create(BlockType.DIFFERENTIEEL).copy(
            label = "Hoofddifferentieel", ampere = maxOf(40, spec.mainAmpere), sensitivityMa = 300, rcdType = "A", poles = poles,
        )
        val wet = Block.create(BlockType.DIFFERENTIEEL).copy(
            label = "Differentieel 30mA (natte ruimtes)", ampere = 40, sensitivityMa = 30, rcdType = "A",
        )
        val sources = mutableSetOf<BlockType>()
        val mainCircuits = mutableListOf<Block>()
        val wetCircuits = mutableListOf<Block>()

        fun addCircuit(k: Block, wetZone: Boolean) { if (wetZone) wetCircuits += k else mainCircuits += k }

        // --- sockets: pack per room, wet rooms separately
        data class SocketGroup(val room: String, val count: Int)
        val dryGroups = mutableListOf<SocketGroup>()
        val wetGroups = mutableListOf<SocketGroup>()
        // --- lights
        data class LightGroup(
            val room: String, val lights: Int, val switches: Int, val twoWay: Int = 0, val intermediate: Int = 0,
            /** The kind of every light, in order (lichtpunt, wandlichtpunt, armatuur, projector); short = lichtpunt. */
            val lightTypes: List<BlockType> = emptyList(),
            /** The kind of every ordinary switch, in order (schakelaar, dimmer, drukknop, bewegingsmelder). */
            val switchTypes: List<BlockType> = emptyList(),
            /** Autonomous emergency lights: on the circuit itself, never behind a switch. */
            val emergency: Int = 0,
        )
        val dryLights = mutableListOf<LightGroup>()
        val wetLights = mutableListOf<LightGroup>()

        for (room in spec.rooms) {
            val isWet = Standards.isWetRoom(room.name)
            var lights = 0
            var switches = 0
            var twoWay = 0
            var intermediate = 0
            val lightTypes = mutableListOf<BlockType>()
            val switchTypes = mutableListOf<BlockType>()
            var emergency = 0
            for (item in room.items) {
                when {
                    item.type == BlockType.NOODVERLICHTING -> emergency += item.count
                    item.type.isLight -> { lights += item.count; repeat(item.count) { lightTypes += item.type } }
                    item.type == BlockType.DIMMER || item.type == BlockType.DRUKKNOP || item.type == BlockType.BEWEGINGSMELDER ->
                        { switches += item.count; repeat(item.count) { switchTypes += item.type } }
                    item.type == BlockType.STOPCONTACT ->
                        (if (isWet) wetGroups else dryGroups) += SocketGroup(room.name, item.count)
                    item.type == BlockType.SCHAKELAAR -> { switches += item.count; repeat(item.count) { switchTypes += item.type } }
                    item.type == BlockType.WISSELSCHAKELAAR -> twoWay += item.count
                    item.type == BlockType.KRUISSCHAKELAAR -> intermediate += item.count
                    item.type.isSource -> sources += item.type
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
            if (lights > 0 || switches > 0 || twoWay > 0 || emergency > 0) {
                val plain = if (twoWay >= 2) switches else maxOf(switches, 1)
                val noLights = lights == 0 && switches == 0 && twoWay == 0
                (if (isWet) wetLights else dryLights) += LightGroup(
                    room.name, if (noLights) 0 else maxOf(lights, 1), if (noLights) 0 else plain, twoWay, intermediate,
                    lightTypes, switchTypes, emergency,
                )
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
                if (n + g.lights + g.emergency > Standards.PRACTICAL_LIGHTS_PER_CIRCUIT) flush()
                // the lights in the order they were described, by kind
                val kinds = ArrayDeque(g.lightTypes)
                fun lightBlocks(cnt: Int): List<Block> {
                    val taken = List(cnt) { kinds.removeFirstOrNull() ?: BlockType.LICHTPUNT }
                    return taken.groupBy { it }.map { (t, l) -> Block.create(t).copy(room = g.room, count = l.size) }
                }
                if (g.emergency > 0) { current += Block.create(BlockType.NOODVERLICHTING).copy(room = g.room, count = g.emergency); n += g.emergency }
                // a pair of two-way switches (with intermediate switches between them) takes its share of the lights
                val points = g.switches + if (g.twoWay >= 2) 1 else 0
                var lightsLeft = g.lights
                if (g.twoWay >= 2) {
                    val cnt = (g.lights + points - 1) / points
                    lightsLeft -= cnt
                    val lightsBlocks = lightBlocks(cnt)
                    var chain = Block.create(BlockType.WISSELSCHAKELAAR).copy(room = g.room, children = lightsBlocks)
                    repeat(g.intermediate) { chain = Block.create(BlockType.KRUISSCHAKELAAR).copy(room = g.room, children = listOf(chain)) }
                    current += Block.create(BlockType.WISSELSCHAKELAAR).copy(room = g.room, children = listOf(chain))
                }
                if (g.switches == 0) { n += g.lights; continue }
                // distribute the remaining lights over the ordinary switches
                val per = lightsLeft / g.switches
                var rest = lightsLeft % g.switches
                repeat(g.switches) { i ->
                    val cnt = per + if (rest-- > 0) 1 else 0
                    val switchType = g.switchTypes.getOrNull(i) ?: BlockType.SCHAKELAAR
                    current += Block.create(switchType).copy(room = g.room, children = lightBlocks(cnt))
                }
                n += g.lights
            }
            flush()
        }

        packSockets(dryGroups, false)
        packLights(dryLights, false)
        packSockets(wetGroups, true)
        packLights(wetLights, true)

        // laadpaal: an RCD 30 mA type B of its own for every charging point (AREI 7.22.4)
        val ev = wetCircuits.filter { k -> k.children.any { it.type == BlockType.LAADPAAL } }
        wetCircuits.removeAll(ev)
        val evRcds = ev.map { k ->
            val charger = k.children.first { it.type == BlockType.LAADPAAL }
            val kit = Macros.kit(Macros.Kit.EV, poles)
            kit.copy(children = listOf(Macros.chargerCircuit(charger, poles)))
        }
        // panels, battery and inverter of the description form one source with its own RCD
        val pvRcds = if (sources.isEmpty()) emptyList() else {
            val battery = BlockType.THUISBATTERIJ in sources; val panels = BlockType.ZONNEPANELEN in sources
            val kit = Macros.kit(if (battery) Macros.Kit.PV_BATTERY else Macros.Kit.PV, poles)
            // only what was described, and no invented number of panels or capacity
            listOf(kit.withoutSources { t -> (t == BlockType.ZONNEPANELEN && !panels && battery) })
        }

        val mainChildren = mutableListOf<Block>()
        if (wetCircuits.isNotEmpty()) mainChildren += wet.copy(children = wetCircuits)
        mainChildren += mainCircuits

        val root = Block.create(BlockType.AANSLUITING).copy(
            label = if (spec.threePhase) "Netaansluiting 3N400V" else "Netaansluiting 2x230V",
            ampere = spec.mainAmpere, poles = poles,
            children = listOf(main.copy(children = mainChildren)) + evRcds + pvRcds,
        )
        return RuleEngine.autoFix(root)
    }
}
