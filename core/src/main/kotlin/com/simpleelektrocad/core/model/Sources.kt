package com.simpleelektrocad.core.model

import kotlin.math.ceil
import kotlin.math.roundToInt

/** Sizing of a solar installation: what follows from the number of panels. */
object Sources {
    /** Usual powers of inverters (VA). */
    private val sizes = listOf(1500, 2000, 2500, 3000, 4000, 5000, 6000, 8000, 10000, 12000, 15000, 17000, 20000, 25000, 30000)

    /** Panels may be a little stronger than their inverter: they seldom give their peak power. */
    private const val CHOSEN = 1.1
    /** From here on the inverter cuts off a good part of what the panels give. */
    const val TOO_STRONG = 1.3

    /** Peak power (W) of all the panels behind [b]; 0 when none is known. */
    fun peakW(b: Block): Int = (sequenceOf(b) + b.descendants()).sumOf { if (it.type == BlockType.ZONNEPANELEN) it.peakPowerW ?: 0 else 0 }

    /** The usual inverter for the panels of [inverter]; null when it has none or their power is not given. */
    fun inverterPowerW(inverter: Block): Int? {
        if (inverter.type != BlockType.OMVORMER) return null
        val need = peakW(inverter).takeIf { it > 0 }?.let { it / CHOSEN } ?: return null
        return sizes.firstOrNull { it >= need } ?: (ceil(need / 5000) * 5000).toInt()
    }

    /** [b] with [n] panels in its string: the voltage of the string goes along with their number. */
    fun withPanels(b: Block, n: Int): Block =
        b.copy(panels = n, dcVolt = b.dcVolt?.let { v -> b.panels?.takeIf { it > 0 }?.let { old -> (v.toDouble() * n / old).roundToInt() } ?: v })

    /** What was edited in the properties of a string: a new number of panels moves a voltage that was left as it was. */
    fun edited(old: Block, new: Block): Block {
        val n = new.panels
        return if (new.type != BlockType.ZONNEPANELEN || n == null || n == old.panels || new.dcVolt != old.dcVolt) new else new.copy(dcVolt = withPanels(old, n).dcVolt)
    }
}
