package com.simpleelektrocad.core.model

import kotlinx.serialization.Serializable
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString().substring(0, 8)

/**
 * One node of the eendraadschema tree. Immutable; edit with the helpers in TreeOps.kt.
 *
 * @param ampere rated current of the device (A) — breakers, RCDs, connection.
 * @param poles 1 = 1P (phase only), 2 = 2P (L+N), 3 = 3P (3×230 V), 4 = 4P (3N~400 V); for a breaker also its width in modules.
 * @param sensitivityMa RCD sensitivity (30, 100, 300 mA).
 * @param rcdType RCD type: "AC", "A", "B".
 * @param cableSection conductor cross-section in mm² (for circuits).
 * @param cableType e.g. "XVB", "VOB in buis", "EXVB".
 * @param count number of identical items (e.g. a double socket = 2).
 * @param room room / location the item is in.
 * @param curve breaker tripping curve "B", "C" or "D" (default C when null).
 * @param cableCores number of cores incl. PE; null = derived from poles.
 * @param cableLengthM cable length in metres (used for voltage drop and short-circuit calculation).
 * @param tag EPLAN-style device tag override ("-F3"); blank = automatic.
 * @param breakingCapacityKa rated short-circuit breaking capacity Icn of a breaker (kA); null = not specified.
 * @param installMethod how the circuit cable is laid: an [InstallMethod] name; null = not specified: drawn as [Standards.InstallMethod.DEFAULT], no derating.
 * @param bundled number of loaded circuits laid together with this one (grouping factor); null = 1.
 * @param ambientC ambient temperature around the cable (°C); null = 30 °C.
 * @param modules width on the DIN rail in modules when it differs from the standard one of the type
 *   (a compact 1P+N breaker = 1; a [BlockType.MODULAIR] device without it has no known size yet).
 * @param outlets sockets in each point of a [BlockType.STOPCONTACT] block: 2 or 3 = a double or triple socket,
 *   which is one point (AREI: "meervoudig = 1 punt").
 * @param cableClass fire class of the cable (CPR, AREI tabel 2.23 "XVB Cca"); null = "Cca", blank = not shown.
 * @param smart home automation (AREI tabel 2.23, J. Domotica): how the switch or socket is controlled; empty = ordinary.
 * @param panels number of PV modules of a [BlockType.ZONNEPANELEN] block (one string), each of [panelWp] watt-peak.
 * @param dcVolt highest DC voltage of an inverter, string or battery (V).
 * @param capacityKwh usable capacity of a [BlockType.THUISBATTERIJ] (kWh).
 * @param splashProof a socket of a [BlockType.STOPCONTACT] block that is splash-proof or waterproof ("h" in AREI tabel 2.23).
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
    val curve: String? = null,
    val cableCores: Int? = null,
    val cableLengthM: Double? = null,
    val tag: String = "",
    val breakingCapacityKa: Double? = null,
    val installMethod: String? = null,
    val bundled: Int? = null,
    val ambientC: Int? = null,
    val modules: Int? = null,
    val outlets: Int = 1,
    val cableClass: String? = null,
    val splashProof: Boolean = false,
    val smart: List<SmartControl> = emptyList(),
    val panels: Int? = null,
    val panelWp: Int? = null,
    val dcVolt: Int? = null,
    val capacityKwh: Double? = null,
    val children: List<Block> = emptyList(),
) {
    /** Compact 1P+N breaker: phase and neutral switched, one module wide. */
    val isCompact1PN: Boolean get() = type == BlockType.AUTOMAAT && poles == 2 && modules == 1

    /** "1P+N" for a compact breaker, otherwise "2P", "4P", … */
    val polesText: String get() = if (isCompact1PN) "1P+N" else "${poles}P"

    /** True when the user gave any of the conditions that reduce the current-carrying capacity of the cable. */
    val hasDerating: Boolean get() = installMethod != null || (bundled ?: 1) > 1 || (ambientC ?: 30) != 30

    val effectiveCurve: String get() = curve ?: "C"

    /** Cores including PE: 2P -> 3G, 3P/4P -> 5G, unless set explicitly. */
    /** Cores incl. PE: 2P -> 3G, 3P (3×230 V) -> 4G, 4P (3N~400 V) -> 5G. */
    val effectiveCores: Int get() = cableCores ?: (poles.coerceIn(2, 4) + 1)

    /** Power of the block; an inverter without a power of its own is sized for its panels ([Sources.inverterPowerW]). */
    val effectivePowerW: Int get() =
        if (type.isSource) powerW ?: Sources.inverterPowerW(this) ?: type.defaultPowerW else (powerW ?: type.defaultPowerW) * count

    /** Fire class shown with the cable type: the given one, "Cca" when none is given. */
    val effectiveCableClass: String get() = (cableClass ?: DEFAULT_CABLE_CLASS).trim()

    /** e.g. "XVB Cca 3G2,5", as in AREI tabel 2.23. */
    fun cableDescription(): String? {
        val s = cableSection ?: return null
        val cores = effectiveCores
        val sec = if (s % 1.0 == 0.0) s.toInt().toString() else s.toString().replace('.', ',')
        return listOf(cableType ?: "XVB", effectiveCableClass, "${cores}G$sec").filter { it.isNotBlank() }.joinToString(" ")
    }

    /** Peak power of a PV string in watt, when both the number and the power of the modules are known. */
    val peakPowerW: Int? get() = panels?.let { n -> panelWp?.let { n * it } }

    /** An inverter that also charges a battery: AC <-> DC. */
    val isBidirectional: Boolean get() = type == BlockType.OMVORMER && descendants().any { it.type == BlockType.THUISBATTERIJ }

    /** What must be written beside a source (AREI tabel 2.23, H. Bronnen): power, voltages, number of modules. */
    fun sourceLines(): List<String> {
        fun k(w: Int) = (w / 1000.0).let { v -> (if (v % 1.0 == 0.0) v.toInt().toString() else "%.2f".format(java.util.Locale.ROOT, v).trimEnd('0')).replace('.', ',') }
        return when (type) {
            BlockType.OMVORMER -> listOf("Pmax ${k(effectivePowerW)} kVA",
                listOfNotNull(if (poles >= 4) "3N~400V" else if (poles == 3) "3~230V" else "1N~230V", dcVolt?.let { "$it V=" }).joinToString(" / "))
            BlockType.ZONNEPANELEN -> listOfNotNull(
                if (panels != null) "$panels" + (panelWp?.let { " × $it Wp" } ?: " panelen") else null,
                listOfNotNull(peakPowerW?.let { "${k(it)} kWp" }, dcVolt?.let { "$it V=" }).joinToString(" · ").ifBlank { null })
            BlockType.THUISBATTERIJ -> listOfNotNull(capacityKwh?.let { "${k((it * 1000).toInt())} kWh" }, dcVolt?.let { "$it V=" })
            else -> emptyList()
        }
    }

    fun displayName(): String = label.ifBlank { type.nl }

    companion object {
        /** CPR fire class of the usual installation cables (XVB, EXVB): AREI writes "XVB Cca". */
        const val DEFAULT_CABLE_CLASS = "Cca"

        /** Fire classes to choose from (CPR, EN 50575). */
        val cableClasses = listOf("Cca", "B2ca", "Dca", "Eca", "")

        /** Creates a block with sensible Belgian defaults for its type. */
        fun create(type: BlockType): Block = when (type) {
            BlockType.AANSLUITING -> Block(type = type, label = "Netaansluiting", ampere = 40, poles = 2)
            BlockType.HOOFDSCHAKELAAR -> Block(type = type, ampere = 40, poles = 2)
            BlockType.DIFFERENTIEEL -> Block(type = type, ampere = 40, sensitivityMa = 300, rcdType = "A")
            BlockType.AUTOMAAT -> Block(type = type, ampere = 16, cableSection = 2.5, cableType = "XVB", curve = "C")
            BlockType.VERDEELBORD -> Block(type = type, label = "Onderverdeelbord")
            else -> Block(type = type)
        }

        /** A circuit breaker sized for a given dedicated appliance, containing it. */
        fun dedicatedCircuit(appliance0: Block): Block {
            // panels and a battery reach the AC side only through an inverter
            val appliance = if (appliance0.type.isDcSource) create(BlockType.OMVORMER).copy(room = appliance0.room, children = listOf(appliance0)) else appliance0
            val (a, s) = Standards.recommendedCircuit(appliance.type)
            val poles = if (appliance.poles >= 3) appliance.poles else 2
            return create(BlockType.AUTOMAAT).copy(ampere = a, cableSection = s, poles = poles, children = listOf(appliance))
        }
    }
}

/** Ways a control unit of a home automation system is operated (AREI tabel 2.23, J. Domotica), in drawing order. */
@Serializable
enum class SmartControl(val ru: String, val nl: String) {
    LOCAL("кнопкой на месте", "lokale sturing door drukknop"),
    WIRELESS("по радио / с телефона", "draadloze sturing"),
    PROGRAMMED("по расписанию", "geprogrammeerde sturing"),
    DETECTION("по датчику", "sturing door detectie"),
    EXTENSION("дополнительной кнопкой", "uitbreiding van de sturing door drukknop"),
}

/**
 * @param name board / drawing title ("ALGEMEEN BORD")
 * @param address installation address
 * @param installer company that draws / installs
 * @param installerAddress, installerVat, installerPhone, installerEmail the installer's address, BTW number and contact
 * @param networkImpedanceOhm assumed loop impedance of the grid at the connection point (Zs upstream)
 * @param version number of the version of the drawings (AREI 3.1.2: number, version and date of the version)
 * @param installerCapacity "hoedanigheid" of the one responsible for the work (AREI 3.1.2.1): installateur, eigenaar, …
 */
@Serializable
data class Project(
    val name: String = "Mijn woning",
    val address: String = "",
    val installer: String = "",
    val installerAddress: String = "",
    /** BTW / VAT number ("BE 0123.456.789"). */
    val installerVat: String = "",
    val installerPhone: String = "",
    val installerEmail: String = "",
    val client: String = "",
    val clientAddress: String = "",
    val boardNumber: String = "",
    val drawnBy: String = "",
    val version: String = "1",
    val installerCapacity: String = "",
    val createdOn: String = "",
    val networkImpedanceOhm: Double = 0.3,
    /** Earthing system: "TT" (usual in Belgium), "TN-S", "TN-C-S" or "IT". */
    val earthing: String = "TT",
    /** Measured or expected resistance of the earth electrode Ra (Ω); null = not specified. */
    val earthResistanceOhm: Double? = null,
    /** Highest prospective short-circuit current at the connection point (kA); null = not specified. */
    val ikMaxKa: Double? = null,
    /** Limits of the check (profile). */
    val checks: CheckProfile = CheckProfile(),
    /** Floor plans (situatieschema) with the placed devices. */
    val plan: FloorPlan = FloorPlan(),
    val root: Block = defaultRoot(),
    /** Manual arrangements of the DIN rails (bordaanzicht); boards without one are arranged automatically. */
    val boardViews: List<BoardView> = emptyList(),
    /** Further boards of the same project that have their own supply (own meter / netaansluiting). */
    val extraBoards: List<NamedBoard> = emptyList(),
    /** History of the textual description: what was written, what was recognised, and changes made on the schema. */
    val descriptionLog: List<com.simpleelektrocad.core.ai.DescriptionEntry> = emptyList(),
) {
    /** Every supply tree of the project: the main one first. */
    val roots: List<Block> get() = listOf(root) + extraBoards.map { it.root }

    val hasSeveralSupplies: Boolean get() = extraBoards.isNotEmpty()

    /** Hoedanigheid shown on the sheets: the given one, "Installateur" when none is given. */
    val capacityText: String get() = installerCapacity.ifBlank { "Installateur" }

    /** Contact line of the installer for the title block: "tel · e-mail". */
    val installerContact: String get() = listOf(installerPhone, installerEmail).filter { it.isNotBlank() }.joinToString(" · ")

    /** Ik max at the connection point used by the calculation: the given value, else the assumed default. */
    val effectiveIkMaxKa: Double get() = ikMaxKa ?: Standards.ASSUMED_IK_MAX_KA

    fun mapRoots(f: (Block) -> Block): Project = copy(root = f(root), extraBoards = extraBoards.map { it.copy(root = f(it.root)) })

    fun mapRoot(rootId: String, f: (Block) -> Block): Project =
        if (rootId == root.id) copy(root = f(root))
        else copy(extraBoards = extraBoards.map { if (it.root.id == rootId) it.copy(root = f(it.root)) else it })

    /** The supply tree that contains [id]. */
    fun rootOf(id: String): Block? = roots.firstOrNull { it.find(id) != null }

    fun findBlock(id: String): Block? = roots.firstNotNullOfOrNull { it.find(id) }

    /** Display name of a supply tree. */
    fun titleOf(r: Block): String =
        if (r.id == root.id) name.ifBlank { "ALGEMEEN BORD" } else extraBoards.firstOrNull { it.root.id == r.id }?.name?.ifBlank { null } ?: "BORD"

    companion object {
        fun defaultRoot(): Block {
            val main = Block.create(BlockType.DIFFERENTIEEL).copy(label = "Hoofddifferentieel")
            return Block.create(BlockType.AANSLUITING).copy(children = listOf(main))
        }
    }
}

/** A board with its own supply inside a project. */
@Serializable
data class NamedBoard(val name: String, val root: Block = Project.defaultRoot())
