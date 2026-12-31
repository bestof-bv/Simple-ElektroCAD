package com.simpleelektrocad.core.model

/**
 * Simplified values from the Belgian AREI/RGIE for residential installations.
 * They are design aids, not a replacement for the official regulation or a keuring.
 */
object Standards {
    /** Maximum breaker rating per copper cross-section (mm² -> A), residential, in conduit. */
    val maxAmpereForSection: Map<Double, Int> = linkedMapOf(
        1.5 to 16,
        2.5 to 20,
        4.0 to 25,
        6.0 to 32,
        10.0 to 40,
        16.0 to 63,
        25.0 to 80,
    )

    val standardBreakers = listOf(6, 10, 16, 20, 25, 32, 40, 50, 63)
    val standardRcdAmpere = listOf(25, 40, 63, 80, 100)

    const val MAX_SOCKETS_PER_CIRCUIT = 8
    const val MIN_SOCKET_SECTION = 2.5
    const val MAX_SOCKET_AMPERE = 20
    const val MAIN_RCD_MAX_MA = 300
    const val WET_RCD_MA = 30
    /** Practical limit (not AREI) for keeping lighting circuits manageable. */
    const val PRACTICAL_LIGHTS_PER_CIRCUIT = 12

    // ------------------------------------------------------------------ short circuit

    /**
     * Assumed highest short-circuit current at a residential connection point when the project gives none (kA).
     * An assumption to be confirmed with the grid operator (Fluvius, Sibelga, ORES, RESA).
     */
    const val ASSUMED_IK_MAX_KA = 3.0

    /** Standard rated breaking capacities Icn of modular breakers (kA). */
    val standardBreakingCapacities = listOf(3.0, 4.5, 6.0, 10.0, 15.0, 25.0)

    /** Smallest standard breaking capacity that covers [ikKa], or null above the largest. */
    fun breakingCapacityFor(ikKa: Double): Double? = standardBreakingCapacities.firstOrNull { it >= ikKa - 1e-9 }

    // ------------------------------------------------------------------ earthing (TT)

    /** Earth electrode resistance that needs no further measures (Ω). */
    const val EARTH_OK_OHM = 30.0
    /** Highest earth electrode resistance allowed, with 30 mA RCDs on all circuits above [EARTH_OK_OHM] (Ω). */
    const val EARTH_MAX_OHM = 100.0
    /** Conventional touch-voltage limit UL for dry conditions (V): Ra · IΔn ≤ UL. */
    const val TOUCH_VOLTAGE_V = 50.0

    // ------------------------------------------------------------------ current-carrying capacity (derating)

    /**
     * Installation methods of IEC 60364-5-52 used for the capacity of the cable, copper, PVC insulation
     * (conservative also for XLPE-insulated XVB).
     */
    enum class InstallMethod(val ru: String, val nl: String, val iec: String) {
        BUIS("в трубе в стене", "in buis in wand", "B1"),
        WAND("в стене без трубы", "in wand", "C"),
        BUIS_OPBOUW("в трубе на стене", "in buis op wand", "B1"),
        OPBOUW("открыто на стене", "op wand", "C"),
        GROND("в земле", "in de grond", "D1"),
        ;

        companion object {
            fun of(name: String?): InstallMethod? = entries.firstOrNull { it.name == name }

            /** How a cable counts (in the calculation and on the drawing) when nothing is chosen. */
            val DEFAULT = BUIS
        }
    }

    private val sections = listOf(1.5, 2.5, 4.0, 6.0, 10.0, 16.0, 25.0)

    /** Capacity (A) for two loaded conductors (single phase), by method. */
    private val iz2: Map<InstallMethod, List<Double>> = mapOf(
        InstallMethod.BUIS to listOf(17.5, 24.0, 32.0, 41.0, 57.0, 76.0, 101.0),
        InstallMethod.BUIS_OPBOUW to listOf(17.5, 24.0, 32.0, 41.0, 57.0, 76.0, 101.0),
        InstallMethod.WAND to listOf(19.5, 27.0, 36.0, 46.0, 63.0, 85.0, 112.0),
        InstallMethod.OPBOUW to listOf(19.5, 27.0, 36.0, 46.0, 63.0, 85.0, 112.0),
        InstallMethod.GROND to listOf(22.0, 29.0, 38.0, 47.0, 63.0, 81.0, 104.0),
    )

    /** Capacity (A) for three loaded conductors (three phase), by method. */
    private val iz3: Map<InstallMethod, List<Double>> = mapOf(
        InstallMethod.BUIS to listOf(15.5, 21.0, 28.0, 36.0, 50.0, 68.0, 89.0),
        InstallMethod.BUIS_OPBOUW to listOf(15.5, 21.0, 28.0, 36.0, 50.0, 68.0, 89.0),
        InstallMethod.WAND to listOf(17.5, 24.0, 32.0, 41.0, 57.0, 76.0, 96.0),
        InstallMethod.OPBOUW to listOf(17.5, 24.0, 32.0, 41.0, 57.0, 76.0, 96.0),
        InstallMethod.GROND to listOf(18.0, 24.0, 31.0, 39.0, 52.0, 67.0, 86.0),
    )

    /** Base capacity of a copper cable before correction, or null for an unknown section. */
    fun izBase(method: InstallMethod, section: Double, threePhase: Boolean): Double? {
        val i = sections.indexOfFirst { kotlin.math.abs(it - section) < 1e-6 }.takeIf { it >= 0 } ?: return null
        return (if (threePhase) iz3 else iz2).getValue(method)[i]
    }

    /** Ambient temperature factor for PVC insulation (IEC 60364-5-52, table B.52.14). */
    fun temperatureFactor(ambientC: Int): Double = when {
        ambientC <= 10 -> 1.22
        ambientC <= 15 -> 1.17
        ambientC <= 20 -> 1.12
        ambientC <= 25 -> 1.06
        ambientC <= 30 -> 1.0
        ambientC <= 35 -> 0.94
        ambientC <= 40 -> 0.87
        ambientC <= 45 -> 0.79
        ambientC <= 50 -> 0.71
        ambientC <= 55 -> 0.61
        else -> 0.5
    }

    /** Grouping factor for circuits bunched together (IEC 60364-5-52, table B.52.17, item 1). */
    fun groupingFactor(circuits: Int): Double = when {
        circuits <= 1 -> 1.0
        circuits == 2 -> 0.8
        circuits == 3 -> 0.7
        circuits == 4 -> 0.65
        circuits == 5 -> 0.6
        circuits == 6 -> 0.57
        circuits == 7 -> 0.54
        circuits == 8 -> 0.52
        circuits <= 12 -> 0.45
        circuits <= 16 -> 0.41
        else -> 0.38
    }

    /** Corrected capacity Iz of a circuit cable, or null when no derating condition is given or the section is unknown. */
    fun izCorrected(b: Block): Double? {
        if (!b.hasDerating) return null
        val s = b.cableSection ?: return null
        val method = InstallMethod.of(b.installMethod) ?: InstallMethod.DEFAULT
        val base = izBase(method, s, b.poles >= 3) ?: return null
        return base * temperatureFactor(b.ambientC ?: 30) * groupingFactor(b.bundled ?: 1)
    }

    /** Smallest standard section whose corrected capacity carries [ampere] under the conditions of [b], or null. */
    fun sectionForDerated(b: Block, ampere: Int): Double? =
        maxAmpereForSection.keys.firstOrNull { s -> (izCorrected(b.copy(cableSection = s)) ?: 0.0) >= ampere }

    fun maxAmpere(section: Double): Int? = maxAmpereForSection[section]
        ?: maxAmpereForSection.entries.lastOrNull { it.key <= section }?.value

    fun minSectionFor(ampere: Int): Double =
        maxAmpereForSection.entries.firstOrNull { it.value >= ampere }?.key ?: 25.0

    /** Recommended (breaker A, section mm²) for a dedicated circuit of the given consumer. */
    fun recommendedCircuit(type: BlockType): Pair<Int, Double> = when (type) {
        BlockType.KOOKFORNUIS -> 32 to 6.0
        BlockType.LAADPAAL -> 32 to 6.0
        BlockType.WARMTEPOMP -> 25 to 4.0
        BlockType.SAUNA -> 32 to 6.0
        BlockType.OMVORMER, BlockType.ZONNEPANELEN, BlockType.THUISBATTERIJ -> 25 to 4.0
        BlockType.OVEN, BlockType.WASMACHINE, BlockType.DROOGKAST, BlockType.VAATWASSER,
        BlockType.BOILER, BlockType.VERWARMING, BlockType.ACCUVERWARMING, BlockType.STOPCONTACT -> 20 to 2.5
        BlockType.LICHTPUNT, BlockType.WANDLICHTPUNT, BlockType.TL_ARMATUUR, BlockType.PROJECTOR, BlockType.NOODVERLICHTING,
        BlockType.SCHAKELAAR, BlockType.WISSELSCHAKELAAR, BlockType.KRUISSCHAKELAAR, BlockType.DIMMER, BlockType.DRUKKNOP,
        BlockType.BEWEGINGSMELDER, BlockType.TELERUPTOR, BlockType.TIJDSCHAKELAAR, BlockType.BEL,
        BlockType.VENTILATIE -> 16 to 1.5
        else -> 16 to 2.5
    }

    private val wetRoomWords = listOf("badkamer", "bad", "douche", "bathroom", "shower", "ванн", "душ", "санузел", "salle de bain", "salle d'eau", "sdb")

    private val outdoorWords = listOf("buiten", "tuin", "terras", "oprit", "gevel", "carport", "zwembad", "outdoor", "garden",
        "terrace", "outside", "улиц", "сад", "двор", "террас", "фасад", "наруж", "extérieur", "exterieur", "jardin", "façade", "piscine", "allée")

    /** Outdoors: always behind a 30 mA RCD (AREI). */
    fun isOutdoor(room: String): Boolean {
        val r = room.lowercase()
        return r.isNotBlank() && outdoorWords.any { r.contains(it) }
    }

    fun isWetRoom(room: String): Boolean {
        val r = room.lowercase()
        return r.isNotBlank() && wetRoomWords.any { r.contains(it) }
    }
}
