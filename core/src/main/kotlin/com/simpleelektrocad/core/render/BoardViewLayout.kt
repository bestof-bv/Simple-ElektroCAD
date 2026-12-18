package com.simpleelektrocad.core.render

import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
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
            local += Rect(SIDE - 14f, railY - 6f, railW + 28f, 12f, 0.8f, Color.MUTED)
            local += Line(SIDE - 14f, railY, SIDE - 4f, railY, 0.6f)
            local += Line(SIDE + railW + 4f, railY, SIDE + railW + 14f, railY, 0.6f)
            local += Text(SIDE - 22f, railY + 3f, "${ri + 1}", 9f, bold = true, anchor = Anchor.END, color = Color.MUTED)
            var x = SIDE
            for ((si, slot) in row.withIndex()) {
                val w = slot.modules * M
                val isSel = (selSlot == ri to si) || (slot.block != null && slot.block.id == selected)
                if (slot.block == null) spare(local, x, bodyT, w) else device(local, slot.block, x, bodyT, w, tags, names, root)
                if (isSel) local += Rect(x - 3f, top - 2f, w + 6f, TAG_H + H + 10f + STRIP_H + 6f, 2.6f, Color.ACCENT)
                val hitId = if (slotHits || slot.block == null) slotId(ri, si) else slot.block.id
                localHits += HitBox(hitId, x, top, w, TAG_H + H + 10f + STRIP_H)
                x += w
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

        legend(shapes, project, a, tags, names, aR - PANEL_W, aT + 6f, aB)
        return Result(shapes, hits, a)
    }

    // ------------------------------------------------------------------ devices

    private fun rating(b: Block): List<String> = when (b.type) {
        BlockType.AUTOMAAT -> listOf("${b.effectiveCurve}${b.ampere ?: ""}", if (b.poles >= 3) "${b.poles}P" else "1P+N")
        BlockType.DIFFERENTIEEL -> listOf("${b.ampere ?: ""}A", "${b.sensitivityMa ?: 300}mA", "type ${b.rcdType ?: "A"}")
        BlockType.HOOFDSCHAKELAAR -> listOf("${b.ampere ?: ""}A", "${b.poles}P")
        BlockType.TELERUPTOR -> listOf("TL")
        BlockType.TRANSFORMATOR -> listOf("TR", "8-12V")
        else -> listOf(b.type.short)
    }

    private fun device(s: MutableList<Shape>, b: Block, x: Float, bodyT: Float, w: Float, tags: Map<String, String>, names: Map<String, String>, root: Block) {
        val cx = x + w / 2
        val tag = tags[b.id] ?: when (b.type) { BlockType.TELERUPTOR -> "-K"; BlockType.TRANSFORMATOR -> "-T"; else -> "" }
        s += Text(cx, bodyT - 7f, tag, if (w < M * 1.5f) 8f else 9f, bold = true, anchor = Anchor.MIDDLE)
        s += Rect(x + 1.5f, bodyT, w - 3f, H, 1.4f)
        // front plate: terminals top and bottom, rating, toggle
        s += Line(x + 1.5f, bodyT + 14f, x + w - 1.5f, bodyT + 14f, 0.5f)
        s += Line(x + 1.5f, bodyT + H - 14f, x + w - 1.5f, bodyT + H - 14f, 0.5f)
        val lines = rating(b)
        s += Text(cx, bodyT + 27f, lines[0], if (w < M * 1.5f) 8.5f else 10f, bold = true, anchor = Anchor.MIDDLE)
        lines.drop(1).forEachIndexed { i, l -> s += Text(cx, bodyT + H - 20f - (lines.size - 2 - i) * 9f, l, 7f, anchor = Anchor.MIDDLE, color = Color.MUTED) }
        val tw = minOf(w * 0.45f, 18f)
        val ty = bodyT + 38f
        s += Rect(cx - tw / 2, ty, tw, 24f, 1f)
        s += Line(cx - tw / 2 + 3f, ty + 7f, cx + tw / 2 - 3f, ty + 7f, 6f)
        if (b.type == BlockType.DIFFERENTIEEL) {
            s += Shape.Circle(x + w - 9f, bodyT + 22f, 4.5f, width = 0.8f)
            s += Text(x + w - 9f, bodyT + 24.5f, "T", 5.5f, anchor = Anchor.MIDDLE)
        }
        // label strip
        val stripT = bodyT + H + 10f
        s += Rect(x + 1.5f, stripT, w - 3f, STRIP_H, 0.6f)
        val text = labelLines(b, names, root)
        val lineGap = 9f
        val n = text.size.coerceAtMost(maxOf(1, ((w - 4f) / lineGap).toInt()))
        val first = cx - (n - 1) * lineGap / 2 + 3f
        val maxChars = ((STRIP_H - 6f) / (7f * 0.55f)).toInt()
        text.take(n).forEachIndexed { i, t ->
            s += Text(first + i * lineGap, stripT + STRIP_H - 4f, t.take(maxChars), 7f, bold = i == 0, rotation = -90f)
        }
    }

    private fun spare(s: MutableList<Shape>, x: Float, bodyT: Float, w: Float) {
        s += Rect(x + 1.5f, bodyT + 8f, w - 3f, H - 16f, 0.8f, Color.MUTED)
        s += Line(x + 4f, bodyT + 12f, x + w - 4f, bodyT + H - 12f, 0.4f)
        s += Text(x + w / 2 + 3f, bodyT + H - 14f, "reserve", 7f, color = Color.MUTED, rotation = -90f)
    }

    /** "B  Keuken" / "SC×8 L×2" for a circuit, the protected group for an RCD. */
    private fun labelLines(b: Block, names: Map<String, String>, root: Block): List<String> = when (b.type) {
        BlockType.AUTOMAAT -> {
            val rooms = b.walk().map { it.room }.filter { it.isNotBlank() }.distinct().joinToString(", ")
            val what = b.walk().filter { it.type.category == com.simpleelektrocad.core.model.Category.CONSUMER }
                .groupBy { it.type }.map { (t, l) -> "${t.short}×${l.sumOf { it.count }}" }.joinToString(" ")
            listOfNotNull("${names[b.id] ?: ""}  ${b.label.ifBlank { rooms }}".trim(), what.ifBlank { null }, b.cableDescription())
        }
        BlockType.DIFFERENTIEEL -> listOfNotNull(b.label.ifBlank { "Differentieel" }, "${b.sensitivityMa ?: 300} mA")
        BlockType.HOOFDSCHAKELAAR -> listOf(b.label.ifBlank { "Hoofdschakelaar" })
        BlockType.TELERUPTOR -> listOf(b.label.ifBlank { "Teleruptor" })
        else -> listOf(b.label.ifBlank { b.type.nl })
    }

    // ------------------------------------------------------------------ legend

    private fun legend(
        s: MutableList<Shape>, project: Project, a: BoardViews.Arrangement,
        tags: Map<String, String>, names: Map<String, String>, x: Float, top: Float, bottom: Float,
    ) {
        val w = PANEL_W
        var y = top + 4f
        s += Text(x, y + 10f, "LEGENDE", 11f, bold = true)
        y += 22f
        val cols = listOf(0f, 46f, 74f, 250f)
        s += Line(x, y, x + w, y, 0.8f)
        listOf("Tag", "Kr.", "Omschrijving", "In").forEachIndexed { i, h -> s += Text(x + cols[i] + 2f, y + 10f, h, 7.5f, bold = true) }
        y += 14f
        s += Line(x, y, x + w, y, 0.6f)
        val devs = a.rows.flatten().mapNotNull { it.block }.distinctBy { it.id }
        val summaryH = 96f
        val maxRows = ((bottom - summaryH - y) / 12f).toInt().coerceAtLeast(1)
        for ((i, b) in devs.withIndex()) {
            if (i == maxRows - 1 && devs.size > maxRows) {
                s += Text(x + 2f, y + 9f, "… nog ${devs.size - i} toestellen", 7.5f, color = Color.MUTED); y += 12f; break
            }
            val desc = when (b.type) {
                BlockType.AUTOMAAT -> b.label.ifBlank { b.walk().map { it.room }.filter { it.isNotBlank() }.distinct().joinToString(", ") }
                    .ifBlank { b.children.joinToString(", ") { it.type.nl.lowercase() } }
                else -> b.label.ifBlank { b.type.nl }
            }
            val rating = when (b.type) {
                BlockType.DIFFERENTIEEL -> "${b.ampere ?: ""}A ${b.sensitivityMa ?: 300}mA"
                BlockType.AUTOMAAT -> "${b.effectiveCurve}${b.ampere ?: ""}"
                else -> b.ampere?.let { "${it}A" } ?: ""
            }
            val cells = listOf(tags[b.id] ?: "", if (b.type == BlockType.AUTOMAAT) names[b.id] ?: "" else "", desc.take(34), rating)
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
        s += Text(x + 8f, y + 58f, if (a.manual) "Indeling handmatig aangepast" else "Indeling automatisch (volgorde van het schema)", 8f, color = Color.MUTED)
        s += Text(x + 8f, y + 72f, "Afmetingen indicatief; controleer met de gekozen kast.", 7.5f, color = Color.MUTED)
    }
}

/** The shape scaled by [k] around the origin, then moved to ([ox], [oy]); text sizes and line widths scale too. */
fun Shape.scaled(k: Float, ox: Float, oy: Float): Shape = when (this) {
    is Shape.Line -> copy(x1 = ox + x1 * k, y1 = oy + y1 * k, x2 = ox + x2 * k, y2 = oy + y2 * k, width = width * k)
    is Shape.Polyline -> copy(points = points.map { (x, y) -> ox + x * k to oy + y * k }, width = width * k)
    is Shape.Circle -> copy(cx = ox + cx * k, cy = oy + cy * k, r = r * k, width = width * k)
    is Shape.Rect -> copy(x = ox + x * k, y = oy + y * k, w = w * k, h = h * k, width = width * k)
    is Shape.Text -> copy(x = ox + x * k, y = oy + y * k, size = size * k)
}
