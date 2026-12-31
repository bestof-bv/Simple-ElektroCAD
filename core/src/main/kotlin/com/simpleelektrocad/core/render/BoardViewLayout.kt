package com.simpleelektrocad.core.render

import com.simpleelektrocad.core.calc.BoardSize
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.circuitName
import com.simpleelektrocad.core.model.BoardViews
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.walk
import com.simpleelektrocad.core.render.Shape.Anchor
import com.simpleelektrocad.core.render.Shape.Color
import com.simpleelektrocad.core.render.Shape.Line
import com.simpleelektrocad.core.render.Shape.Rect
import com.simpleelektrocad.core.render.Shape.Text

/**
 * Front view of a distribution board (bordaanzicht): DIN rails with every modular device at its real width
 * (1 module = 17,5 mm), the device tag and rating, a label strip with the circuit under each device, free
 * modules as blanking covers, and a legend with the occupancy of the board.
 */
object BoardViewLayout {
    const val SLOT_PREFIX = "slot:"

    private const val M = 36f          // one module in drawing units before scaling
    private const val H = 104f         // device height
    private const val TAG_H = 22f      // room for the tag above a device
    private const val STRIP_H = 70f    // label strip below a device
    private const val PITCH = TAG_H + H + 10f + STRIP_H + 26f
    private const val SIDE = 40f       // enclosure margin left/right of the rails
    private const val PANEL_W = 330f

    fun slotId(row: Int, index: Int) = "$SLOT_PREFIX$row:$index"

    /** (row, index) of a slot hit id, or null. */
    fun parseSlot(id: String?): Pair<Int, Int>? {
        if (id == null || !id.startsWith(SLOT_PREFIX)) return null
        val p = id.removePrefix(SLOT_PREFIX).split(':')
        return p.getOrNull(0)?.toIntOrNull()?.let { r -> p.getOrNull(1)?.toIntOrNull()?.let { r to it } }
    }

    /** A complete A3 sheet of one board (app screen). */
    fun sheet(project: Project, root: Block, board: Block, title: String, selected: String?): Pair<Drawing, Result> {
        val r = layout(project, root, board, title, selected, slotHits = true)
        val frame = SheetFrame.shapes(project, title, "Bordaanzicht", "", "${r.arrangement.rows.size} × ${r.arrangement.rowWidth} mod.")
        return Drawing(SheetFrame.PAGE_W, SheetFrame.PAGE_H, frame + r.shapes, r.hits, "Bordaanzicht · $title") to r
    }

    data class Result(val shapes: List<Shape>, val hits: List<HitBox>, val arrangement: BoardViews.Arrangement)

    /**
     * @param slotHits hit boxes per position ("slot:row:index", also for free space) instead of block ids
     * @param selected a block id or a slot id to highlight
     */
    fun layout(
        project: Project, root: Block, board: Block, title: String,
        selected: String? = null, slotHits: Boolean = false,
        area: List<Float> = listOf(SheetFrame.AREA_L, SheetFrame.AREA_T, SheetFrame.AREA_R, SheetFrame.AREA_B),
    ): Result {
        val (aL, aT, aR, aB) = area
        val a = BoardViews.arrangement(project, board)
        val names = Numbering.compute(root)
        val tags = Numbering.tags(root)
        val selSlot = parseSlot(selected)
        val busbars = if (a.busbar) BoardViews.busbars(a, root).groupBy { it.row } else emptyMap()

        // ---- drawing in local units, scaled into the space left of the legend afterwards
        val local = mutableListOf<Shape>()
        val localHits = mutableListOf<HitBox>()
        val railW = a.rowWidth * M
        val encW = railW + 2 * SIDE
        val encH = a.rows.size.coerceAtLeast(1) * PITCH + 30f
        local += Rect(0f, 0f, encW, encH, 2.2f)
        local += Rect(8f, 8f, encW - 16f, encH - 16f, 0.6f, Color.MUTED)

        for ((ri, row) in a.rows.withIndex()) {
            val top = 18f + ri * PITCH
            val bodyT = top + TAG_H
            val railY = bodyT + H / 2
            // DIN rail behind the devices, with its fixing slots
            val beyond = a.rowCount != null && ri >= a.rowCount
            local += Rect(SIDE - 14f, railY - 6f, railW + 28f, 12f, 0.8f, if (beyond) Color.ERROR else Color.MUTED)
            if (beyond) local += Text(SIDE + railW + 18f, railY - 10f, "past niet", 8f, bold = true, color = Color.ERROR)
            local += Line(SIDE - 14f, railY, SIDE - 4f, railY, 0.6f)
            local += Line(SIDE + railW + 4f, railY, SIDE + railW + 14f, railY, 0.6f)
            local += Text(SIDE - 22f, railY + 3f, "${ri + 1}", 9f, bold = true, anchor = Anchor.END, color = Color.MUTED)
            var x = SIDE
            val slotX = mutableListOf<Float>()
            for ((si, slot) in row.withIndex()) {
                slotX += x
                val w = slot.modules * M
                val isSel = (selSlot == ri to si) || (slot.block != null && slot.block.id == selected)
                if (slot.block == null) spare(local, x, bodyT, w) else device(local, slot.block, x, bodyT, w, tags, names, root)
                if (isSel) local += Rect(x - 3f, top - 2f, w + 6f, TAG_H + H + 10f + STRIP_H + 6f, 2.6f, Color.ACCENT)
                val hitId = if (slotHits || slot.block == null) slotId(ri, si) else slot.block.id
                localHits += HitBox(hitId, x, top, w, TAG_H + H + 10f + STRIP_H)
                x += w
            }
            // comb busbars over the breakers of one RCD, a tooth into every breaker
            for (bb in busbars[ri].orEmpty()) {
                val x0 = slotX[bb.from] + 3f
                val x1 = slotX[bb.to] + row[bb.to].modules * M - 3f
                local += Rect(x0, bodyT + 2.5f, x1 - x0, 5f, 1.3f, Color.ACCENT)
                for (i in bb.from..bb.to) {
                    val sw = row[i].modules * M
                    val n = row[i].modules
                    for (m in 0 until n) {
                        val tx = slotX[i] + (m + 0.5f) * sw / n
                        local += Line(tx, bodyT + 7.5f, tx, bodyT + 12.5f, 1.2f)
                    }
                }
            }
            // free modules at the end of the rail: one blanking cover
            val free = SIDE + railW - x
            if (free > 1f) {
                local += Rect(x + 1f, bodyT + 8f, free - 2f, H - 16f, 0.6f, Color.MUTED)
                if (free >= 2 * M) local += Text(x + free / 2, railY + 3f, "${(free / M).toInt()} mod. vrij", 8f, anchor = Anchor.MIDDLE, color = Color.MUTED)
                if (selSlot == ri to row.size) local += Rect(x - 1f, top - 2f, free + 2f, TAG_H + H + 10f + STRIP_H + 6f, 2.6f, Color.ACCENT)
                localHits += HitBox(slotId(ri, row.size), x, top, free, TAG_H + H + 10f + STRIP_H)
            }
        }

        // ---- scale into the drawing area
        val shapes = mutableListOf<Shape>()
        shapes += Text(aL + 6, aT - 14, "BORDAANZICHT — ${title.uppercase()}", 14f, bold = true, underline = true)
        val availW = aR - aL - PANEL_W - 30f
        val availH = aB - aT - 20f
        val k = minOf(1.1f, availW / encW, availH / encH)
        val ox = aL + (availW - encW * k) / 2
        val oy = aT + 6f + (availH - encH * k) / 2
        shapes += local.map { it.scaled(k, ox, oy) }
        val hits = localHits.map { HitBox(it.blockId, ox + it.x * k, oy + it.y * k, it.w * k, it.h * k) }
        shapes += Text(ox + encW * k / 2, oy + encH * k + 16f, "1 module = 17,5 mm · ${a.rows.size} rail(s) × ${a.rowWidth} modules", 8f, anchor = Anchor.MIDDLE, color = Color.MUTED)

        legend(shapes, project, a, root, tags, names, aR - PANEL_W, aT + 6f, aB)
        return Result(shapes, hits, a)
    }

    // ------------------------------------------------------------------ devices

    private fun rating(b: Block): List<String> = when (b.type) {
        BlockType.AUTOMAAT -> listOf("${b.effectiveCurve}${b.ampere ?: ""}", b.polesText)
        BlockType.DIFFERENTIEEL -> listOf("${b.ampere ?: ""}A", "${b.sensitivityMa ?: 300}mA", "type ${b.rcdType ?: "A"}")
        BlockType.HOOFDSCHAKELAAR -> listOf("${b.ampere ?: ""}A", b.polesText)
        BlockType.TELERUPTOR -> listOf("TL")
        BlockType.TRANSFORMATOR -> listOf("230V", "8-12V")
        else -> listOf(b.label.ifBlank { b.type.short })
    }

    /** Toggle of a breaker / RCD: a slot with the lever up (on). */
    private fun toggle(s: MutableList<Shape>, cx: Float, ty: Float, w: Float) {
        val tw = minOf(w * 0.45f, 18f)
        s += Rect(cx - tw / 2, ty, tw, 24f, 1f)
        s += Line(cx - tw / 2 + 3f, ty + 7f, cx + tw / 2 - 3f, ty + 7f, 6f)
    }

    private fun device(s: MutableList<Shape>, b: Block, x: Float, bodyT: Float, w: Float, tags: Map<String, String>, names: Map<String, String>, root: Block) {
        val cx = x + w / 2
        val narrow = w < M * 1.5f
        val tag = tags[b.id] ?: when (b.type) { BlockType.TELERUPTOR, BlockType.TIJDSCHAKELAAR, BlockType.SCHAKELKLOK, BlockType.MODULAIR -> "-K"; BlockType.TRANSFORMATOR -> "-T"; else -> "" }
        s += Text(cx, bodyT - 7f, tag, if (narrow) 8f else 9f, bold = true, anchor = Anchor.MIDDLE)
        val unknown = BoardSize.sizeUnknown(b)
        s += Rect(x + 1.5f, bodyT, w - 3f, H, if (unknown) 2f else 1.4f, if (unknown) Color.ERROR else Color.INK)
        // front plate: terminals top and bottom
        s += Line(x + 1.5f, bodyT + 14f, x + w - 1.5f, bodyT + 14f, 0.5f)
        s += Line(x + 1.5f, bodyT + H - 14f, x + w - 1.5f, bodyT + H - 14f, 0.5f)
        val lines = rating(b)
        fun head(t: String) { s += Text(cx, bodyT + 27f, t, if (narrow) 8.5f else 10f, bold = true, anchor = Anchor.MIDDLE) }
        fun foot(l: List<String>) = l.forEachIndexed { i, t -> s += Text(cx, bodyT + H - 20f - (l.size - 1 - i) * 9f, t, 7f, anchor = Anchor.MIDDLE, color = Color.MUTED) }
        when (b.type) {
            BlockType.AUTOMAAT -> {
                head(lines[0]); toggle(s, cx, bodyT + 38f, w); foot(lines.drop(1))
            }
            BlockType.DIFFERENTIEEL -> {
                head(lines[0]); toggle(s, cx, bodyT + 36f, w)
                // test button and the residual-current mark (Δ)
                s += Shape.Circle(x + w - 9f, bodyT + 22f, 4.5f, width = 0.8f)
                s += Text(x + w - 9f, bodyT + 24.5f, "T", 5.5f, anchor = Anchor.MIDDLE)
                s += Shape.Polyline(listOf(x + 7f to bodyT + 71f, x + 12f to bodyT + 62f, x + 17f to bodyT + 71f, x + 7f to bodyT + 71f), 0.9f)
                foot(lines.drop(1))
            }
            BlockType.HOOFDSCHAKELAAR -> {
                head(lines[0])
                // wide red lever with the 0 / I marks
                val lw = minOf(w * 0.7f, 40f)
                s += Rect(cx - lw / 2, bodyT + 40f, lw, 22f, 1.2f)
                s += Rect(cx - lw / 2 + 3f, bodyT + 43f, lw - 6f, 8f, 3f, Color.ERROR)
                s += Text(cx - lw / 2 - 4f, bodyT + 47f, "I", 7f, bold = true, anchor = Anchor.END)
                s += Text(cx - lw / 2 - 4f, bodyT + 61f, "0", 7f, bold = true, anchor = Anchor.END)
                foot(lines.drop(1))
            }
            BlockType.TELERUPTOR -> {
                // relay: coil (box with a diagonal) and its terminals A1 / A2
                s += Text(x + 5f, bodyT + 11f, "A1", 5.5f, color = Color.MUTED)
                s += Text(x + w - 5f, bodyT + 11f, "A2", 5.5f, anchor = Anchor.END, color = Color.MUTED)
                val cw = minOf(w * 0.6f, 20f)
                s += Rect(cx - cw / 2, bodyT + 30f, cw, 26f, 1.2f)
                s += Line(cx - cw / 2, bodyT + 56f, cx + cw / 2, bodyT + 30f, 1f)
                s += Rect(cx - 3f, bodyT + 62f, 6f, 10f, 0.9f)
                foot(lines)
            }
            BlockType.TRANSFORMATOR -> {
                s += Text(cx, bodyT + 25f, lines[0], 7f, anchor = Anchor.MIDDLE, color = Color.MUTED)
                val r = minOf(w * 0.22f, 12f)
                s += Shape.Circle(cx, bodyT + 44f - r * 0.45f, r, width = 1.2f)
                s += Shape.Circle(cx, bodyT + 44f + r * 0.95f, r, width = 1.2f)
                foot(lines.drop(1))
            }
            else -> {
                // any other modular device: its name, and the width when it still has to be given
                s += Text(cx, bodyT + 46f, lines[0].take(if (narrow) 4 else 10), if (narrow) 7.5f else 9f, bold = true, anchor = Anchor.MIDDLE)
                s += Rect(cx - 5f, bodyT + 58f, 10f, 6f, 0.8f)
                foot(listOf(if (unknown) "? mod." else "${b.modules ?: 1} mod."))
                if (unknown) s += Text(cx, bodyT + 34f, "?", 14f, bold = true, anchor = Anchor.MIDDLE, color = Color.ERROR)
            }
        }
        // label strip
        val stripT = bodyT + H + 10f
        s += Rect(x + 1.5f, stripT, w - 3f, STRIP_H, 0.6f)
        val text = labelLines(b, names, root)
        val named = if (b.type == BlockType.AUTOMAAT) circuitLines(b, names).size else 1
        val lineGap = 9f
        val n = text.size.coerceAtMost(maxOf(1, ((w - 4f) / lineGap).toInt()))
        val first = cx - (n - 1) * lineGap / 2 + 3f
        val maxChars = ((STRIP_H - 6f) / (7f * 0.55f)).toInt()
        text.take(n).forEachIndexed { i, t ->
            s += Text(first + i * lineGap, stripT + STRIP_H - 4f, t.take(maxChars), 7f, bold = i < named, rotation = -90f)
        }
    }

    private fun spare(s: MutableList<Shape>, x: Float, bodyT: Float, w: Float) {
        s += Rect(x + 1.5f, bodyT + 8f, w - 3f, H - 16f, 0.8f, Color.MUTED)
        s += Line(x + 4f, bodyT + 12f, x + w - 4f, bodyT + H - 12f, 0.4f)
        s += Text(x + w / 2 + 3f, bodyT + H - 14f, "reserve", 7f, color = Color.MUTED, rotation = -90f)
    }

    /** Letter and name of a circuit, wrapped to the label strip. */
    private fun circuitLines(b: Block, names: Map<String, String>): List<String> = PlanLayout.wrap("${names[b.id] ?: ""}  ${b.circuitName()}".trim(), STRIP_H - 4f, 7f)

    /** "B  Stopcontacten keuken" / "SC×8 L×2" for a circuit, the protected group for an RCD. */
    private fun labelLines(b: Block, names: Map<String, String>, root: Block): List<String> = when (b.type) {
        BlockType.AUTOMAAT -> {
            val what = b.walk().filter { it.type.category == com.simpleelektrocad.core.model.Category.CONSUMER }
                .groupBy { it.type }.map { (t, l) -> "${t.short}×${l.sumOf { it.count }}" }.joinToString(" ")
            circuitLines(b, names) + listOfNotNull(what.ifBlank { null }, b.cableDescription())
        }
        BlockType.DIFFERENTIEEL -> listOfNotNull(b.label.ifBlank { "Differentieel" }, "${b.sensitivityMa ?: 300} mA")
        BlockType.HOOFDSCHAKELAAR -> listOf(b.label.ifBlank { "Hoofdschakelaar" })
        BlockType.TELERUPTOR -> listOf(b.label.ifBlank { "Teleruptor" })
        else -> listOf(b.label.ifBlank { b.type.nl })
    }

    // ------------------------------------------------------------------ legend

    private fun legend(
        s: MutableList<Shape>, project: Project, a: BoardViews.Arrangement, root: Block,
        tags: Map<String, String>, names: Map<String, String>, x: Float, top: Float, bottom: Float,
    ) {
        val w = PANEL_W
        var y = top + 4f
        s += Text(x, y + 10f, "LEGENDE", 11f, bold = true)
        y += 22f
        val cols = listOf(0f, 26f, 250f)
        s += Line(x, y, x + w, y, 0.8f)
        listOf("Kr.", "Toestel – omschrijving", "In").forEachIndexed { i, h -> s += Text(x + cols[i] + 2f, y + 10f, h, 7.5f, bold = true) }
        y += 14f
        s += Line(x, y, x + w, y, 0.6f)
        val devs = a.rows.flatten().mapNotNull { it.block }.distinctBy { it.id }
        val summaryH = 138f
        val maxRows = ((bottom - summaryH - y) / 12f).toInt().coerceAtLeast(1)
        for ((i, b) in devs.withIndex()) {
            if (i == maxRows - 1 && devs.size > maxRows) {
                s += Text(x + 2f, y + 9f, "… nog ${devs.size - i} toestellen", 7.5f, color = Color.MUTED); y += 12f; break
            }
            val desc = when (b.type) {
                BlockType.AUTOMAAT -> b.circuitName()
                else -> b.label.ifBlank { b.type.nl }
            }
            val rating = when (b.type) {
                BlockType.DIFFERENTIEEL -> "${b.ampere ?: ""}A ${b.sensitivityMa ?: 300}mA"
                BlockType.AUTOMAAT -> "${b.effectiveCurve}${b.ampere ?: ""} ${b.polesText}"
                else -> b.ampere?.let { "${it}A" } ?: ""
            }
            val named = listOfNotNull(tags[b.id], desc.ifBlank { null }).joinToString(" – ")
            val cells = listOf(if (b.type == BlockType.AUTOMAAT) names[b.id] ?: "" else "", with(PlanLayout) { named.fit(220f, 7.5f) }, rating)
            cells.forEachIndexed { ci, c -> s += Text(x + cols[ci] + 2f, y + 9f, c, 7.5f) }
            y += 12f
            s += Line(x, y, x + w, y, 0.3f)
        }

        // occupancy
        y = maxOf(y + 14f, bottom - summaryH + 8f)
        val free = a.capacity - a.used
        val reserve = project.checks.spareModulesPct
        val freePct = if (a.capacity > 0) free * 100 / a.capacity else 0
        val wanted = (a.used * reserve + 99) / 100
        s += Rect(x, y, w, summaryH - 14f, 0.8f)
        s += Text(x + 8f, y + 16f, "Rails: ${a.rows.size} × ${a.rowWidth} modules = ${a.capacity} mod.", 8.5f)
        s += Text(x + 8f, y + 30f, "Bezet: ${a.used} mod. · vrij: $free mod. ($freePct %)", 8.5f)
        s += Text(
            x + 8f, y + 44f, "Reserve volgens profiel: $reserve % = $wanted mod." + if (free < wanted) " — te weinig!" else " — OK", 8.5f,
            color = if (free < wanted) Color.ERROR else Color.INK, bold = free < wanted,
        )
        val kast = when {
            a.custom -> "Kast: vrije maat ${a.rowCount?.let { "$it × " } ?: ""}${a.rowWidth} modules"
            a.enclosure == null -> "Kast: geen Hager-kast gevonden voor deze maat"
            a.suggested -> "Voorstel kast: ${a.enclosure.name}"
            else -> "Kast: ${a.enclosure.name}"
        }
        s += Text(x + 8f, y + 58f, kast, 8.5f, bold = !a.suggested)
        var ly = y + 72f
        if (a.overflowRows > 0) {
            s += Text(x + 8f, ly, "Past niet: ${a.overflowRows} rail(s) te veel voor deze kast!", 8.5f, bold = true, color = Color.ERROR); ly += 14f
        }
        val unknown = a.unknownSize
        if (unknown.isNotEmpty()) {
            s += Text(x + 8f, ly, "Breedte onbekend: ${unknown.joinToString(", ") { it.label.ifBlank { it.type.nl } }.take(44)}", 8f, color = Color.ERROR); ly += 14f
        }
        if (a.busbar) {
            val n = BoardViews.busbars(a, root).size
            if (n > 0) { s += Text(x + 8f, ly, "Kamrails: $n (per differentieel en rail)", 8f); ly += 14f }
        }
        s += Text(x + 8f, ly, if (a.manual) "Indeling handmatig aangepast" else "Indeling automatisch (volgorde van het schema)", 8f, color = Color.MUTED)
        s += Text(x + 8f, ly + 13f, "Afmetingen indicatief; controleer met de gekozen kast.", 7.5f, color = Color.MUTED)
    }
}

/** The shape scaled by [k] around the origin, then moved to ([ox], [oy]); text sizes and line widths scale too. */
fun Shape.scaled(k: Float, ox: Float, oy: Float): Shape = when (this) {
    is Shape.Line -> copy(x1 = ox + x1 * k, y1 = oy + y1 * k, x2 = ox + x2 * k, y2 = oy + y2 * k, width = width * k)
    is Shape.Polyline -> copy(points = points.map { (x, y) -> ox + x * k to oy + y * k }, width = width * k)
    is Shape.Circle -> copy(cx = ox + cx * k, cy = oy + cy * k, r = r * k, width = width * k)
    is Shape.Rect -> copy(x = ox + x * k, y = oy + y * k, w = w * k, h = h * k, width = width * k)
    is Shape.Text -> copy(x = ox + x * k, y = oy + y * k, size = size * k)
    is Shape.Underlay -> copy(cx = ox + cx * k, cy = oy + cy * k, scale = scale * k, clip = listOf(ox + clip[0] * k, oy + clip[1] * k, ox + clip[2] * k, oy + clip[3] * k))
}
