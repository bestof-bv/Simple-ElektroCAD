package com.simpleelektrocad.core.model

/**
 * One choice in the device picker: a block type with the settings it starts with. A double, triple or
 * quadruple socket is one point with 2–4 outlets (AREI: "meervoudige contactdoos" = 1 punt).
 */
data class Variant(val type: BlockType, val outlets: Int = 1, val splashProof: Boolean = false, val kit: Macros.Kit? = null,
                   val smart: List<SmartControl> = emptyList(), val label: String = "", val modules: Int? = null) {
    /** The new block for this choice. */
    fun create(): Block = apply(Block.create(type))

    /** Gives [b] the settings of this choice. */
    fun apply(b: Block): Block = (if (type == BlockType.STOPCONTACT) b.copy(outlets = outlets, splashProof = splashProof) else b)
        .let { if (smart.isEmpty()) it else it.copy(smart = smart) }
        .let { if (label.isBlank()) it else it.copy(label = label, modules = modules) }

    companion object {
        /** The look of an existing block, for its icon. */
        fun of(b: Block) = Variant(b.type, b.outlets, b.splashProof, smart = b.smart)
    }
}

/** Groups of the picker, by kind or purpose, in the order they are shown. */
enum class PaletteGroup(val variants: List<Variant>) {
    SOCKETS(listOf(Variant(BlockType.STOPCONTACT), Variant(BlockType.STOPCONTACT, 2), Variant(BlockType.STOPCONTACT, 3),
        Variant(BlockType.STOPCONTACT, 4), Variant(BlockType.STOPCONTACT, splashProof = true))),
    LIGHTING(listOf(BlockType.LICHTPUNT, BlockType.WANDLICHTPUNT, BlockType.TL_ARMATUUR, BlockType.PROJECTOR, BlockType.NOODVERLICHTING).map(::Variant)),
    CONTROL(listOf(BlockType.SCHAKELAAR, BlockType.WISSELSCHAKELAAR, BlockType.KRUISSCHAKELAAR, BlockType.DIMMER, BlockType.DRUKKNOP,
        BlockType.BEWEGINGSMELDER, BlockType.THERMOSTAAT).map(::Variant)),
    /** Home automation (AREI tabel 2.23, J): smart switches and sockets, and the unit in the board. */
    DOMOTICS(listOf(
        Variant(BlockType.SCHAKELAAR, smart = listOf(SmartControl.LOCAL, SmartControl.WIRELESS)),
        Variant(BlockType.DIMMER, smart = listOf(SmartControl.LOCAL, SmartControl.WIRELESS)),
        Variant(BlockType.SCHAKELAAR, smart = listOf(SmartControl.PROGRAMMED, SmartControl.DETECTION)),
        Variant(BlockType.STOPCONTACT, smart = listOf(SmartControl.LOCAL, SmartControl.WIRELESS, SmartControl.PROGRAMMED)),
        Variant(BlockType.THERMOSTAAT, smart = listOf(SmartControl.WIRELESS, SmartControl.PROGRAMMED)),
        Variant(BlockType.MODULAIR, label = "Domotica-module", modules = 4),
    )),
    BOARD(listOf(BlockType.TELERUPTOR, BlockType.TIJDSCHAKELAAR, BlockType.SCHAKELKLOK, BlockType.MODULAIR, BlockType.TRANSFORMATOR,
        BlockType.VERDEELBORD).map(::Variant)),
    PROTECTION(listOf(BlockType.HOOFDSCHAKELAAR, BlockType.DIFFERENTIEEL, BlockType.AUTOMAAT).map(::Variant)),
    KITCHEN(listOf(BlockType.KOOKFORNUIS, BlockType.OVEN, BlockType.MICROGOLF, BlockType.VAATWASSER, BlockType.KOELKAST,
        BlockType.DIEPVRIES, BlockType.KOFFIEMACHINE).map(::Variant)),
    LAUNDRY(listOf(BlockType.WASMACHINE, BlockType.DROOGKAST, BlockType.BOILER, BlockType.POMP).map(::Variant)),
    CLIMATE(listOf(BlockType.VERWARMING, BlockType.ACCUVERWARMING, BlockType.WARMTEPOMP, BlockType.VENTILATIE, BlockType.SAUNA).map(::Variant)),
    ENERGY(listOf(BlockType.LAADPAAL, BlockType.OMVORMER, BlockType.ZONNEPANELEN, BlockType.THUISBATTERIJ, BlockType.DC_SCHEIDER,
        BlockType.DC_ZEKERING, BlockType.DC_OVERSPANNING).map(::Variant)),
    /** Ready-made groups with their own RCD, offered where an RCD can be added. */
    KITS(listOf(Variant(BlockType.LAADPAAL, kit = Macros.Kit.EV), Variant(BlockType.ZONNEPANELEN, kit = Macros.Kit.PV),
        Variant(BlockType.THUISBATTERIJ, kit = Macros.Kit.PV_BATTERY))),
    OTHER(listOf(BlockType.BEL, BlockType.DIVERS).map(::Variant)),
    ;

    companion object {
        /** The groups with the choices among [types], in picker order; empty groups are left out. */
        fun of(types: Collection<BlockType>): List<Pair<PaletteGroup, List<Variant>>> {
            val set = types.toSet()
            val grouped = entries.map { g ->
                g to if (g == KITS) (if (BlockType.DIFFERENTIEEL in set) g.variants else emptyList()) else g.variants.filter { it.type in set }
            }.filter { it.second.isNotEmpty() }
            // anything not in a group still shows up, at the end
            val rest = set.filter { t -> entries.none { g -> g != KITS && g.variants.any { it.type == t } } }.map(::Variant)
            if (rest.isEmpty()) return grouped
            return if (grouped.any { it.first == OTHER }) grouped.map { if (it.first == OTHER) it.first to it.second + rest else it }
            else grouped + (OTHER to rest)
        }
    }
}
