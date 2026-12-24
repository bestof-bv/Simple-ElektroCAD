package com.simpleelektrocad.core.calc

import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.CableRoutes
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.Standards
import com.simpleelektrocad.core.model.ancestorsOf
import com.simpleelektrocad.core.model.circuits
import com.simpleelektrocad.core.model.consumers
import com.simpleelektrocad.core.model.find
import com.simpleelektrocad.core.model.localDescendants
import kotlin.math.sqrt

/**
 * Engineering calculations per circuit:
 *  - design current Ib from the connected load,
 *  - Ib ≤ In ≤ Iz check,
 *  - voltage drop ΔU (cumulative from the origin, through sub-board feeders),
 *  - minimum fault current at the end of the cable and magnetic tripping of the breaker (curve B/C/D),
 *  - maximum fault current where the breaker is installed against its breaking capacity Icn,
 *  - corrected current-carrying capacity Iz' when the laying conditions are given (method, grouping, ambient).
 *
 * Simplified textbook formulas (copper, ρ = 0.0225 Ω·mm²/m, cos φ = 1, U0 = 230 V).
 */
object Calculations {
    const val RHO = 0.0225
    const val U0 = 230.0
    const val UL = 400.0
    const val C_MIN = 0.95

    /** Voltage-drop limits (%), common Belgian practice: lighting 3 %, other uses 5 %. */
    const val DROP_LIMIT_LIGHT = 3.0
    const val DROP_LIMIT_OTHER = 5.0

    data class CircuitCalc(
        val circuitId: String,
        val name: String,
        val ib: Double,
        val inA: Int?,
        val iz: Int?,
        val lengthM: Double?,
        val dropPct: Double?,
        val cumulativeDropPct: Double?,
        val dropLimitPct: Double,
        val zsOhm: Double?,
        val ikMinA: Double?,
        val ikRequiredA: Double?,
        val curve: String,
        val threePhase: Boolean,
        val ul: Double = UL,
        /** Highest prospective fault current at the breaker (A), from Ik max of the supply through the feeders. */
        val ikMaxA: Double? = null,
        /** Breaking capacity of the breaker (kA), null = not specified. */
        val icnKa: Double? = null,
        /** Capacity corrected for the laying conditions (A), null when none are given. */
        val izCorrected: Double? = null,
        /** Longest cable (m) with which the voltage drop and the magnetic tripping are still right; null when nothing limits it. */
        val maxLengthM: Double? = null,
    ) {
        val dropOk: Boolean get() = cumulativeDropPct == null || cumulativeDropPct <= dropLimitPct
        val tripOk: Boolean get() = ikMinA == null || ikRequiredA == null || ikMinA >= ikRequiredA
        val loadOk: Boolean get() = inA == null || ib <= inA + 0.01
        val breakingOk: Boolean get() = ikMaxA == null || icnKa == null || icnKa * 1000 >= ikMaxA - 0.5
        val deratedOk: Boolean get() = izCorrected == null || inA == null || inA <= izCorrected + 0.01
    }

    /**
     * Highest fault current (A) after the given upstream feeder cables: the source impedance follows from
     * Ik max at the connection point, the loops of the feeders are added.
     */
    fun ikMaxAfter(project: Project, feeders: List<Block>): Double {
        val ik0 = project.effectiveIkMaxKa * 1000
        val zq = U0 / ik0
        val feederR = feeders.sumOf { f -> val l = f.cableLengthM; val s = f.cableSection; if (l != null && s != null) loopResistance(l, s) else 0.0 }
        return U0 / (zq + feederR)
    }

    fun magneticFactor(curve: String): Double = when (curve.uppercase()) {
        "B" -> 5.0
        "D" -> 20.0
        else -> 10.0
    }

    private fun isThreePhase(b: Block) = b.poles >= 3

    /** Line-to-line voltage: 3P = 3×230 V network (no neutral), 4P = 3N~400 V. */
    fun lineVoltage(b: Block) = if (b.poles == 3) U0 else UL

    /** Design current of a circuit, including (with diversity 0.6) everything behind a sub-board it feeds. */
    fun designCurrent(k: Block): Double {
        val localW = k.consumers().sumOf { it.effectivePowerW }.toDouble()
        val local = if (isThreePhase(k)) localW / (sqrt(3.0) * lineVoltage(k)) else localW / U0
        val boards = k.localDescendants().filter { it.type == BlockType.VERDEELBORD }.toList()
        val sub = boards.sumOf { board -> Numbering.circuitsOf(board).sumOf { designCurrent(it) } }
        // a single-phase load on a three-phase feeder is spread over the phases
        val subOnFeeder = if (isThreePhase(k)) sub / 3.0 else sub
        return local + 0.6 * subOnFeeder
    }

    /** Resistance of the phase-neutral loop of one cable (Ω). */
    fun loopResistance(lengthM: Double, section: Double): Double = 2 * RHO * lengthM / section

    fun dropPercent(k: Block, ib: Double): Double? {
        val l = k.cableLengthM ?: return null
        val s = k.cableSection ?: return null
        return if (isThreePhase(k)) sqrt(3.0) * RHO * l * ib / s / lineVoltage(k) * 100
        else 2 * RHO * l * ib / s / U0 * 100
    }

    /** All circuits of all supply trees of the project. */
    fun analyze(project: Project): List<CircuitCalc> = project.roots.flatMap { r ->
        analyze(project, r).map { c -> if (project.hasSeveralSupplies) c.copy(name = "${project.titleOf(r)} · ${c.name}") else c }
    }

    fun analyze(project: Project, given: Block): List<CircuitCalc> {
        // a circuit without a length of its own takes the one of its cable on the floor plan
        val root = CableRoutes.withLengths(project, given)
        val names = Numbering.compute(root)
        val tags = Numbering.tags(root)
        val ibCache = HashMap<String, Double>()
        fun ib(k: Block) = ibCache.getOrPut(k.id) { designCurrent(k) }

        return root.circuits().map { k ->
            val feeders = root.ancestorsOf(k.id).filter { it.type == BlockType.AUTOMAAT }
            val ibK = ib(k)
            val own = dropPercent(k, ibK)
            val upstream = feeders.sumOf { dropPercent(it, ib(it)) ?: 0.0 }
            val cumulative = own?.let { it + upstream }
            val onlyLights = k.consumers().isNotEmpty() && k.consumers().all { it.type.isLight || it.type == BlockType.VENTILATIE }
            val zs = k.cableLengthM?.let { l ->
                val s = k.cableSection ?: return@let null
                project.networkImpedanceOhm +
                    feeders.sumOf { f -> val fl = f.cableLengthM; val fs = f.cableSection; if (fl != null && fs != null) loopResistance(fl, fs) else 0.0 } +
                    loopResistance(l, s)
            }
            val ikMin = zs?.let { C_MIN * U0 / it }
            val required = k.ampere?.let { it * magneticFactor(k.effectiveCurve) }
            val dropLimit = if (onlyLights) project.checks.dropLimitLightPct else project.checks.dropLimitOtherPct
            val byDrop = dropPercent(k.copy(cableLengthM = 1.0), ibK)?.takeIf { it > 0 }?.let { (dropLimit - upstream) / it }
            val byTrip = required?.let { req -> k.cableSection?.let { s ->
                val before = project.networkImpedanceOhm + feeders.sumOf { f -> val fl = f.cableLengthM; val fs = f.cableSection; if (fl != null && fs != null) loopResistance(fl, fs) else 0.0 }
                (C_MIN * U0 / req - before) / loopResistance(1.0, s)
            } }
            CircuitCalc(
                circuitId = k.id,
                name = listOfNotNull(names[k.id], tags[k.id]).joinToString(" "),
                ib = ibK,
                inA = k.ampere,
                iz = k.cableSection?.let { Standards.maxAmpere(it) },
                lengthM = k.cableLengthM,
                dropPct = own,
                cumulativeDropPct = cumulative,
                dropLimitPct = dropLimit,
                zsOhm = zs,
                ikMinA = ikMin,
                ikRequiredA = required,
                curve = k.effectiveCurve,
                threePhase = isThreePhase(k),
                ul = lineVoltage(k),
                ikMaxA = ikMaxAfter(project, feeders),
                icnKa = k.breakingCapacityKa,
                izCorrected = Standards.izCorrected(k),
                maxLengthM = listOfNotNull(byDrop, byTrip).minOrNull()?.coerceAtLeast(0.0),
            )
        }
    }

    /** Smallest standard section for which the circuit meets its voltage-drop limit (or null). */
    fun sectionForDrop(project: Project, c: CircuitCalc): Double? {
        val l = c.lengthM ?: return null
        val budget = c.dropLimitPct - ((c.cumulativeDropPct ?: 0.0) - (c.dropPct ?: 0.0))
        if (budget <= 0) return null
        return Standards.maxAmpereForSection.keys.firstOrNull { s ->
            val d = if (c.threePhase) sqrt(3.0) * RHO * l * c.ib / s / c.ul * 100 else 2 * RHO * l * c.ib / s / U0 * 100
            d <= budget
        }
    }

    /** Smallest standard section for which the breaker trips magnetically at the end of the cable (or null). */
    fun sectionForTrip(project: Project, c: CircuitCalc): Double? {
        val l = c.lengthM ?: return null
        val req = c.ikRequiredA ?: return null
        val zsOwn = c.zsOhm ?: return null
        val upstream = zsOwn - loopResistance(l, sectionOf(project, c) ?: return null)
        return Standards.maxAmpereForSection.keys.firstOrNull { s -> C_MIN * U0 / (upstream + loopResistance(l, s)) >= req }
    }

    private fun sectionOf(project: Project, c: CircuitCalc): Double? =
        project.roots.firstNotNullOfOrNull { r -> r.circuits().firstOrNull { it.id == c.circuitId } }?.cableSection

    /**
     * Phase balancing proposal for a three-phase connection: single-phase circuits are assigned
     * greedily (largest first) to the least loaded phase. Returns phase -> (current, circuit names).
     */
    fun phaseBalance(project: Project, root: Block = project.root): Map<String, Pair<Double, List<String>>>? {
        if (root.poles < 3) return null
        // only circuits of the board itself: sub-board circuits are already inside their feeder's Ib
        val own = analyze(project, root).filter { c -> root.ancestorsOf(c.circuitId).none { it.type == BlockType.VERDEELBORD } }
            // an inverter feeds the board: it is no load on the phases
            .filter { c -> root.find(c.circuitId)?.consumers()?.any { it.type == BlockType.OMVORMER } != true }
        val calcs = own.filter { !it.threePhase }.sortedByDescending { it.ib }
        val load = linkedMapOf("L1" to 0.0, "L2" to 0.0, "L3" to 0.0)
        val names = linkedMapOf<String, MutableList<String>>("L1" to mutableListOf(), "L2" to mutableListOf(), "L3" to mutableListOf())
        val threePhaseShare = own.filter { it.threePhase }.sumOf { it.ib }
        for (c in calcs) {
            val ph = load.minByOrNull { it.value }!!.key
            load[ph] = load[ph]!! + c.ib
            names[ph]!!.add(c.name)
        }
        return load.mapValues { (ph, i) -> (i + threePhaseShare) to names[ph]!!.toList() }
    }
}
