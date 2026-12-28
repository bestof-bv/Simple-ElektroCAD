package com.simpleelektrocad.core.model

import com.simpleelektrocad.core.i18n.label
import com.simpleelektrocad.core.i18n.tr

/** Where a dragged block lands relative to the block it is dropped on. */
enum class Drop { BEFORE, INTO, AFTER }

/** Moving blocks around the schema, also from one supply tree to another. */
object Moves {
    /** Parent the block would get when dropped on [targetId] [where], or null when the drop is not allowed. */
    fun parentFor(p: Project, id: String, targetId: String, where: Drop): Block? {
        if (id == targetId || p.roots.any { it.id == id }) return null
        val node = p.findBlock(id) ?: return null
        val target = p.findBlock(targetId) ?: return null
        if (node.find(targetId) != null) return null // not into itself
        val parent = if (where == Drop.INTO) target else p.rootOf(targetId)?.parentOf(targetId) ?: return null
        return parent.takeIf { node.type in BlockType.allowedChildren(it.type) }
    }

    /** Moves block [id] before, into (as last child) or after [targetId]; unchanged when not allowed. */
    fun move(p: Project, id: String, targetId: String, where: Drop): Project {
        val parent = parentFor(p, id, targetId, where) ?: return p
        val node = p.findBlock(id)!!
        val removed = p.mapRoots { it.remove(id) }
        val targetRoot = removed.rootOf(parent.id) ?: return p
        return removed.mapRoot(targetRoot.id) { r ->
            when (where) {
                Drop.INTO -> r.insert(parent.id, node)
                else -> {
                    val siblings = r.find(parent.id)!!.children
                    val i = siblings.indexOfFirst { it.id == targetId }
                    r.insert(parent.id, node, if (where == Drop.BEFORE) i else i + 1)
                }
            }
        }
    }

    /** Every block [id] can be moved into: breakers, switches and boards whose type takes it. */
    fun targets(p: Project, id: String): List<Block> {
        val node = p.findBlock(id) ?: return emptyList()
        val current = p.rootOf(id)?.parentOf(id)?.id
        return p.roots.flatMap { it.walk().toList() }.filter { t ->
            t.id != current && node.type in BlockType.allowedChildren(t.type) && node.find(t.id) == null
        }
    }
}

/**
 * Macros: what is added with a device when it is put on a group (an RCD) instead of on a circuit.
 * Sockets get a socket circuit, lights and switches a lighting circuit, an appliance its dedicated circuit.
 */
object Macros {
    fun circuitFor(type: BlockType): Block = when (type) {
        BlockType.STOPCONTACT -> Block.create(BlockType.AUTOMAAT).copy(label = "Stopcontacten", ampere = 20, cableSection = 2.5, poles = 2)
        BlockType.LICHTPUNT, BlockType.WANDLICHTPUNT, BlockType.TL_ARMATUUR, BlockType.PROJECTOR, BlockType.NOODVERLICHTING,
        BlockType.SCHAKELAAR, BlockType.WISSELSCHAKELAAR, BlockType.KRUISSCHAKELAAR, BlockType.DIMMER, BlockType.DRUKKNOP,
        BlockType.BEWEGINGSMELDER, BlockType.TELERUPTOR, BlockType.TIJDSCHAKELAAR, BlockType.BEL, BlockType.VENTILATIE ->
            Block.create(BlockType.AUTOMAAT).copy(label = "Verlichting", ampere = 16, cableSection = 1.5, poles = 2)
        else -> Block.dedicatedCircuit(Block.create(type)).copy(children = emptyList())
    }

    /** Ready-made groups for the picker: an RCD of their own with everything behind it. */
    enum class Kit { EV, PV, PV_BATTERY }

    /**
     * The group of a [kit] for a supply of [poles] poles.
     *  - EV (AREI 7.22.4): an RCD of 30 mA type B for this charging point alone, its own breaker and the charger;
     *  - PV (AREI 7.112): an RCD 300 mA type A of its own, a breaker, the inverter and a string of panels behind a DC
     *    switch and surge protection; with a battery the inverter is AC <-> DC and the battery has a DC fuse.
     */
    fun kit(kit: Kit, poles: Int): Block {
        val three = poles >= 4
        val p = if (three) 4 else 2
        fun rcd(label: String, ma: Int, type: String, vararg c: Block) =
            Block.create(BlockType.DIFFERENTIEEL).copy(label = label, ampere = 40, sensitivityMa = ma, rcdType = type, poles = p, children = c.toList())
        if (kit == Kit.EV) return rcd("Differentieel laadpaal", 30, "B", chargerCircuit(Block.create(BlockType.LAADPAAL), poles))
        val string = Block.create(BlockType.DC_SCHEIDER).copy(ampere = 25, children = listOf(
            Block.create(BlockType.DC_OVERSPANNING).copy(children = listOf(
                Block.create(BlockType.ZONNEPANELEN).copy(label = "String 1", panels = 12, panelWp = 440, cableSection = 6.0, dcVolt = 500),
            )),
        ))
        val battery = Block.create(BlockType.DC_ZEKERING).copy(ampere = 63, children = listOf(
            Block.create(BlockType.THUISBATTERIJ).copy(capacityKwh = 10.0, cableSection = 16.0, dcVolt = 200),
        ))
        val inverter = Block.create(BlockType.OMVORMER).copy(
            label = if (kit == Kit.PV_BATTERY) "Hybride omvormer" else "", poles = p, dcVolt = 600, // its power follows from the panels
            children = if (kit == Kit.PV_BATTERY) listOf(string, battery) else listOf(string),
        )
        return rcd("Differentieel zonnepanelen", 300, "A",
            Block.create(BlockType.AUTOMAAT).copy(label = "Zonnepanelen", ampere = if (three) 16 else 25, cableSection = 4.0, poles = p, children = listOf(inverter)))
    }

    /** The breaker of a charging point: 7,4 kW on 230 V, 11 kW on 3N~400 V. */
    fun chargerCircuit(charger: Block, poles: Int): Block {
        val three = poles >= 4
        return Block.create(BlockType.AUTOMAAT).copy(label = "Laadpaal", ampere = if (three) 20 else 40, cableSection = if (three) 4.0 else 10.0, poles = if (three) 4 else 2,
            children = listOf(charger.copy(poles = if (three) 4 else 2, powerW = charger.powerW ?: if (three) 11000 else 7400)))
    }

    /**
     * Where a kit goes for the place [id] the user picked: beside the main RCD, directly at the supply of the board.
     * An RCD type B must not stand behind one of type A or AC: a DC fault current would blind that one (AREI figuur 3.1).
     */
    fun kitHost(root: Block, id: String): Block {
        val path = root.ancestorsOf(id) + listOfNotNull(root.find(id))
        val board = path.lastOrNull { it.type == BlockType.VERDEELBORD } ?: root
        return path.dropWhile { it.id != board.id }.takeWhile { it.type != BlockType.DIFFERENTIEEL && it.type != BlockType.AUTOMAAT }
            .lastOrNull() ?: board
    }

    /** Poles available in the board of [host]: those of its supply or of the breaker that feeds it. */
    fun supplyPoles(root: Block, host: Block): Int =
        (root.ancestorsOf(host.id) + host).lastOrNull { it.type == BlockType.AUTOMAAT || it.type == BlockType.AANSLUITING || it.type == BlockType.HOOFDSCHAKELAAR }?.poles ?: root.poles

    fun insertKit(root: Block, id: String, kit: Kit): Pair<Block, Block> {
        val host = kitHost(root, id)
        val k = kit(kit, supplyPoles(root, host))
        return root.insert(host.id, k) to k
    }

    /** Text of the macro for the picker. */
    fun describe(type: BlockType): String = if (type == BlockType.LAADPAAL) tr("отдельное УЗО 30 mA тип B + автомат + зарядная станция, рядом с главным УЗО") else circuitFor(type).let { k ->
        tr("новый автомат {0} A · {1} мм² + {2}", k.ampere, k.cableSection.toString().replace('.', ','), type.label.lowercase())
    }
}
