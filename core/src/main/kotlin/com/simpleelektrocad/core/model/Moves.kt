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

    /** Text of the macro for the picker. */
    fun describe(type: BlockType): String = circuitFor(type).let { k ->
        tr("новый автомат {0} A · {1} мм² + {2}", k.ampere, k.cableSection.toString().replace('.', ','), type.label.lowercase())
    }
}
