package com.simpleelektrocad.core.model

/**
 * Enclosures (verdeelkasten) of the Hager ranges common in Belgium, by modules per DIN rail and number of rails:
 * Volta 12, Gamma 13, Vega 18, Vega D 24 modules per rail. Article numbers only where they were checked in the
 * Hager catalogue; sizes are a planning aid — check the chosen enclosure.
 */
object Enclosures {
    data class Enclosure(val id: String, val series: String, val rows: Int, val modules: Int, val code: String = "") {
        val capacity: Int get() = rows * modules
        /** "Hager Volta 3×12 (VA36CN)" */
        val name: String get() = "Hager $series $rows×$modules" + if (code.isNotBlank()) " ($code)" else ""
    }

    /** Free size chosen by the user. */
    const val CUSTOM = "custom"

    val all: List<Enclosure> = buildList {
        val volta = mapOf(1 to "VA12CN", 2 to "VA24CN", 3 to "VA36CN", 4 to "VA48CN")
        for (r in 1..4) add(Enclosure("volta-$r", "Volta", r, 12, volta[r] ?: ""))
        val gamma = mapOf(1 to "GD113U", 3 to "GD313U", 4 to "GD413U")
        for (r in 1..4) add(Enclosure("gamma-$r", "Gamma", r, 13, gamma[r] ?: ""))
        val vega = mapOf(1 to "VB118R", 2 to "VB218R")
        for (r in 1..4) add(Enclosure("vega-$r", "Vega", r, 18, vega[r] ?: ""))
        val vegaD = mapOf(2 to "FD22BN", 5 to "FD52BN", 6 to "FD62BN", 7 to "FD72CN")
        for (r in 2..7) add(Enclosure("vegad-$r", "Vega D", r, 24, vegaD[r] ?: ""))
    }

    fun byId(id: String?): Enclosure? = all.firstOrNull { it.id == id }

    /**
     * The smallest enclosure in which [rows] rails of [width] modules fit; among those with the same rail width first,
     * otherwise the smallest one with enough room for [modules] modules.
     */
    fun suggest(width: Int, rows: Int, modules: Int): Enclosure? =
        all.filter { it.modules == width && it.rows >= rows }.minByOrNull { it.rows }
            ?: all.filter { it.capacity >= modules }.minByOrNull { it.capacity }
}
