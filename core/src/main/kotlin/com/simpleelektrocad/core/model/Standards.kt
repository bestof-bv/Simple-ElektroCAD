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

    fun maxAmpere(section: Double): Int? = maxAmpereForSection[section]
        ?: maxAmpereForSection.entries.lastOrNull { it.key <= section }?.value

    fun minSectionFor(ampere: Int): Double =
        maxAmpereForSection.entries.firstOrNull { it.value >= ampere }?.key ?: 25.0

    /** Recommended (breaker A, section mm²) for a dedicated circuit of the given consumer. */
    fun recommendedCircuit(type: BlockType): Pair<Int, Double> = when (type) {
        BlockType.KOOKFORNUIS -> 32 to 6.0
        BlockType.LAADPAAL -> 32 to 6.0
        BlockType.WARMTEPOMP -> 25 to 4.0
        BlockType.OVEN, BlockType.WASMACHINE, BlockType.DROOGKAST, BlockType.VAATWASSER,
        BlockType.BOILER, BlockType.VERWARMING, BlockType.STOPCONTACT -> 20 to 2.5
        BlockType.LICHTPUNT, BlockType.SCHAKELAAR, BlockType.VENTILATIE -> 16 to 1.5
        else -> 16 to 2.5
    }

    private val wetRoomWords = listOf("badkamer", "bad", "douche", "bathroom", "shower", "ванн", "душ", "санузел")

    fun isWetRoom(room: String): Boolean {
        val r = room.lowercase()
        return r.isNotBlank() && wetRoomWords.any { r.contains(it) }
    }
}
