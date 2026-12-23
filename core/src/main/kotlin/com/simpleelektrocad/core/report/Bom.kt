package com.simpleelektrocad.core.report

import com.simpleelektrocad.core.calc.BoardSize
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BoardViews
import com.simpleelektrocad.core.model.Boards
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.CableRoutes
import com.simpleelektrocad.core.model.Category
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.walk
import java.util.Locale

/**
 * Bill of materials (stuklijst) of a project: protective devices by rating, controls, outlets and
 * connection points, cable metres by type and section, and one enclosure per board with its size.
 * Descriptions are in Dutch, like the drawing.
 */
object Bom {
    enum class Group(val nl: String, val ru: String) {
        BEVEILIGING("Beveiliging", "Защита"),
        STURING("Bediening", "Управление"),
        PUNTEN("Contactdozen en lichtpunten", "Розетки и светильники"),
        TOESTELLEN("Aansluitpunten toestellen", "Подключение приборов"),
        KABEL("Kabels", "Кабели"),
        KASTEN("Verdeelkasten", "Щиты"),
    }

    data class Line(val group: Group, val description: String, val qty: Double, val unit: String = "st") {
        val qtyText: String get() = if (qty % 1.0 == 0.0) qty.toInt().toString() else String.format(Locale.ROOT, "%.1f", qty).replace('.', ',')
    }

    private fun num(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString().replace('.', ',')

    /** Key that groups identical devices. */
    private fun describe(b: Block): Pair<Group, String>? = when (b.type) {
        BlockType.AUTOMAAT -> Group.BEVEILIGING to buildString {
            append("Automaat ${b.polesText} ${b.effectiveCurve}${b.ampere ?: "?"} A")
            b.breakingCapacityKa?.let { append(" (${num(it)} kA)") }
        }
        BlockType.DIFFERENTIEEL -> Group.BEVEILIGING to
            "Differentieel ${b.polesText} ${b.ampere ?: "?"} A ${b.sensitivityMa ?: "?"} mA type ${b.rcdType ?: "A"}"
        BlockType.HOOFDSCHAKELAAR -> Group.BEVEILIGING to "Hoofdschakelaar ${b.polesText} ${b.ampere ?: "?"} A"
        BlockType.SCHAKELAAR -> Group.STURING to "Schakelaar enkelpolig"
        BlockType.WISSELSCHAKELAAR -> Group.STURING to "Wisselschakelaar"
        BlockType.KRUISSCHAKELAAR -> Group.STURING to "Kruisschakelaar"
        BlockType.OMVORMER -> Group.TOESTELLEN to (if (b.isBidirectional) "Omvormer AC/DC met batterijlader" else "Omvormer DC/AC") + b.sourceLines().joinToString("") { ", $it" }
        BlockType.ZONNEPANELEN -> Group.TOESTELLEN to ("Zonnepanelen, string " + b.sourceLines().joinToString(", ")).trim().removeSuffix(", string")
        BlockType.THUISBATTERIJ -> Group.TOESTELLEN to ("Thuisbatterij " + b.sourceLines().joinToString(", ")).trim()
        BlockType.DC_SCHEIDER, BlockType.DC_ZEKERING -> Group.BEVEILIGING to b.type.nl + (b.ampere?.let { " $it A" } ?: "")
        BlockType.DC_OVERSPANNING -> Group.BEVEILIGING to b.type.nl
        BlockType.TELERUPTOR -> Group.STURING to "Teleruptor"
        BlockType.DIMMER, BlockType.DRUKKNOP, BlockType.BEWEGINGSMELDER, BlockType.THERMOSTAAT,
        BlockType.TIJDSCHAKELAAR, BlockType.SCHAKELKLOK -> Group.STURING to b.type.nl
        BlockType.MODULAIR -> Group.STURING to "Modulair toestel ${b.label.ifBlank { "" }}".trim() + (b.modules?.let { " ($it mod.)" } ?: " (breedte onbekend)")
        BlockType.TRANSFORMATOR -> Group.STURING to "Beltransformator"
        BlockType.STOPCONTACT -> Group.PUNTEN to "Stopcontact met aarding en kinderbescherming" + when (b.outlets) { 1 -> ""; 2 -> ", dubbel"; 3 -> ", drievoudig"; else -> ", ${b.outlets}-voudig" } +
            if (b.splashProof) ", spatwaterdicht" else ""
        BlockType.LICHTPUNT, BlockType.WANDLICHTPUNT, BlockType.TL_ARMATUUR, BlockType.PROJECTOR, BlockType.NOODVERLICHTING -> Group.PUNTEN to b.type.nl
        else -> if (b.type.category == Category.CONSUMER) Group.TOESTELLEN to "Aansluitpunt ${b.type.nl.lowercase()}" else null
    }

    fun of(project: Project): List<Line> {
        val counts = LinkedHashMap<Pair<Group, String>, Int>()
        val cableM = LinkedHashMap<String, Double>()
        val cableUnknown = LinkedHashMap<String, Int>()
        for (r in project.roots) for (b in r.walk()) {
            describe(b)?.let { key ->
                val n = if (b.type.category == Category.CONSUMER || b.type.category == Category.CONTROL) b.count else 1
                counts.merge(key, n, Int::plus)
            }
            if (b.type == BlockType.AUTOMAAT) b.cableDescription()?.let { cable ->
                // the cable plan knows all branches (with the reserve), the length of the schema only the farthest point
                val l = CableRoutes.measure(project, b.id)?.orderM ?: b.cableLengthM
                if (l != null) cableM.merge(cable, l, Double::plus) else cableUnknown.merge(cable, 1, Int::plus)
            }
        }
        val out = mutableListOf<Line>()
        counts.entries.sortedWith(compareBy({ it.key.first.ordinal }, { it.key.second })).forEach { (k, n) ->
            out += Line(k.first, k.second, n.toDouble())
        }
        (cableM.keys + cableUnknown.keys).distinct().sorted().forEach { cable ->
            val m = cableM[cable] ?: 0.0
            val unknown = cableUnknown[cable] ?: 0
            val note = if (unknown > 0) " (+ $unknown kring${if (unknown > 1) "en" else ""} zonder lengte)" else ""
            out += Line(Group.KABEL, "Kabel $cable$note", m, "m")
        }
        // one enclosure per board as chosen (or suggested) on its front view, and its comb busbars
        for ((r, board) in Boards.all(project)) {
            if (BoardViews.devices(board).isEmpty()) continue
            val title = Boards.title(project, r, board)
            val a = BoardViews.arrangement(project, board)
            val size = BoardSize.of(board, title, project.checks.spareModulesPct)
            val kast = when {
                a.custom -> "vrije maat ${a.rows.size} × ${a.rowWidth} modules"
                a.enclosure != null -> a.enclosure.name + if (a.suggested) " (voorstel)" else ""
                else -> "${a.rows.size} rij${if (a.rows.size > 1) "en" else ""} × ${a.rowWidth} modules"
            }
            out += Line(Group.KASTEN, "Verdeelkast $title: $kast — ${size.text(project.checks.spareModulesPct)}", 1.0)
            if (a.busbar) BoardViews.busbars(a, r).groupBy { it.type }.toSortedMap().forEach { (type, list) ->
                out += Line(Group.KASTEN, "Kamrail $type ($title, ${list.sumOf { it.modules }} modules in totaal, op maat te knippen)", list.size.toDouble())
            }
        }
        return out
    }

    /** Semicolon separated, with a byte order mark so spreadsheets read "mm²" correctly. */
    fun toCsv(lines: List<Line>): String = buildString {
        append('\uFEFF')
        append("Groep;Omschrijving;Aantal;Eenheid\r\n")
        for (l in lines) {
            append(listOf(l.group.nl, l.description, l.qtyText, l.unit).joinToString(";") { cell ->
                if (cell.contains(';') || cell.contains('"')) "\"" + cell.replace("\"", "\"\"") + "\"" else cell
            })
            append("\r\n")
        }
    }
}
