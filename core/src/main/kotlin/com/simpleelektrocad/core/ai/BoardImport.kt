package com.simpleelektrocad.core.ai

import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.newId

/**
 * Turns a flat list of devices recognised on a photo (of a distribution board or of a paper
 * eendraadschema) into a block tree. A flat list with parent references is far more robust to
 * produce from vision than a nested tree.
 */
object BoardImport {

    data class Device(
        val ref: String,
        val parentRef: String,
        val kind: String,
        val tag: String = "",
        val label: String = "",
        val ampere: Int = 0,
        val poles: Int = 0,
        val sensitivityMa: Int = 0,
        val rcdType: String = "",
        val curve: String = "",
        val cable: String = "",
        val count: Int = 1,
        val room: String = "",
    )

    data class Cable(val type: String, val cores: Int, val section: Double)

    /** Parses "XVB 3G2,5", "XVB 5xG10", "EXVB 3xG2.5", "XVB 4x10", "VOB 2,5" … */
    fun parseCable(text: String): Cable? {
        val t = text.trim().replace(',', '.')
        if (t.isBlank()) return null
        val type = Regex("^([A-Za-z-]+)").find(t)?.groupValues?.get(1)?.uppercase()?.trimEnd('-') ?: "XVB"
        Regex("(\\d+)\\s*[xX×]?\\s*[Gg]?\\s*(\\d+(?:\\.\\d+)?)\\s*(mm)?").findAll(t).forEach { m ->
            val cores = m.groupValues[1].toInt()
            val sec = m.groupValues[2].toDouble()
            if (cores in 2..7 && sec in 0.5..300.0) return Cable(type, cores, sec)
        }
        Regex("(\\d+(?:\\.\\d+)?)").find(t.substringAfter(type, t))?.let {
            val sec = it.value.toDouble()
            if (sec in 0.5..300.0) return Cable(type, 3, sec)
        }
        return null
    }

    fun kindOf(kind: String): BlockType? {
        val k = kind.trim().uppercase()
        runCatching { return BlockType.valueOf(k) }
        return when {
            k.contains("TELLER") || k.contains("METER") || k.contains("AANSLUIT") -> BlockType.AANSLUITING
            k.contains("HOOFDSCHAK") || k.contains("MAIN") -> BlockType.HOOFDSCHAKELAAR
            k.contains("DIFF") || k.contains("RCD") || k.contains("FI") -> BlockType.DIFFERENTIEEL
            k.contains("AUTOM") || k.contains("BREAKER") || k.contains("MCB") -> BlockType.AUTOMAAT
            k.contains("BORD") || k.contains("BOARD") -> BlockType.VERDEELBORD
            else -> TextParser.detectItem(kind)
        }
    }

    fun build(devices: List<Device>, mainAmpere: Int = 40, mainPoles: Int = 2): Block {
        val byRef = devices.associateBy { it.ref }
        val children = devices.groupBy { it.parentRef.takeIf { p -> p in byRef && p != it.ref } ?: "" }

        fun toBlock(d: Device): Block? {
            val type = kindOf(d.kind) ?: return null
            val cable = parseCable(d.cable)
            var b = Block.create(type).copy(
                id = newId(),
                label = d.label.trim(),
                tag = d.tag.trim().let { if (it.isNotEmpty() && !it.startsWith("-")) "-$it" else it },
                count = d.count.coerceIn(1, 99),
                room = d.room.trim(),
            )
            if (d.ampere > 0) b = b.copy(ampere = d.ampere)
            if (d.poles in 1..4) b = b.copy(poles = d.poles)
            if (type == BlockType.DIFFERENTIEEL) {
                if (d.sensitivityMa > 0) b = b.copy(sensitivityMa = d.sensitivityMa)
                if (d.rcdType.isNotBlank()) b = b.copy(rcdType = d.rcdType.trim().uppercase())
            }
            if (type == BlockType.AUTOMAAT) {
                if (d.curve.isNotBlank()) b = b.copy(curve = d.curve.trim().uppercase().take(1))
                if (cable != null) b = b.copy(cableType = cable.type, cableSection = cable.section, cableCores = cable.cores)
            }
            if (type == BlockType.AANSLUITING && cable != null) {
                b = b.copy(cableType = cable.type, cableSection = cable.section, cableCores = cable.cores)
            }
            val kids = (children[d.ref] ?: emptyList()).mapNotNull { toBlock(it) }
            return b.copy(children = kids)
        }

        val tops = (children[""] ?: emptyList()).mapNotNull { toBlock(it) }
        val supply = tops.firstOrNull { it.type == BlockType.AANSLUITING }
        return if (supply != null && tops.size == 1) supply
        else {
            val root = Block.create(BlockType.AANSLUITING).copy(ampere = mainAmpere, poles = mainPoles)
            // anything at top level that is not a supply hangs below the (possibly recognised) supply
            val rest = tops.filter { it.type != BlockType.AANSLUITING } + tops.filter { it.type == BlockType.AANSLUITING }.flatMap { it.children }
            (supply ?: root).copy(children = rest)
        }
    }
}
