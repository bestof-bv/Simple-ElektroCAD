package com.simpleelektrocad.core.model

import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString().substring(0, 8)

/**
 * One node of the eendraadschema tree. Immutable; edit with the helpers in TreeOps.kt.
 *
 * @param ampere rated current of the device (A) — breakers, RCDs, connection.
 * @param poles 2 = single phase (L+N), 4 = three phase (3L+N).
 * @param sensitivityMa RCD sensitivity (30, 100, 300 mA).
 * @param rcdType RCD type: "AC", "A", "B".
 * @param cableSection conductor cross-section in mm² (for circuits).
 * @param cableType e.g. "XVB", "VOB in buis", "EXVB".
 * @param count number of identical items (e.g. a double socket = 2).
 * @param room room / location the item is in.
 */
@Serializable
data class Block(
    val id: String = newId(),
    val type: BlockType,
    val label: String = "",
    val ampere: Int? = null,
    val poles: Int = 2,
    val sensitivityMa: Int? = null,
    val rcdType: String? = null,
    val cableSection: Double? = null,
    val cableType: String? = null,
    val count: Int = 1,
    val room: String = "",
    val powerW: Int? = null,
    val children: List<Block> = emptyList(),
) {
    val effectivePowerW: Int get() = (powerW ?: type.defaultPowerW) * count

    /** e.g. "XVB 3G2,5" */
    fun cableDescription(): String? {
        val s = cableSection ?: return null
        val cores = poles + 1 // + earth
        val sec = if (s % 1.0 == 0.0) s.toInt().toString() else s.toString().replace('.', ',')
        return "${cableType ?: "XVB"} ${cores}G$sec"
    }

    fun displayName(): String = label.ifBlank { type.nl }

    companion object {
        /** Creates a block with sensible Belgian defaults for its type. */
        fun create(type: BlockType): Block = when (type) {
            BlockType.AANSLUITING -> Block(type = type, label = "Netaansluiting", ampere = 40, poles = 2)
            BlockType.HOOFDSCHAKELAAR -> Block(type = type, ampere = 40, poles = 2)
            BlockType.DIFFERENTIEEL -> Block(type = type, ampere = 40, sensitivityMa = 300, rcdType = "A")
            BlockType.AUTOMAAT -> Block(type = type, ampere = 16, cableSection = 2.5, cableType = "XVB")
            else -> Block(type = type)
        }

        /** A circuit breaker sized for a given dedicated appliance, containing it. */
        fun dedicatedCircuit(appliance: Block): Block {
            val (a, s) = Standards.recommendedCircuit(appliance.type)
            val poles = if (appliance.poles == 4) 4 else 2
            return create(BlockType.AUTOMAAT).copy(ampere = a, cableSection = s, poles = poles, children = listOf(appliance))
        }
    }
}

@Serializable
data class Project(
    val name: String = "Mijn woning",
    val address: String = "",
    val installer: String = "",
    val root: Block = defaultRoot(),
) {
    companion object {
        fun defaultRoot(): Block {
            val main = Block.create(BlockType.DIFFERENTIEEL).copy(label = "Hoofddifferentieel")
            return Block.create(BlockType.AANSLUITING).copy(children = listOf(main))
        }
    }
}
