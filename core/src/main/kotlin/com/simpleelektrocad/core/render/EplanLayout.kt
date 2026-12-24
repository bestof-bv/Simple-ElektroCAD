package com.simpleelektrocad.core.render

import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.CableRoutes
import com.simpleelektrocad.core.model.circuitName
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.model.ObjectKind
import com.simpleelektrocad.core.model.PlanLayer
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.SmartControl
import com.simpleelektrocad.core.model.ancestorsOf
import com.simpleelektrocad.core.model.parentOf
import com.simpleelektrocad.core.model.descendants
import com.simpleelektrocad.core.render.Shape.Anchor
import com.simpleelektrocad.core.render.Shape.Circle
import com.simpleelektrocad.core.render.Shape.Color
import com.simpleelektrocad.core.render.Shape.Line
import com.simpleelektrocad.core.render.Shape.Polyline
import com.simpleelektrocad.core.render.Shape.Rect
import com.simpleelektrocad.core.render.Shape.Text
import com.simpleelektrocad.core.calc.BoardSize
import com.simpleelektrocad.core.calc.Calculations
import com.simpleelektrocad.core.model.Standards
import com.simpleelektrocad.core.report.Bom
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * EPLAN-like sheet layout (A3 landscape, 1 unit = 1 pt):
 *  - sheet frame with column (1…10) and row (A…F) references and a title block,
 *  - each board on its own sheet(s), main board first, sub-boards after it,
 *  - incoming supply (netaansluiting) enters from below, main switch and RCDs rise vertically to the bus,
 *  - circuits rise vertically from the bus: letter, breaker with tag (-F1, 2P, In = 16A),
 *    cable with hatch marks (one per core) and type written along the line,
 *  - loads branch off to the right, numbered 1, 2, 3 … from the bottom,
 *  - an RCD below another RCD gets its own bus row above, fed from the parent bus,
 *  - feeders to sub-boards end in an arrow with the sub-board name and its sheet number,
 *  - the name of every circuit stands under its breaker, below the bus,
 *  - after the boards (with [layout]'s `extras`): one situatieschema per level of the floor plan, with its cable plan,
 *    the bill of materials (stuklijst) and the calculation report (berekeningen).
 */
class EplanLayout {
    companion object {
        const val PAGE_W = SheetFrame.PAGE_W
        const val PAGE_H = SheetFrame.PAGE_H
    }

    // drawing area inside the frame strips and above the title block
    private val areaL = SheetFrame.AREA_L
    private val areaR = SheetFrame.AREA_R
    private val areaT = SheetFrame.AREA_T
    private val areaB = SheetFrame.AREA_B

    private var inLegend = false
    private val tapGap = 30f
    private val DC_ROW = 1.3f       // the strings and the battery of an inverter stand further apart
    private val FEED_ARROW = 58f    // arrow to or from another sheet, long enough for its reference
    private val SOCKET_STEP = 10f   // distance between the sockets of one multiple socket
    private val NAME_SIZE = 8f      // name of the circuit under its breaker
    private val NAME_STEP = 9.5f
    private val breakerTop = 78f    // breaker occupies busY-18 … busY-74
    private val firstTapAbove = 168f

    private lateinit var project: Project
    /** Supply tree being drawn. */
    private lateinit var tree: Block
    private var names: Map<String, String> = emptyMap()
    private var tags: Map<String, String> = emptyMap()
    /** Point numbers per block (each socket, light, appliance has its own; a switch spans what it switches). */
    private var points: Map<String, Pair<String, IntRange?>> = emptyMap()
    private var highlight: Set<String> = emptySet()
    private var selected: String? = null
    private var boardPage: Map<String, Int> = emptyMap()

    private class Page(
        val board: Block, val title: String, val kind: String = "Eendraadschema", val info: String = "",
        /** Board (main board or sub-board) whose title sheet this is (filled in once every sheet is known); null: not a title sheet. */
        val coverOf: Block? = null,
    ) {
        val shapes = mutableListOf<Shape>()
        val hits = mutableListOf<HitBox>()
        /** Shapes before this index (sheet title) stay where they are when the content is centred. */
        var fixed = 0
    }

    private val pages = mutableListOf<Page>()
    private var covers = true

    /**
     * @param extras append the situatieschema of every level, the bill of materials and the calculation report
     * @param covers start every eendraadschema (each supply: main board and every board with its own meter) with a title sheet
     */
    fun layout(
        project: Project, highlight: Set<String> = emptySet(), selected: String? = null, extras: Boolean = true, covers: Boolean = extras,
    ): List<Drawing> {
        // a circuit without a given length shows the one measured on the cable plan
        this.project = project.mapRoots { CableRoutes.withLengths(project, it) }
        this.covers = covers
        this.highlight = highlight
        this.selected = selected
        names = project.roots.fold(emptyMap()) { m, r -> m + Numbering.compute(r) }
        tags = project.roots.fold(emptyMap()) { m, r -> m + Numbering.tags(r) }
        points = project.roots.fold(emptyMap()) { m, r -> m + Numbering.points(r) }
        // pass 1: find the first sheet of every board (for cross references); pass 2: final drawing
        boardPage = emptyMap()
        run()
        boardPage = pages.withIndex().filter { it.value.coverOf == null }.groupBy { it.value.board.id }.mapValues { it.value.first().index + 1 }
        run()
        pages.forEach(::centre)
        if (extras) extraPages()
        pages.forEach { p -> p.coverOf?.let { coverSheet(p, it) } }
        val total = pages.size
        return pages.mapIndexed { i, p ->
            frame(p, i + 1, total)
            Drawing(PAGE_W, PAGE_H, p.shapes.toList(), p.hits.toList(), if (p.coverOf != null) "Titelblad · ${p.title}" else p.title)
        }
    }

    private fun run() {
        pages.clear()
        for (r in project.roots) {
            tree = r
            for (board in Numbering.boards(r)) {
                if (covers) pages += Page(board, com.simpleelektrocad.core.model.Boards.title(project, r, board), "Titelblad", coverOf = board)
                layoutBoard(board)
            }
        }
    }

    // ------------------------------------------------------------------ bands

    /** One horizontal bus row: inline header devices, then circuits rising from the bus. */
    private class Band(
        val header: List<Block>,       // devices drawn inline before the bus (supply, main switch, RCDs)
        val circuits: List<Block>,
        val depth: Int,
        val parent: Band?,
        val owner: Block,              // the node whose bus this is
        val continuation: Boolean = false,
    ) {
        var busY = 0f
        var x0 = 0f                    // where the band's feed arrives
        var busStartX = 0f             // first point of the bus (children are fed from here)
        var page: Page? = null
        var arrows = 0                 // places taken at the start of the bus: the riser, references to other sheets
    }

    private fun isDistribution(b: Block) = b.type == BlockType.HOOFDSCHAKELAAR || b.type == BlockType.DIFFERENTIEEL

    /** Builds bands for one board in depth-first order. */
    private fun bands(board: Block): List<Band> {
        val out = mutableListOf<Band>()
        fun go(header: List<Block>, node: Block, depth: Int, parent: Band?) {
            // merge a chain of single distribution devices into one header (TELLER -> Q0 -> FD1 -> bus)
            var h = header
            var n = node
            while (n.children.size == 1 && isDistribution(n.children[0])) {
                n = n.children[0]; h = h + n
            }
            val circuits = n.children.filter { it.type == BlockType.AUTOMAAT }
            val band = Band(h, circuits, depth, parent, n)
            out += band
            for (c in n.children.filter { isDistribution(it) }) go(listOf(c), c, depth + 1, band)
        }
        go(listOf(board), board, 0, null)
        return out
    }

    private fun circuitWidth(k: Block): Float {
        val longest = k.children.maxOfOrNull { chainWidth(it) } ?: 0f
        return maxOf(92f, 30f + longest + 18f)
    }

    /** Name of the circuit (what the breaker and its cable feed), written under the breaker, below the bus. */
    private fun nameLines(k: Block): List<String> {
        val lines = PlanLayout.wrap(k.circuitName(), circuitWidth(k) - 6f, NAME_SIZE)
        return if (lines.size <= 3) lines else lines.take(2) + (lines[2] + "…")
    }

    /** Room below the bus of a row for the names of its circuits. */
    private fun namesHeight(row: List<Block>): Float = (row.maxOfOrNull { nameLines(it).size } ?: 0).let { if (it == 0) 10f else it * NAME_STEP + 10f }

    private fun circuitHeight(k: Block): Float = firstTapAbove + maxOf(0f, rows(k.children) - 1) * tapGap + 24f

    /** Rows a branch takes: the strings and the battery of an inverter stand above each other, the rest is one line. */
    private fun rows(b: Block): Float = when {
        b.children.isEmpty() || b.type == BlockType.VERDEELBORD -> 1f
        b.type == BlockType.OMVORMER -> b.children.map { rows(it) }.sum() * DC_ROW
        else -> b.children.maxOf { rows(it) }
    }
    private fun rows(l: List<Block>): Float = l.map { rows(it) }.sum()

    private fun supplyTextW(b: Block) = b.label.ifBlank { "TELLER" }.length * 7f + 8f

    private fun headerWidth(b: Block): Float = when (b.type) {
        BlockType.AANSLUITING -> 102f + supplyTextW(b)
        BlockType.VERDEELBORD -> 170f
        else -> 92f
    }

    private fun newPage(board: Block): Page {
        val title = if (board.type == BlockType.AANSLUITING) project.titleOf(board)
        else board.label.ifBlank { "Onderverdeelbord" }
        val size = BoardSize.of(board, title, project.checks.spareModulesPct)
        val best = size.rows.entries.minByOrNull { (w, n) -> w * n }
        val info = "Modules: ${size.modules} (+${project.checks.spareModulesPct} %)" + (best?.let { " → ${it.value}×${it.key}" } ?: "")
        val p = Page(board, title, info = info)
        val cont = pages.count { it.board.id == board.id && it.coverOf == null }
        p.shapes += Text(areaL + 6, areaT - 14, title.uppercase() + if (cont > 0) "  (vervolg ${cont + 1})" else "", 14f, bold = true, underline = true)
        if (board.type == BlockType.VERDEELBORD) {
            val feeder = tree.parentOf(board.id)
            val from = feeder?.let { f -> "Gevoed vanuit ${tags[f.id] ?: ""} ${names[f.id] ?: ""} — ${f.cableDescription() ?: ""} — blad /${feederPage(feeder)}" }
            if (from != null) p.shapes += Text(areaR, areaT - 14, from, 9f, anchor = Anchor.END, color = Color.MUTED)
        }
        p.fixed = p.shapes.size
        pages += p
        return p
    }

    /**
     * Moves the content of a schema sheet up so it sits in the middle of the drawing area instead of on the
     * title block (a sheet with few circuits or a continuation sheet would otherwise hang at the bottom).
     */
    private fun centre(p: Page) {
        val content = p.shapes.drop(p.fixed)
        if (content.isEmpty()) return
        val top = content.minOf { it.yRange().first }
        val bottom = content.maxOf { it.yRange().second }
        val dy = minOf(0f, (areaT + 10f + areaB - top - bottom) / 2f).coerceAtLeast(areaT + 10f - top).coerceAtMost(0f)
        if (dy > -1f) return
        val moved = content.map { it.translate(0f, dy) }
        while (p.shapes.size > p.fixed) p.shapes.removeAt(p.shapes.size - 1)
        p.shapes += moved
        val hits = p.hits.map { it.copy(y = it.y + dy) }
        p.hits.clear(); p.hits += hits
    }

    /** Height of the vertical incoming stack below the main bus: supply + main switch + RCDs. */
    private fun stackHeight(band: Band): Float = supplyHeight(band) + band.header.count { isDistribution(it) } * 86f

    /** The grid connection takes the main breaker of the grid operator and the meter; a sub-board only its feeder. */
    private fun supplyHeight(band: Band): Float = if (band.header.first().type == BlockType.AANSLUITING) 172f else 70f

    private val stackColumn = 130f

    /**
     * Bands are placed from the bottom of the sheet upwards: the incoming supply enters from below,
     * the main bus sits above it and every further RCD bus is above the previous one, so all
     * consumers end up at the top.
     */
    /** Sheet of the board that contains [feeder] (for "van -F2 /1"). */
    private fun feederPage(feeder: Block?): Int {
        if (feeder == null) return 1
        val board = tree.ancestorsOf(feeder.id).lastOrNull { it.type == BlockType.VERDEELBORD } ?: tree
        return boardPage[board.id] ?: 1
    }

    private fun layoutBoard(board: Block) {
        val all = bands(board)
        var page = newPage(board)
        var bottom = areaB
        for (band in all) {
            val vertical = band.parent == null
            val indent = band.parent?.busStartX ?: areaL
            band.x0 = indent
            val firstRowStart = if (vertical) indent + stackColumn + 34f
            else indent + band.header.sumOf { headerWidth(it).toDouble() }.toFloat() + 26f
            // split circuits into rows that fit the width
            val rows = mutableListOf<MutableList<Block>>(mutableListOf())
            var x = firstRowStart
            for (k in band.circuits) {
                val w = circuitWidth(k)
                if (x + w > areaR - 30f && rows.last().isNotEmpty()) {
                    rows += mutableListOf<Block>(); x = if (vertical) firstRowStart else indent + 60f
                }
                rows.last() += k; x += w
            }
            for ((ri, row) in rows.withIndex()) {
                val h = if (row.isEmpty()) 72f else maxOf(row.maxOf { circuitHeight(it) }, if (ri == 0) 100f else 60f) + 10f
                // a bus fed from another sheet needs room below it for its arrow with the "van …" reference
                fun below() = maxOf(namesHeight(row), if (vertical && ri == 0) stackHeight(band) + 4f else if (ri == 0 && band.parent?.page !== page) FEED_ARROW + 12f else 10f)
                if (bottom - below() - h < areaT && bottom < areaB - 20f) {
                    page = newPage(board); bottom = areaB
                }
                val busY = bottom - below()
                if (ri == 0) {
                    band.busY = busY; band.page = page
                    // vertical feed from the parent bus below (same sheet) or an incoming line from below
                    band.parent?.let { pb ->
                        if (pb.page === page) {
                            page.shapes += Line(pb.busStartX, pb.busY, pb.busStartX, busY)
                            if (pb.arrows == 0) pb.arrows = 1
                            page.shapes += Circle(pb.busStartX, pb.busY, 2.5f, filled = true)
                        } else {
                            // feed comes from another sheet: short stub from below here, arrow up on the parent's sheet
                            val px = band.x0
                            // the references read along their arrow
                            page.shapes += Line(px, busY + FEED_ARROW, px, busY)
                            page.shapes += arrowUp(px, busY + FEED_ARROW - 7f)
                            page.shapes += Text(px - 5f, busY + FEED_ARROW - 2f, "van ${tags[pb.owner.id]?.ifBlank { null } ?: pb.owner.label.ifBlank { "TELLER" }} /${pages.indexOf(pb.page) + 1}", 8f, color = Color.MUTED, rotation = -90f)
                            pb.page?.let { pp ->
                                // one arrow per reference, side by side; beside the riser of a band on the same sheet
                                val ppx = pb.busStartX - pb.arrows++ * if (pb.parent == null) 20f else 12f
                                if (ppx < pb.busStartX) { pp.shapes += Line(ppx, pb.busY, pb.busStartX, pb.busY); pp.shapes += Circle(ppx, pb.busY, 2f, filled = true) }
                                pp.shapes += Line(ppx, pb.busY, ppx, pb.busY - FEED_ARROW)
                                pp.shapes += arrowUp(ppx, pb.busY - FEED_ARROW)
                                pp.shapes += Text(ppx - 5f, pb.busY - 5f, "=${tags[band.owner.id] ?: ""} → /${pages.indexOf(page) + 1}", 8f, color = Color.MUTED, rotation = -90f)
                            }
                        }
                    }
                    drawHeader(page, band, busY)
                    drawRow(page, band, row, firstRowStart, busY, last = rows.size == 1, first = true)
                } else {
                    // continuation of the same bus on a higher row
                    val start = if (vertical) firstRowStart else indent + 60f
                    page.shapes += Text(start - 8, busY + 3, "=${tags[band.owner.id] ?: names[band.owner.id] ?: ""} ◄", 8f, anchor = Anchor.END, color = Color.MUTED)
                    drawRow(page, band, row, start, busY, last = ri == rows.lastIndex, first = false)
                }
                bottom = busY - h - 12f
            }
        }
    }

    private fun drawRow(page: Page, band: Band, row: List<Block>, startX: Float, busY: Float, last: Boolean, first: Boolean) {
        var x = startX
        val cxs = mutableListOf<Float>()
        for (k in row) {
            val cx = x + 24f
            cxs += cx
            drawCircuit(page, k, cx, busY, circuitWidth(k))
            x += circuitWidth(k)
        }
        val from = if (first) band.busStartX else startX - 20f
        val to = if (cxs.isEmpty()) from + 40f else cxs.last()
        page.shapes += Line(from, busY, to + if (last) 0f else 30f, busY, width = 2.2f)
        if (!last) {
            page.shapes += Line(to + 30f, busY, to + 40f, busY, width = 2.2f)
            page.shapes += arrowRight(to + 40f, busY)
            page.shapes += Text(to + 50f, busY + 3, "=${tags[band.owner.id] ?: ""} ►", 8f, color = Color.MUTED)
        }
    }

    // ------------------------------------------------------------------ header devices (horizontal)

    private fun drawHeader(page: Page, band: Band, busY: Float) {
        if (band.parent == null) { drawIncoming(page, band, busY); return }
        var x = band.x0
        for ((i, d) in band.header.withIndex()) {
            val w = headerWidth(d)
            val isFirst = i == 0
            when (d.type) {
                BlockType.AANSLUITING -> {
                    page.shapes += Text(x, busY - 6, d.label.ifBlank { "TELLER" }, 11f, bold = true)
                    val lx = x + supplyTextW(d)
                    page.shapes += Line(lx, busY, x + w, busY)
                    hatch(page, lx + 26f, busY, d.effectiveCores, horizontal = true)
                    layingMarks(page, Mapper.right(lx + 40f, busY), Standards.InstallMethod.of(d.installMethod) ?: Standards.InstallMethod.DEFAULT)
                    d.cableDescription()?.let { page.shapes += Text(lx + 14f, busY + 16, it, 8f) }
                    page.shapes += Text(lx + 14f, busY - 12, when { d.poles >= 4 -> "3N~400V"; d.poles == 3 -> "3~230V"; else -> "1N~230V" }, 7f, color = Color.MUTED)
                    page.shapes += Text(lx + 14f, busY + 26, "${d.ampere ?: "?"} A", 7f, color = Color.MUTED)
                }
                BlockType.VERDEELBORD -> {
                    val feeder = tree.parentOf(d.id)
                    page.shapes += arrowRight(x + 14f, busY)
                    page.shapes += Line(x + 14f, busY, x + w, busY)
                    page.shapes += Text(x, busY - 8, "van ${feeder?.let { tags[it.id] } ?: ""} /${feederPage(feeder)}", 9f, bold = true)
                    feeder?.cableDescription()?.let { page.shapes += Text(x + 20f, busY + 16, it, 8f) }
                    feeder?.let { hatch(page, x + 60f, busY, it.effectiveCores, horizontal = true) }
                }
                else -> {
                    if (isFirst && band.parent != null) {
                        page.shapes += Circle(x, busY, 2.5f, filled = true)
                    }
                    val sx = x + 18f
                    page.shapes += Line(x, busY, sx, busY)
                    val m = Mapper.right(sx, busY)
                    if (d.type == BlockType.HOOFDSCHAKELAAR) symSwitch(page, m) else symRcd(page, m)
                    page.shapes += Line(sx + 56f, busY, x + w, busY)
                    val lines = buildList {
                        add(tags[d.id] ?: "")
                        add("${d.polesText}")
                        if (d.type == BlockType.DIFFERENTIEEL) add("IΔn = ${d.sensitivityMa ?: "?"}mA${d.rcdType?.let { " ($it)" } ?: ""}")
                        add("In = ${d.ampere ?: "?"}A")
                        if (d.type == BlockType.HOOFDSCHAKELAAR && d.label.isNotBlank()) add(d.label)
                    }
                    lines.forEachIndexed { li, t ->
                        page.shapes += Text(sx + 28f, busY - 58f + li * 9.5f, t, if (li == 0) 9f else 7.5f, bold = li == 0,
                            anchor = Anchor.MIDDLE, color = if (d.id in highlight) Color.ERROR else Color.INK)
                    }
                    hit(page, d, x, busY - 66f, w, 80f)
                }
            }
            if (d.type == BlockType.AANSLUITING || d.type == BlockType.VERDEELBORD) hit(page, d, x, busY - 30f, w, 50f)
            x += w
        }
        band.busStartX = x
        if (band.parent == null && band.header.size == 1 && band.header[0].type.let { it == BlockType.AANSLUITING || it == BlockType.VERDEELBORD }) {
            band.busStartX = x
        }
    }

    /** Incoming supply drawn vertically from the bottom up to the main bus. */
    private fun drawIncoming(page: Page, band: Band, busY: Float) {
        val cx = band.x0 + stackColumn
        val yb = busY + stackHeight(band)
        val d0 = band.header.first()
        val lx = cx - 14f
        // supply: label at the bottom, arrow up, cable with hatch marks
        if (d0.type == BlockType.VERDEELBORD) {
            val feeder = tree.parentOf(d0.id)
            page.shapes += Text(cx + 11f, yb - 10f, "van ${feeder?.let { tags[it.id] } ?: ""} /${feederPage(feeder)}", 9f, bold = true, rotation = -90f)
            feeder?.cableDescription()?.let { page.shapes += Text(lx, yb - 34f, it, 8f, anchor = Anchor.END) }
            feeder?.let {
                hatch(page, cx, yb - 24f, it.effectiveCores, horizontal = false)
                layingMarks(page, Mapper.up(cx, yb - 32f), Standards.InstallMethod.of(it.installMethod) ?: Standards.InstallMethod.DEFAULT)
            }
            page.shapes += Line(cx, yb - 12f, cx, yb - 70f)
            page.shapes += arrowUp(cx, yb - 12f - 0f)
            hit(page, d0, cx - 70f, yb - 66f, 140f, 74f)
        } else {
            // the connection from the bottom up: grid -> main breaker of the grid operator -> kWh meter -> cable to the board
            page.shapes += Text(cx, yb + 8f, "NET", 11f, bold = true, anchor = Anchor.MIDDLE)
            page.shapes += Text(cx + 17f, yb + 8f, "distributienetbeheerder", 7f, color = Color.MUTED)
            page.shapes += Line(cx, yb - 9f, cx, yb - 14f)
            page.shapes += arrowUp(cx, yb - 10f)
            symBreaker(page, Mapper.up(cx, yb - 14f))
            val col = if (d0.id in highlight) Color.ERROR else Color.INK
            page.shapes += Text(lx, yb - 52f, "Hoofdautomaat", 9f, bold = true, anchor = Anchor.END, color = col)
            page.shapes += Text(lx, yb - 42.5f, "${d0.polesText} · In = ${d0.ampere ?: "?"}A", 7.5f, anchor = Anchor.END, color = col)
            page.shapes += Text(lx, yb - 33f, "(netbeheerder)", 7f, anchor = Anchor.END, color = Color.MUTED)
            // the meter: a box with kWh (AREI tabel 2.23)
            page.shapes += Line(cx, yb - 70f, cx, yb - 78f)
            page.shapes += Rect(cx - 15f, yb - 100f, 30f, 22f, 1.3f)
            page.shapes += Line(cx - 15f, yb - 95f, cx + 15f, yb - 95f, 1f)
            page.shapes += Text(cx, yb - 83.5f, "kWh", 8f, bold = true, anchor = Anchor.MIDDLE)
            page.shapes += Text(cx - 19f, yb - 85f, d0.label.ifBlank { "TELLER" }, 11f, bold = true, anchor = Anchor.END)
            // the cable from the meter to the board, with its voltage and kind of current
            page.shapes += Line(cx, yb - 100f, cx, yb - 172f)
            hatch(page, cx, yb - 110f, d0.effectiveCores, horizontal = false)
            layingMarks(page, Mapper.up(cx, yb - 118f), Standards.InstallMethod.of(d0.installMethod) ?: Standards.InstallMethod.DEFAULT)
            d0.cableDescription()?.let { page.shapes += Text(lx, yb - 130f, it, 8f, anchor = Anchor.END) }
            val net = when { d0.poles >= 4 -> "3N~400V"; d0.poles == 3 -> "3~230V"; else -> "1N~230V" }
            page.shapes += Text(cx + 14f, yb - 131f, net, 7f, color = Color.MUTED)
            page.shapes += Text(cx + 14f, yb - 122f, "${d0.ampere ?: "?"} A", 7f, color = Color.MUTED)
            earthing(page, cx, yb)
            hit(page, d0, cx - 90f, yb - 104f, 160f, 124f)
        }
        // main switch / RCDs, each rising from the one below
        var y = yb - supplyHeight(band)
        for (d in band.header.drop(1)) {
            page.shapes += Line(cx, y, cx, y - 15f)
            val m = Mapper.up(cx, y - 15f)
            if (d.type == BlockType.HOOFDSCHAKELAAR) symSwitch(page, m) else symRcd(page, m)
            page.shapes += Line(cx, y - 71f, cx, y - 86f)
            val lines = buildList {
                add(tags[d.id] ?: "")
                add("${d.polesText}")
                if (d.type == BlockType.DIFFERENTIEEL) add("IΔn = ${d.sensitivityMa ?: "?"}mA${d.rcdType?.let { " ($it)" } ?: ""}")
                add("In = ${d.ampere ?: "?"}A")
                if (d.type == BlockType.HOOFDSCHAKELAAR && d.label.isNotBlank()) add(d.label)
            }
            lines.forEachIndexed { li, t ->
                page.shapes += Text(lx, y - 60f + li * 9.5f, t, if (li == 0) 9f else 7.5f, bold = li == 0,
                    anchor = Anchor.END, color = if (d.id in highlight) Color.ERROR else Color.INK)
            }
            hit(page, d, cx - 100f, y - 80f, 130f, 74f)
            y -= 86f
        }
        page.shapes += Circle(cx, busY, 2.5f, filled = true)
        band.busStartX = cx
    }

    // ------------------------------------------------------------------ circuits (vertical)

    private fun drawCircuit(page: Page, k: Block, cx: Float, busY: Float, width: Float) {
        val err = k.id in highlight
        page.shapes += Circle(cx, busY, 2.5f, filled = true)
        page.shapes += Text(cx - 5, busY - 4, names[k.id] ?: "?", 15f, anchor = Anchor.END, color = if (err) Color.ERROR else Color.INK)
        page.shapes += Line(cx, busY, cx, busY - 18f)
        symBreaker(page, Mapper.up(cx, busY - 18f))
        val tx = cx - 14f
        val info = listOf(tags[k.id] ?: "", "${k.polesText}  ${k.effectiveCurve}", "In = ${k.ampere ?: "?"}A")
        info.forEachIndexed { i, t ->
            page.shapes += Text(tx, busY - 58f + i * 9.5f, t, if (i == 0) 9f else 7.5f, bold = i == 0, anchor = Anchor.END,
                color = if (err) Color.ERROR else Color.INK)
        }
        val top = busY - firstTapAbove - rows(k.children.dropLast(1)) * tapGap
        page.shapes += Line(cx, busY - breakerTop + 4f, cx, if (k.children.isEmpty()) busY - firstTapAbove + 20f else top)
        hatch(page, cx, busY - 82f, k.effectiveCores, horizontal = false)
        val cable = listOfNotNull(k.cableDescription(), k.cableLengthM?.let { "${kotlin.math.ceil(it).toInt()} m" }).joinToString("  ")
        // how it is laid (AREI tabel 2.23, C): marks on the side of the wall, the cable type on the other side
        val method = Standards.InstallMethod.of(k.installMethod) ?: Standards.InstallMethod.DEFAULT
        layingMarks(page, Mapper.up(cx, busY - 96f), method)
        val onWall = method.onWall
        page.shapes += Text(if (onWall) cx - 5f else cx + 10.5f, busY - 92f, cable, 7.5f, rotation = -90f, color = if (err) Color.ERROR else Color.INK)
        val name = nameLines(k)
        name.forEachIndexed { i, t ->
            page.shapes += Text(cx - 22f, busY + 12f + i * NAME_STEP, t, NAME_SIZE, bold = true, color = if (err) Color.ERROR else Color.INK)
        }
        // taps
        for ((i, c) in k.children.withIndex()) {
            val ty = busY - firstTapAbove - rows(k.children.take(i)) * tapGap
            page.shapes += Circle(cx, ty, 2f, filled = true)
            // the point numbers of this tap, as on the situatieschema ("3", "4–7")
            val r = points[c.id]?.second
            page.shapes += Text(cx - 5, ty - 3, r?.let { if (it.first == it.last) "${it.first}" else "${it.first}–${it.last}" } ?: "", 8f, anchor = Anchor.END)
            page.shapes += Line(cx, ty, cx + 16f, ty)
            val end = drawChain(page, c, cx + 16f, ty)
            hit(page, c, cx + 4f, ty - 14f, maxOf(30f, end - cx), 24f)
        }
        hit(page, k, cx - 50f, busY - breakerTop - 50f, width - 4f, breakerTop + 58f + name.size * NAME_STEP)
    }

    /** Width of a branch chain (control + what it switches, or one load). */
    private fun chainWidth(b: Block): Float =
        if (b.type == BlockType.VERDEELBORD) 40f + 6.2f * (b.label.ifBlank { "Onderverdeelbord" }.length + 3)
        else if (b.type == BlockType.OMVORMER) symWidth(b) + 14f + (b.children.maxOfOrNull { chainWidth(it) } ?: 0f)
        else symWidth(b) + b.children.sumOf { chainWidth(it).toDouble() + 6 }.toFloat()

    /** Width of the text beside a source. */
    private fun sourceTextW(b: Block): Float = (b.sourceLines().maxOfOrNull { it.length } ?: 0) * 3.5f + 4f

    private fun symWidth(b: Block): Float = if (b.smart.isNotEmpty()) 8f + PlanLayout.smartWidth(b) + (if (SmartControl.EXTENSION in b.smart) 14f else 6f) else when (b.type) {
        BlockType.OMVORMER, BlockType.ZONNEPANELEN, BlockType.THUISBATTERIJ -> 33f + sourceTextW(b) + if (b.type.isDcSource && b.cableSection != null) 40f else 0f
        BlockType.DC_SCHEIDER, BlockType.DC_ZEKERING, BlockType.DC_OVERSPANNING -> 34f
        BlockType.STOPCONTACT -> 26f + SOCKET_STEP * (PlanLayout.outletsOf(b) - 1) + if (b.splashProof) 6f else 0f
        BlockType.LICHTPUNT -> 22f
        BlockType.SCHAKELAAR, BlockType.WISSELSCHAKELAAR, BlockType.KRUISSCHAKELAAR, BlockType.DIMMER -> 26f
        BlockType.TELERUPTOR, BlockType.TIJDSCHAKELAAR, BlockType.SCHAKELKLOK, BlockType.THERMOSTAAT -> 36f
        BlockType.TL_ARMATUUR -> 34f
        in PlanLayout.pointSymbols -> 28f
        BlockType.TRANSFORMATOR -> 40f
        BlockType.VERDEELBORD -> 30f
        else -> 38f
    }

    /** Draws a branch starting at (x, y) going right; returns the end x. */
    private fun drawChain(page: Page, b: Block, x: Float, y: Float): Float {
        var cx = drawLoad(page, b, x, y)
        if (b.type == BlockType.VERDEELBORD) return cx
        if (b.type == BlockType.OMVORMER) {
            // the DC side: one row per string or battery, from a common riser
            var end = cx; var row = 0f; var lastRows = 0f
            for (c in b.children) {
                val ry = y - row * tapGap
                page.shapes += Line(cx, ry, cx + 8f, ry)
                if (row > 0) page.shapes += Line(cx, y - (row - lastRows) * tapGap, cx, ry)
                val e = drawChain(page, c, cx + 8f, ry)
                hit(page, c, cx + 4f, ry - 12f, maxOf(30f, e - cx), 24f)
                end = maxOf(end, e); lastRows = rows(c) * DC_ROW; row += lastRows
            }
            return end
        }
        for (c in b.children) {
            page.shapes += Line(cx, y, cx + 6f, y)
            cx = drawChain(page, c, cx + 6f, y)
        }
        return cx
    }

    private fun drawLoad(page: Page, b: Block, x: Float, y: Float): Float {
        val col = if (b.id in highlight) Color.ERROR else Color.INK
        val w = symWidth(b)
        if (b.smart.isNotEmpty()) {
            val sw = PlanLayout.smartWidth(b)
            page.shapes += Line(x, y, x + 8f, y)
            PlanLayout.smartSymbol(b, x + 8f + sw / 2, y, page.shapes)
            if (b.children.isNotEmpty()) page.shapes += Line(x + 8f + sw, y, x + w, y)
            if (b.count > 1) page.shapes += Text(x + 10f + sw, y + 12f, "${b.count}", 7f, bold = true, color = col)
        } else when (b.type) {
            BlockType.OMVORMER, BlockType.ZONNEPANELEN, BlockType.THUISBATTERIJ -> {
                var sx = x
                if (b.type.isDcSource && b.cableSection != null) {
                    page.shapes += Line(x, y, x + 40f, y)
                    page.shapes += Text(x + 2f, y - 3f, "2×${fmt(b.cableSection).replace('.', ',')} mm²", 6.5f)
                    sx += 40f
                }
                page.shapes += Line(sx, y, sx + 8f, y)
                ApplianceSymbols.draw(b.type, sx + 19f, y, 22f, page.shapes, bidirectional = b.isBidirectional)
                b.sourceLines().forEachIndexed { i, t -> page.shapes += Text(sx + 32.5f, y - 3f + i * 10f, t, 6.8f, color = col) }
                if (b.type == BlockType.ZONNEPANELEN && !inLegend) {
                    // the metal frame of the modules is earthed (AREI 7.112.2)
                    page.shapes += Line(sx + 14f, y + 11f, sx + 14f, y + 14f, 0.9f)
                    for ((k, h) in listOf(4f, 2.6f, 1.2f).withIndex()) page.shapes += Line(sx + 14f - h, y + 14f + k * 1.8f, sx + 14f + h, y + 14f + k * 1.8f, 0.9f)
                }
                if (b.type == BlockType.OMVORMER && b.children.isNotEmpty()) page.shapes += Line(sx + 30f, y, x + w, y)
            }
            BlockType.DC_SCHEIDER -> {
                page.shapes += Line(x, y, x + 8f, y); page.shapes += Line(x + 8f, y - 3.5f, x + 8f, y + 3.5f)
                page.shapes += Line(x + 10f, y - 8f, x + 25f, y, 1.6f); page.shapes += Line(x + 25f, y, x + w, y)
                b.ampere?.let { page.shapes += Text(x + 8f, y + 10f, "$it A", 6.5f, color = col) }
            }
            BlockType.DC_ZEKERING -> {
                page.shapes += Line(x, y, x + w, y); page.shapes += Rect(x + 8f, y - 4f, 18f, 8f, 1.2f)
                b.ampere?.let { page.shapes += Text(x + 8f, y + 12f, "$it A", 6.5f, color = col) }
            }
            BlockType.DC_OVERSPANNING -> {
                // on a branch to earth: a box with an arrow
                page.shapes += Line(x, y, x + w, y); page.shapes += Circle(x + 14f, y, 1.8f, filled = true)
                page.shapes += Line(x + 14f, y, x + 14f, y + 4f, 1f); page.shapes += Rect(x + 10.5f, y + 4f, 7f, 8f, 1f)
                page.shapes += Polyline(listOf(x + 12f to y + 7.5f, x + 14f to y + 10.5f, x + 16f to y + 7.5f), 1f)
                page.shapes += Line(x + 14f, y + 12f, x + 14f, y + 14f, 1f)
                for ((k, h) in listOf(4f, 2.6f, 1.2f).withIndex()) page.shapes += Line(x + 14f - h, y + 14f + k * 1.8f, x + 14f + h, y + 14f + k * 1.8f, 0.9f)
                page.shapes += Text(x + 19f, y + 10f, "SPD", 6f, color = Color.MUTED)
            }
            BlockType.STOPCONTACT -> {
                // the plan symbol of AREI tabel 2.23 (stem, earth bar, dome, feet of the child protection), turned so
                // that its stem is the lead; a multiple socket (one point) is repeated along the lead, as in AREI figuur 3.1
                val n = PlanLayout.outletsOf(b)
                val cx = x + 12f
                // local (u, v) of the plan symbol, its back up, to the sheet with the back to the left
                fun px(u: Float, v: Float) = cx + v
                fun py(u: Float, v: Float) = y - u
                fun seg(u1: Float, v1: Float, u2: Float, v2: Float) { page.shapes += Line(px(u1, v1), py(u1, v1), px(u2, v2), py(u2, v2), 1.3f) }
                page.shapes += Line(x, y, px(0f, -9f), y)
                for (k in 0 until n) {
                    val d = SOCKET_STEP * k
                    seg(0f, d - if (k == 0) 9f else SOCKET_STEP + 3.5f, 0f, d - 3.5f)
                    seg(-7f, d - 3.5f, 7f, d - 3.5f)
                    page.shapes += Polyline((0..16).map { i -> val a = PI + PI * i / 16; val u = (6f * cos(a)).toFloat(); val v = d + 2.5f + (6f * sin(a)).toFloat(); px(u, v) to py(u, v) }, 1.3f)
                    seg(-6f, d + 2.5f, -8.5f, d + 2.5f); seg(6f, d + 2.5f, 8.5f, d + 2.5f)
                }
                val end = cx + 2.5f + SOCKET_STEP * (n - 1)
                if (b.splashProof) page.shapes += Text(end + 4f, y - 4f, "h", 8f, bold = true, color = col)
                if (b.count > 1) page.shapes += Text(end + 4f, y + 14f, "${b.count}", 7f, bold = true, color = col)
            }
            BlockType.LICHTPUNT -> {
                // AREI: the cross at the end of the lead
                page.shapes += Line(x, y, x + 13f, y)
                val d = 5.5f
                page.shapes += Line(x + 13f - d, y - d, x + 13f + d, y + d, width = 1.3f)
                page.shapes += Line(x + 13f - d, y + d, x + 13f + d, y - d, width = 1.3f)
                if (b.count > 1) page.shapes += Text(x + 19f, y + 12f, "${b.count}", 7f, bold = true, color = col)
            }
            BlockType.SCHAKELAAR, BlockType.WISSELSCHAKELAAR, BlockType.KRUISSCHAKELAAR, BlockType.DIMMER -> {
                // AREI: the open circle on the wire and its strokes (two-way: both sides; intermediate: crossing)
                page.shapes += Line(x, y, x + 5f, y)
                page.shapes += Circle(x + 9f, y, 4f)
                val strokes = when (b.type) {
                    BlockType.WISSELSCHAKELAAR -> listOf(1f to -1f, -1f to 1f)
                    BlockType.KRUISSCHAKELAAR -> listOf(1f to -1f, -1f to 1f, 1f to 1f, -1f to -1f)
                    else -> listOf(1f to -1f)
                }
                for ((dx, dy) in strokes) {
                    val sx = x + 9f + 2.9f * dx; val sy = y + 2.9f * dy
                    val ex = x + 9f + 9f * dx; val ey = y + 9f * dy
                    page.shapes += Line(sx, sy, ex, ey, 1f)
                    page.shapes += Line(ex, ey, ex - 2.8f * dy, ey + 2.8f * dx, 1f)
                }
                if (b.type == BlockType.DIMMER) page.shapes += Polyline(listOf(x + 13f to y - 9f, x + 17f to y - 9f, x + 15f to y - 6.5f, x + 13f to y - 9f), 0.9f)
                page.shapes += Line(x + 13f, y, x + w, y)
            }
            BlockType.TELERUPTOR, BlockType.TIJDSCHAKELAAR, BlockType.SCHAKELKLOK, BlockType.THERMOSTAAT -> {
                page.shapes += Line(x, y, x + 9f, y)
                PlanLayout.symbol(b.type, x + 18f, y, page.shapes, col)
                page.shapes += Line(x + 27f, y, x + w, y)
            }
            BlockType.WANDLICHTPUNT -> {
                // the cross against the wall, which stands at its far side (AREI figuur 3.1)
                val c = x + 14f; val d = 5.5f
                page.shapes += Line(x, y, c, y)
                page.shapes += Line(c - d, y - d, c + d, y + d, width = 1.3f)
                page.shapes += Line(c - d, y + d, c + d, y - d, width = 1.3f)
                page.shapes += Line(c + d + 1f, y - 7.5f, c + d + 1f, y + 7.5f, width = 1.5f)
                if (b.count > 1) page.shapes += Text(c + d + 3f, y + 13f, "${b.count}", 7f, bold = true, color = col)
            }
            in PlanLayout.pointSymbols -> {
                // the other point symbols of AREI tabel 2.23 at the end of the lead
                val lead = if (b.type == BlockType.TL_ARMATUUR) 7f else 9f
                page.shapes += Line(x, y, x + lead, y)
                val cx = when (b.type) { BlockType.TL_ARMATUUR -> x + 18f; BlockType.BEL -> x + 12f; else -> x + lead + 7f }
                PlanLayout.symbol(b.type, cx, y, page.shapes, col)
                if (b.count > 1) page.shapes += Text(x + w - 4f, y + 13f, "${b.count}", 7f, bold = true, color = col)
                if (b.type.category == com.simpleelektrocad.core.model.Category.CONTROL) page.shapes += Line(cx + 7f, y, x + w, y)
            }
            BlockType.TRANSFORMATOR -> {
                page.shapes += Line(x, y, x + 6f, y)
                page.shapes += Circle(x + 15f, y, 9f)
                page.shapes += Circle(x + 25f, y, 9f)
            }
            BlockType.VERDEELBORD -> {
                page.shapes += Line(x, y, x + 60f, y)
                page.shapes += arrowRight(x + 66f, y)
                val ref = boardPage[b.id]?.let { " /$it" } ?: ""
                page.shapes += Text(x + 4f, y - 4f, b.label.ifBlank { "Onderverdeelbord" } + ref, 9f, bold = true, color = Color.ACCENT)
                return x + 70f
            }
            else -> if (ApplianceSymbols.has(b.type)) {
                page.shapes += Line(x, y, x + 8f, y)
                ApplianceSymbols.draw(b.type, x + 19f, y, 22f, page.shapes)
                if (b.count > 1) page.shapes += Text(x + 32f, y + 13f, "${b.count}", 7f, bold = true, color = col)
            } else {
                page.shapes += Line(x, y, x + 6f, y)
                page.shapes += Rect(x + 6f, y - 8f, 30f, 16f)
                page.shapes += Text(x + 21f, y + 3.5f, b.type.short, 8f, bold = true, anchor = Anchor.MIDDLE, color = col)
                if (b.count > 1) page.shapes += Text(x + 38f, y + 11f, "${b.count}", 7f, bold = true, color = col)
            }
        }
        val label = listOf(b.label, b.room).filter { it.isNotBlank() }.joinToString(" · ")
        if (label.isNotBlank() && b.type.category != com.simpleelektrocad.core.model.Category.CONTROL) {
            page.shapes += Text(x + 2f, y - if (b.smart.isNotEmpty()) 19f else if (ApplianceSymbols.has(b.type)) 14f else 10f, label, 6.5f, color = Color.MUTED)
        }
        return x + w
    }

    // ------------------------------------------------------------------ symbols in local coordinates

    /** Maps local symbol coordinates (a = along the wire from the input, p = across) to the page. */
    private class Mapper(val ox: Float, val oy: Float, val upward: Boolean) {
        fun x(a: Float, p: Float) = if (upward) ox + p else ox + a
        fun y(a: Float, p: Float) = if (upward) oy - a else oy + p
        companion object {
            fun up(x: Float, y: Float) = Mapper(x, y, true)
            fun right(x: Float, y: Float) = Mapper(x, y, false)
        }
    }

    private fun Page.line(m: Mapper, a1: Float, p1: Float, a2: Float, p2: Float, w: Float = 1.3f) {
        shapes += Line(m.x(a1, p1), m.y(a1, p1), m.x(a2, p2), m.y(a2, p2), w)
    }

    /** Contact with blade: wire 0–16, open blade 16–40, wire 40–56. */
    private fun blade(page: Page, m: Mapper) {
        page.line(m, 0f, 0f, 16f, 0f)
        page.line(m, 40f, 0f, 18f, -11f, 1.8f)
        page.line(m, 40f, 0f, 56f, 0f)
    }

    private fun symBreaker(page: Page, m: Mapper) {
        blade(page, m)
        page.line(m, 12f, -4f, 20f, 4f); page.line(m, 12f, 4f, 20f, -4f)
        // thermal-magnetic release box (EPLAN style)
        page.line(m, 24f, 6f, 24f, 13f, 1f); page.line(m, 24f, 13f, 32f, 13f, 1f); page.line(m, 32f, 13f, 32f, 6f, 1f)
    }

    private fun symSwitch(page: Page, m: Mapper) {
        blade(page, m)
        page.line(m, 16f, -4f, 16f, 4f, 1.8f)
    }

    private fun symRcd(page: Page, m: Mapper) {
        symSwitch(page, m)
        // toroid around the conductor and trip link
        val pts = (0..24).map { i ->
            val t = 2 * PI * i / 24
            val a = 48f + 3.5f * sin(t).toFloat(); val p = 10f * cos(t).toFloat()
            m.x(a, p) to m.y(a, p)
        }
        page.shapes += Polyline(pts, 1f)
        page.line(m, 48f, 10f, 48f, 16f, 1f); page.line(m, 48f, 16f, 28f, 16f, 1f); page.line(m, 28f, 16f, 28f, -6f, 1f)
        page.shapes += Rect(m.x(44f, 18f) - 5f, m.y(44f, 18f) - 5f, 10f, 10f, 1f)
    }

    /**
     * The earthing of the installation beside the connection (AREI tabel 2.23): the protective conductor from the
     * main earth terminal through the earthing disconnector (aardingsonderbreker) to the earth electrode, with Ra.
     */
    private fun earthing(page: Page, cx: Float, yb: Float) {
        val ex = cx + 70f
        val top = yb - 164f
        page.shapes += Line(cx, top, ex, top, 0.9f)
        page.shapes += Circle(cx, top, 2f, filled = true)
        page.shapes += Text(cx + 14f, top + 8.5f, "PE", 7f, color = Color.MUTED)
        page.shapes += Line(ex, top, ex, yb - 88f, 0.9f)
        // aardingsonderbreker: two pairs of short bars across the conductor
        for (dy in listOf(88f, 85f, 73f, 70f)) page.shapes += Line(ex - 6f, yb - dy, ex + 6f, yb - dy, 1.3f)
        page.shapes += Line(ex, yb - 85f, ex, yb - 73f, 0.9f)
        page.shapes += Line(ex, yb - 70f, ex, yb - 26f, 0.9f)
        // aardelektrode: three bars getting shorter
        page.shapes += Line(ex - 9f, yb - 26f, ex + 9f, yb - 26f, 1.5f)
        page.shapes += Line(ex - 6f, yb - 22f, ex + 6f, yb - 22f, 1.5f)
        page.shapes += Line(ex - 3f, yb - 18f, ex + 3f, yb - 18f, 1.5f)
        page.shapes += Text(ex + 13f, yb - 76.5f, "Aardingsonderbreker", 7f)
        page.shapes += Text(ex + 13f, yb - 26f, "Aardelektrode", 7f)
        page.shapes += Text(ex + 13f, yb - 17f, listOfNotNull("Net ${project.earthing}", project.earthResistanceOhm?.let { "Ra = ${fmt(it)} Ω" }).joinToString(" · "), 7f, color = Color.MUTED)
    }

    /** On the wall: the marks and the wall stand on the other side of the line. */
    private val Standards.InstallMethod.onWall: Boolean
        get() = this == Standards.InstallMethod.OPBOUW || this == Standards.InstallMethod.BUIS_OPBOUW

    /**
     * How a cable is laid, by the marks of AREI tabel 2.23 (C. Elektrische leidingen) along the line from the origin of
     * [m]: the comb is a wall (in the wall its teeth point to the line, on the wall away from it), the circle a
     * conduit, the shrinking bars the ground. The marks take 34 units.
     */
    private fun layingMarks(page: Page, m: Mapper, method: Standards.InstallMethod) {
        val side = if (method.onWall) 1f else -1f
        fun comb(a: Float) {
            // spine far from the line for a cable in the wall, next to it for one on the wall
            val spine = if (method.onWall) 4.5f else -11.5f
            page.line(m, a - 4.5f, spine, a + 4.5f, spine, 1f)
            for (d in listOf(-4.5f, 0f, 4.5f)) page.line(m, a + d, spine, a + d, spine + 7f, 1f)
        }
        fun conduit(a: Float) { page.shapes += Circle(m.x(a, side * 8f), m.y(a, side * 8f), 2.8f, width = 1f) }
        when (method) {
            Standards.InstallMethod.BUIS, Standards.InstallMethod.BUIS_OPBOUW -> { comb(5f); conduit(16.5f); comb(28f) }
            Standards.InstallMethod.WAND, Standards.InstallMethod.OPBOUW -> { comb(5f); comb(28f) }
            Standards.InstallMethod.GROND -> for ((p, h) in listOf(-11f to 7f, -8f to 4.5f, -5f to 2f)) page.line(m, 16.5f - h, p, 16.5f + h, p, 1f)
        }
    }

    private fun hatch(page: Page, x: Float, y: Float, n: Int, horizontal: Boolean) {
        for (i in 0 until n) {
            val o = (i - (n - 1) / 2f) * 3.2f
            if (horizontal) page.shapes += Line(x + o - 3f, y + 4f, x + o + 3f, y - 4f, 1f)
            else page.shapes += Line(x - 4f, y + o + 3f, x + 4f, y + o - 3f, 1f)
        }
    }

    private fun arrowRight(x: Float, y: Float): Shape = Polyline(listOf(x - 7f to y - 3.5f, x to y, x - 7f to y + 3.5f), 1.3f)
    private fun arrowUp(x: Float, y: Float): Shape = Polyline(listOf(x - 3.5f to y + 7f, x to y, x + 3.5f to y + 7f), 1.3f)
    private fun arrowDown(x: Float, y: Float): Shape = Polyline(listOf(x - 3.5f to y - 7f, x to y, x + 3.5f to y - 7f), 1.3f)

    private fun hit(page: Page, b: Block, x: Float, y: Float, w: Float, h: Float) {
        page.hits += HitBox(b.id, x, y, w, h)
        if (b.id == selected) page.shapes += Rect(x, y, w, h, 1.6f, Color.ACCENT)
    }

    // ------------------------------------------------------------------ frame + title block

    private fun frame(p: Page, n: Int, total: Int) {
        p.shapes.addAll(0, SheetFrame.shapes(project, p.title, p.kind, "Blad $n / $total", p.info))
    }

    // ------------------------------------------------------------------ title sheet

    /**
     * Title sheet (titelblad) of one board (main board or sub-board): what it is, where, for whom,
     * by whom (address, BTW, contact), its supply (connection or feeding circuit) and the list of its sheets.
     */
    private fun coverSheet(p: Page, board: Block) {
        val r = project.roots.first { root -> Numbering.boards(root).any { it.id == board.id } }
        val sub = board.id != r.id
        tree = r
        val s = p.shapes
        val cx = (areaL + areaR) / 2
        s += Text(cx, areaT + 40, "EENDRAADSCHEMA", 34f, bold = true, anchor = Anchor.MIDDLE)
        s += Text(cx, areaT + 76, p.title.uppercase(), 20f, bold = true, anchor = Anchor.MIDDLE)
        s += Text(cx, areaT + 98, if (sub) "Onderverdeelbord van ${project.titleOf(r)} — AREI / RGIE" else "Elektrische installatie in een woning — AREI / RGIE",
            11f, anchor = Anchor.MIDDLE, color = Color.MUTED)

        val boxT = areaT + 125; val boxH = 150f; val gap = 16f
        val boxW = (areaR - areaL - 2 * gap) / 3
        fun box(i: Int, title: String, lines: List<String>, first: Boolean = false) {
            val x = areaL + i * (boxW + gap)
            s += Rect(x, boxT, boxW, boxH, 1f)
            s += Text(x + 10, boxT + 16, title, 8.5f, color = Color.MUTED)
            lines.filter { it.isNotBlank() }.take(8).forEachIndexed { k, t ->
                val big = first && k == 0
                s += Text(x + 10, boxT + 38 + k * 15f + if (big || !first) 0f else 4f, t, if (big) 14f else 10.5f, bold = big)
            }
        }
        box(0, "Installatie-adres / Klant", listOf(project.address.ifBlank { "—" }, "", project.client, project.clientAddress), first = false)
        box(1, "Installateur", listOf(
            project.installer.ifBlank { "—" }, "Hoedanigheid: ${project.capacityText}", project.installerAddress,
            project.installerVat.let { if (it.isBlank()) "" else "BTW: $it" },
            project.installerPhone.let { if (it.isBlank()) "" else "Tel: $it" },
            project.installerEmail.let { if (it.isBlank()) "" else "E-mail: $it" },
            project.drawnBy.let { if (it.isBlank()) "" else "Getekend: $it" },
        ), first = true)
        val supply = r.takeIf { it.type == BlockType.AANSLUITING }
        val feeder = if (sub) r.parentOf(board.id) else null
        if (sub) box(2, "Voeding", listOf(
            "Gevoed vanuit ${project.titleOf(r)}",
            feeder?.let { f -> listOf(tags[f.id] ?: "", names[f.id] ?: "").filter { it.isNotBlank() }.joinToString(" ") } ?: "",
            feeder?.let { f -> listOfNotNull(f.polesText, f.ampere?.let { a -> "In = $a A" }).joinToString(" · ") } ?: "",
            feeder?.cableDescription()?.let { "Kabel: $it" } ?: "",
            feeder?.let { "Schema: blad ${feederPage(it)}" } ?: "",
            "Aardingsstelsel: ${project.earthing}",
        )) else box(2, "Aansluiting", listOf(
            supply?.let { listOfNotNull(it.label.ifBlank { null }, it.polesText, it.ampere?.takeIf { a -> a > 0 }?.let { a -> "$a A" }).joinToString(" · ") } ?: "",
            "Spanning en aard van de stroom: ${networkText(supply?.poles ?: 2)}",
            "Aardingsstelsel: ${project.earthing}",
            project.earthResistanceOhm?.let { "Spreidingsweerstand Ra: ${fmt(it)} Ω" } ?: "",
            "Ik max: ${fmt(project.effectiveIkMaxKa)} kA" + if (project.ikMaxKa == null) " (aangenomen)" else "",
            "Zs net: ${fmt(project.networkImpedanceOhm)} Ω",
            project.boardNumber.let { if (it.isBlank()) "" else "Bordnummer: $it" },
        ))

        // contents: the sheets of this board (of the whole supply on the main board), then those common to the project
        val ids = if (sub) setOf(board.id) else Numbering.boards(r).map { it.id }.toSet()
        val own = setOf("Eendraadschema", "Bordaanzicht")
        val list = pages.withIndex().filter { (_, q) ->
            q.coverOf == null && (if (q.kind in own) q.board.id in ids else true)
        }
        var y = boxT + boxH + 34
        s += Text(areaL, y, "Inhoud", 13f, bold = true, underline = true)
        y += 22
        val colW = (areaR - areaL) / 4
        val perCol = ((areaB - y) / 14f).toInt().coerceAtLeast(1)
        legend(p, if (sub) board else r, areaL + (areaR - areaL) / 2 + gap, y - 22, 
            wideFrom = if (list.size <= perCol) areaL + 74f + 5f * (list.maxOfOrNull { (_, q) -> q.kind.length + q.title.length + 3 + if (q.info.isNotBlank() && q.kind != "Eendraadschema") q.info.length + 4 else 0 } ?: 0) else null)
        val shown = if (list.size > 2 * perCol) list.take(2 * perCol - 1) else list
        shown.forEachIndexed { k, (i, q) ->
            val x = areaL + (k / perCol) * colW
            val yy = y + (k % perCol) * 14f
            s += Text(x, yy, "Blad ${i + 1}", 10f, bold = true)
            s += Text(x + 56, yy, (if (q.title == q.kind) q.kind else "${q.kind} — ${q.title}") + if (q.info.isNotBlank() && q.kind != "Eendraadschema") "  (${q.info})" else "", 10f)
        }
        if (shown.size < list.size) s += Text(areaL + colW, y + (perCol - 1) * 14f, "… en ${list.size - shown.size} bladen meer", 10f, color = Color.MUTED)
        p.fixed = s.size
    }

    /** "1N~ 230 V 50 Hz", "3N~ 400 V 50 Hz": the voltage and the kind of current (AREI 3.1.2.1). */
    private fun networkText(poles: Int): String = when { poles >= 4 -> "3N~ 400 V 50 Hz"; poles == 3 -> "3~ 230 V 50 Hz"; else -> "1N~ 230 V 50 Hz" }

    /**
     * Legend of the symbols used on the schema sheets of [board] (AREI 3.1.2.1: a symbol outside tabel 2.23 must be
     * in the legend), drawn from ([x0], [y]) to the right edge of the drawing area; with [wideFrom] it may start there and take
     * three columns.
     */
    private fun legend(p: Page, board: Block, x0: Float, y: Float, wideFrom: Float?) {
        val s = p.shapes
        val title = s.size
        s += Text(x0, y, "Legende (AREI tabel 2.23)", 13f, bold = true, underline = true)
        val used = board.descendants().filter { it.type != BlockType.VERDEELBORD && !it.type.let { t -> t.category == com.simpleelektrocad.core.model.Category.PROTECTION || t == BlockType.AUTOMAAT || t == BlockType.AANSLUITING } }
        val entries = mutableListOf<Pair<Block, String>>()
        val special = mutableListOf<Pair<String, (Float, Float) -> Unit>>()
        for (t in BlockType.entries) {
            val blocks = used.filter { it.type == t }.toList()
            if (blocks.isEmpty()) continue
            if (t == BlockType.OMVORMER) {
                // each kind with its own symbol: DC -> AC and AC <-> DC
                for (two in blocks.map { it.isBidirectional }.distinct()) special += (if (two) "Omvormer AC <-> DC (met batterij)" else "Omvormer DC -> AC") to { lx, ly ->
                    s += Line(lx, ly, lx + 8f, ly); ApplianceSymbols.draw(t, lx + 19f, ly, 22f, s, bidirectional = two) }
                continue
            }
            if (blocks.any { it.smart.isNotEmpty() }) special += "Domotica: ${legendName(t).substringBefore(" met").lowercase()}" to { lx, ly ->
                drawLoad(p, Block(type = t, smart = blocks.first { it.smart.isNotEmpty() }.smart), lx, ly + 4f) }
            if (blocks.all { it.smart.isNotEmpty() }) continue
            entries += Block(type = t) to legendName(t)
            if (t == BlockType.STOPCONTACT && blocks.any { it.splashProof }) entries += Block(type = t, splashProof = true) to "Contactdoos spatwaterdicht / waterdicht (h)"
        }
        // the ways the cables of this board are laid, and on the main board the connection and the earthing
        val own = listOf(board) + board.descendants().filter { it.type == BlockType.AUTOMAAT }
        val methods = own.filter { it.type != BlockType.VERDEELBORD }.map { Standards.InstallMethod.of(it.installMethod) ?: Standards.InstallMethod.DEFAULT }.distinct().sorted()
        val drawn = buildList<Pair<String, (Float, Float) -> Unit>> {
            addAll(special)
            for (c in used.flatMap { it.smart }.distinct().sorted()) add(c.nl.replaceFirstChar { it.uppercase() } to { lx, ly -> PlanLayout.controlSign(c, lx + 18f, ly, s) })
            if (board.type == BlockType.AANSLUITING) {
                add("kWh-teller" to { lx, ly -> PlanLayout.supplySymbol(ObjectKind.METER, lx + 18f, ly, s) })
                add("Aardingsonderbreker" to { lx, ly -> PlanLayout.supplySymbol(ObjectKind.EARTH_SWITCH, lx + 18f, ly, s) })
                add("Aardelektrode" to { lx, ly -> PlanLayout.supplySymbol(ObjectKind.EARTH_ELECTRODE, lx + 18f, ly, s) })
            }
            for (w in methods) add("Leiding ${w.nl}" to { lx, ly ->
                val yy = if (w.onWall) ly - 5f else ly + 5f
                s += Line(lx, yy, lx + 38f, yy)
                layingMarks(p, Mapper.right(lx + 2f, yy), w)
            })
        }
        val texts = listOf(
            "XVB Cca 3G2,5" to "kabel: type, brandklasse, geleiders × mm²",
            "///" to "aantal geleiders van de leiding",
            "1N~230V" to "spanning en aard van de stroom",
            "-F1 · C · 20A" to "automaat: curve en nominale stroom",
            "-FD1 · 30mA" to "differentieel: gevoeligheid IΔn en type",
            "A.3" to "kringletter + puntnummer",
        )
        val rowH = 26f
        val two = (areaR - x0) / 2
        val perCol = ((areaB - y - 22f) / rowH).toInt().coerceAtLeast(1)
        val columns = if (wideFrom != null && entries.size + drawn.size + texts.size > 2 * perCol) 3 else 2
        val colW = if (columns == 3) minOf(two, (areaR - wideFrom!!) / 3) else two
        val x = areaR - columns * colW
        s[title] = (s[title] as Text).copy(x = x)
        var k = 0
        fun pos(): Pair<Float, Float> = (x + (k / perCol) * colW) to (y + 22f + (k % perCol) * rowH)
        for ((b, name) in entries) {
            if (k >= columns * perCol) break
            val (lx, ly) = pos()
            inLegend = true
            drawLoad(p, b, lx, ly - if (b.type == BlockType.DC_OVERSPANNING) 11f else 3f)
            inLegend = false
            s += Text(lx + 74f, ly, name, 8.5f)
            k++
        }
        for ((name, draw) in drawn) {
            if (k >= columns * perCol) break
            val (lx, ly) = pos()
            draw(lx, ly - 3f)
            s += Text(lx + 74f, ly, name, 8.5f)
            k++
        }
        for ((sym, name) in texts) {
            if (k >= columns * perCol) break
            val (lx, ly) = pos()
            s += Text(lx, ly, sym, 8f, bold = true, color = if (sym == "A.3") Color.ACCENT else Color.INK)
            s += Text(lx + 74f, ly, name, 8.5f)
            k++
        }
    }

    private fun legendName(t: BlockType): String = when (t) {
        BlockType.STOPCONTACT -> "Contactdoos met aarding en kinderbescherming"
        BlockType.LICHTPUNT -> "Lichtpunt"
        BlockType.SCHAKELAAR -> "Schakelaar enkelpolig"
        BlockType.TELERUPTOR -> "Impulsschakelaar (teleruptor)"
        BlockType.NOODVERLICHTING -> "Autonome veiligheidsverlichting"
        BlockType.BEWEGINGSMELDER -> "Bewegingssensor"
        BlockType.MODULAIR -> "Modulair toestel (naam ernaast)"
        BlockType.DIVERS -> "Ander toestel (naam ernaast)"
        else -> t.nl
    }

    private fun fmt(v: Double): String = if (v == Math.floor(v)) v.toLong().toString() else "%.2f".format(java.util.Locale.ROOT, v).trimEnd('0').trimEnd('.')

    // ------------------------------------------------------------------ plans and reports

    private class Row(val cells: List<String>, val error: Boolean = false, val bold: Boolean = false)

    private fun extraPages() {
        for ((r, board) in com.simpleelektrocad.core.model.Boards.all(project)) {
            if (com.simpleelektrocad.core.model.BoardViews.devices(board).isEmpty()) continue
            val title = com.simpleelektrocad.core.model.Boards.title(project, r, board)
            val v = BoardViewLayout.layout(project, r, board, title, selected)
            val p = Page(board, title, "Bordaanzicht", "${v.arrangement.rows.size} × ${v.arrangement.rowWidth} mod.")
            p.shapes += v.shapes
            p.hits += v.hits
            pages += p
        }
        for (lvl in project.plan.levels) {
            if (lvl.rooms.isEmpty() && lvl.items.isEmpty()) continue
            val plan = PlanLayout().layout(project, lvl, selected = selected)
            val p = Page(project.root, lvl.name, "Situatieschema", plan.ratio.takeIf { it > 0 }?.let { "Schaal 1:$it" } ?: "")
            p.shapes += plan.shapes
            p.hits += plan.hits
            pages += p
            // the power cables and the wires from the switches to the lights each on their own sheet
            for (layer in listOf(PlanLayer.POWER, PlanLayer.LIGHT)) {
                if (CableRoutes.part(project, lvl, layer).none { it.points.size > 1 }) continue
                val cables = PlanLayout().layout(project, lvl, selected = selected, cables = PlanLayout.CableView(), layer = layer)
                val c = Page(project.root, lvl.name, PlanLayout().kind(PlanLayout.CableView(), layer), cables.ratio.takeIf { it > 0 }?.let { "Schaal 1:$it" } ?: "")
                c.shapes += cables.shapes
                c.hits += cables.hits
                pages += c
            }
        }
        bomPages()
        calcPages()
    }

    private fun bomPages() {
        val lines = Bom.of(project)
        if (lines.isEmpty()) return
        val rows = mutableListOf<Row>()
        for ((group, ls) in lines.groupBy { it.group }) {
            rows += Row(listOf(group.nl, "", "", ""), bold = true)
            ls.forEach { rows += Row(listOf("", it.description, it.qtyText, it.unit)) }
        }
        tablePages(
            "STUKLIJST", "Stuklijst",
            listOf("Groep", "Omschrijving", "Aantal", "Eenh."), listOf(0.17f, 0.65f, 0.09f, 0.09f), rows,
            listOf(
                "Aantallen volgens het eendraadschema; kabellengtes van het kabelplan (+ ${project.plan.cabling.reservePct} % reserve), anders zoals opgegeven per kring.",
                "Modules: automaat 1 per pool (1P = 1 … 4P = 4), differentieel 2P = 2, 3P/4P = 4; reserve volgens het profiel (${project.checks.spareModulesPct} %).",
            ),
        )
    }

    private fun calcPages() {
        val calcs = Calculations.analyze(project)
        if (calcs.isEmpty()) return
        fun f1(v: Double) = String.format(Locale.ROOT, "%.1f", v).replace('.', ',')
        fun f2(v: Double) = String.format(Locale.ROOT, "%.2f", v).replace('.', ',')
        val rows = calcs.map { c ->
            val k = project.findBlock(c.circuitId)
            val problems = listOfNotNull(
                "Ib>In".takeIf { !c.loadOk },
                "In>Iz'".takeIf { !c.deratedOk },
                "ΔU".takeIf { !c.dropOk },
                "Ik,min".takeIf { !c.tripOk },
                "Icn".takeIf { !c.breakingOk },
            )
            Row(
                listOf(
                    listOfNotNull(c.name, k?.circuitName()?.ifBlank { null }).joinToString(" – "),
                    "${c.curve}${c.inA ?: "?"} A ${k?.poles ?: 2}P" + (c.icnKa?.let { " ${f1(it)} kA" } ?: ""),
                    k?.cableDescription() ?: "—",
                    (c.lengthM?.let { f1(it) } ?: "—") + (c.maxLengthM?.let { " / ${kotlin.math.floor(it).toInt()}" } ?: ""),
                    f1(c.ib),
                    (c.iz?.toString() ?: "—") + (c.izCorrected?.let { " / ${f1(it)}" } ?: ""),
                    c.cumulativeDropPct?.let { "${f2(it)} / ${f1(c.dropLimitPct)}" } ?: "—",
                    c.zsOhm?.let { f2(it) } ?: "—",
                    c.ikMinA?.let { "${it.toInt()} ≥ ${c.ikRequiredA?.toInt() ?: "?"}" } ?: "—",
                    c.ikMaxA?.let { "${f1(it / 1000)} / ${c.icnKa?.let { v -> f1(v) } ?: "?"}" } ?: "—",
                    if (problems.isEmpty()) "OK" else problems.joinToString(", "),
                ),
                error = problems.isNotEmpty(),
            )
        }
        val ik = if (project.ikMaxKa != null) "${f1(project.ikMaxKa!!)} kA (opgegeven)" else "${f1(Standards.ASSUMED_IK_MAX_KA)} kA (aangenomen)"
        val earth = when {
            project.earthing != "TT" -> "Net ${project.earthing}"
            project.earthResistanceOhm != null -> "Net TT, Ra = ${f1(project.earthResistanceOhm!!)} Ω"
            else -> "Net TT, Ra niet opgegeven"
        }
        tablePages(
            "BEREKENINGEN", "Berekeningen",
            listOf("Kring", "Beveiliging", "Kabel", "L / max (m)", "Ib (A)", "Iz / Iz' (A)", "ΔU % / max", "Zs (Ω)", "Ik,min ≥ nodig (A)", "Ik,max / Icn (kA)", "Resultaat"),
            listOf(0.22f, 0.10f, 0.095f, 0.075f, 0.045f, 0.075f, 0.08f, 0.045f, 0.095f, 0.09f, 0.08f),
            rows,
            listOf(
                "$earth · Ik,max aansluiting $ik · Znet = ${f2(project.networkImpedanceOhm)} Ω · profiel ${project.checks.name}.",
                "L = kabellengte tot het verste punt; max = langste kabel waarbij ΔU en Ik,min nog kloppen.",
                "ΔU = 2·ρ·L·Ib / (S·U0), driefasig √3·ρ·L·Ib / (S·U); ρ = 0,0225 Ω·mm²/m (koper), cumulatief vanaf de aansluiting.",
                "Zs = Znet + Σ 2·ρ·L/S; Ik,min = 0,95·U0 / Zs ≥ k·In (curve B 5, C 10, D 20). Ik,max = U0 / (U0/Ik,max aansluiting + Σ 2·ρ·L/S van de voedingskabels).",
                "Iz' = Iz(legwijze) · k(temperatuur) · k(groepering), IEC 60364-5-52 — alleen waar de legwijze is opgegeven.",
            ),
        )
    }

    /** A table over as many sheets as needed; [widths] are fractions of the drawing width. */
    private fun tablePages(title: String, kind: String, headers: List<String>, widths: List<Float>, rows: List<Row>, notes: List<String>) {
        val totalW = areaR - areaL
        val colX = widths.runningFold(areaL) { acc, w -> acc + w * totalW }
        val rowH = 15f
        val headH = 20f
        val notesH = notes.size * 12f + 10f
        var page: Page? = null
        var y = 0f
        var top = 0f
        var count = 0
        fun close() {
            val p = page ?: return
            for (x in colX) p.shapes += Line(x, top, x, y, 0.6f)
        }
        fun start() {
            close()
            count++
            val p = Page(project.root, kind, kind)
            p.shapes += Text(areaL + 6, areaT - 14, title + if (count > 1) "  (vervolg $count)" else "", 14f, bold = true, underline = true)
            top = areaT
            p.shapes += Line(areaL, top, areaR, top, 1.2f)
            headers.forEachIndexed { i, h -> p.shapes += Text(colX[i] + 4f, top + 13.5f, h, 8.5f, bold = true) }
            y = top + headH
            p.shapes += Line(areaL, y, areaR, y, 1.2f)
            pages += p
            page = p
        }
        start()
        for (r in rows) {
            if (y + rowH > areaB - notesH) start()
            val p = page!!
            r.cells.forEachIndexed { i, cell ->
                val maxChars = ((colX[i + 1] - colX[i] - 8f) / 4.7f).toInt().coerceAtLeast(3)
                val text = if (cell.length > maxChars) cell.take(maxChars - 1) + "…" else cell
                p.shapes += Text(colX[i] + 4f, y + 10.5f, text, 8.5f, bold = r.bold, color = if (r.error) Color.ERROR else Color.INK)
            }
            y += rowH
            p.shapes += Line(areaL, y, areaR, y, 0.4f)
        }
        close()
        val p = page!!
        notes.forEachIndexed { i, n -> p.shapes += Text(areaL + 4f, areaB - notesH + 14f + i * 12f, n, 8f, color = Color.MUTED) }
    }
}
