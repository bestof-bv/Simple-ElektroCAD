package com.simpleelektrocad.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Limits used by the check and the calculation. The default profile follows the simplified AREI values
 * of [Standards]; a stricter profile tightens them (it never relaxes what AREI requires).
 *
 * @param dropLimitLightPct voltage-drop limit for lighting circuits (%), cumulative from the origin.
 * @param dropLimitOtherPct voltage-drop limit for other circuits (%).
 * @param maxSocketsPerCircuit socket outlets allowed on one circuit.
 * @param maxSocketAmpere largest breaker for a circuit with only socket outlets (A).
 * @param minSocketSection smallest cross-section for a socket circuit (mm²).
 * @param loadReservePct reserve kept on the supply: the demand must stay below (100 − reserve) % of it.
 * @param spareModulesPct spare DIN modules kept free when the board size is proposed (%).
 */
@Serializable
data class CheckProfile(
    val name: String = "AREI",
    val dropLimitLightPct: Double = 3.0,
    val dropLimitOtherPct: Double = 5.0,
    val maxSocketsPerCircuit: Int = Standards.MAX_SOCKETS_PER_CIRCUIT,
    val maxSocketAmpere: Int = Standards.MAX_SOCKET_AMPERE,
    val minSocketSection: Double = Standards.MIN_SOCKET_SECTION,
    val loadReservePct: Int = 0,
    val spareModulesPct: Int = 20,
) {
    /** Values that a profile may not relax below AREI, clamped. */
    fun sanitized(): CheckProfile = copy(
        dropLimitLightPct = dropLimitLightPct.coerceIn(0.5, AREI.dropLimitLightPct),
        dropLimitOtherPct = dropLimitOtherPct.coerceIn(0.5, AREI.dropLimitOtherPct),
        maxSocketsPerCircuit = maxSocketsPerCircuit.coerceIn(1, AREI.maxSocketsPerCircuit),
        maxSocketAmpere = maxSocketAmpere.coerceIn(10, AREI.maxSocketAmpere),
        minSocketSection = minSocketSection.coerceAtLeast(AREI.minSocketSection),
        loadReservePct = loadReservePct.coerceIn(0, 50),
        spareModulesPct = spareModulesPct.coerceIn(0, 100),
    )

    companion object {
        val AREI = CheckProfile()

        /** Stricter practice: lower voltage drop, fewer sockets per circuit, a reserve on the supply. */
        val STRICT = CheckProfile(
            name = "Strikt",
            dropLimitLightPct = 2.0,
            dropLimitOtherPct = 4.0,
            maxSocketsPerCircuit = 6,
            maxSocketAmpere = 20,
            minSocketSection = 2.5,
            loadReservePct = 20,
            spareModulesPct = 30,
        )

        val presets: List<CheckProfile> = listOf(AREI, STRICT)

        private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

        fun toJson(p: CheckProfile): String = json.encodeToString(serializer(), p)

        /** Reads a profile exported earlier; values that would relax AREI are clamped. */
        fun fromJson(s: String): CheckProfile = json.decodeFromString(serializer(), s).sanitized()
    }
}
