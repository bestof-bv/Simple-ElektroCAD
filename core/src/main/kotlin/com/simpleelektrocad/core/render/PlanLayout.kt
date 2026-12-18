package com.simpleelektrocad.core.render

import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.model.PlanItem
import com.simpleelektrocad.core.model.PlanLevel
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.ancestorsOf
import com.simpleelektrocad.core.render.Shape.Anchor
import com.simpleelektrocad.core.render.Shape.Circle
import com.simpleelektrocad.core.render.Shape.Color
import com.simpleelektrocad.core.render.Shape.Line
import com.simpleelektrocad.core.render.Shape.Polyline
import com.simpleelektrocad.core.render.Shape.Rect
import com.simpleelektrocad.core.render.Shape.Text
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Situatieschema of one level: the rooms to scale, every placed device with its installation-plan symbol
 * (IEC 60617-11) and its reference in the eendraadschema (circuit letter and number, "A.3"), a legend
 * and a scale bar. The scale is the largest of the usual ones (1:50 … 1:500) at which the level fits.
 */
class PlanLayout {
    /** Result: the shapes of the drawing area and how plan metres map to sheet points. */
    data class Sheet(
        val shapes: List<Shape>,
        val hits: List<HitBox>,
        /** Sheet points per metre. */
        val scale: Float,
        val originX: Float,
        val originY: Float,
        /** e.g. 100 for 1:100. */
        val ratio: Int,
    ) {
        fun toMetres(px: Float, py: Float): Pair<Double, Double> = ((px - originX) / scale).toDouble() to ((py - originY) / scale).toDouble()
        fun toSheet(x: Double, y: Double): Pair<Float, Float> = (originX + x * scale).toFloat() to (originY + y * scale).toFloat()
    }

    companion object {
        /** Usual drawing scales, most detailed first. */
        val ratios = listOf(50, 75, 100, 150, 200, 250, 300, 500)
        private const val PT_PER_M_AT_1_1 = 72f / 0.0254f
        private const val LEGEND_W = 190f

        const val ROOM_PREFIX = "room:"
        const val ITEM_PREFIX = "item:"

        /** Draws the plan symbol of [type] centred at (x, y). */
        fun symbol(type: BlockType, x: Float, y: Float, out: MutableList<Shape>, color: Color = Color.INK) {
            when (type) {
                BlockType.STOPCONTACT -> {
                    // half circle open to the top with the earth bar (socket outlet with protective contact)
                    out += Polyline((0..16).map { i -> val a = PI * i / 16; (x + 7f * cos(a)).toFloat() to (y + 7f * sin(a)).toFloat() - 2f }, 1.3f)
                    out += Line(x - 7f, y - 2f, x + 7f, y - 2f, 1.3f)
                    out += Line(x, y - 2f, x, y - 9f, 1.3f)
                    out += Line(x - 5f, y - 9f, x + 5f, y - 9f, 1.3f)
                }
                BlockType.LICHTPUNT -> {
                    out += Circle(x, y, 7f, width = 1.3f)
                    val d = 4.9f
                    out += Line(x - d, y - d, x + d, y + d, 1.1f)
                    out += Line(x - d, y + d, x + d, y - d, 1.1f)
                }
                BlockType.SCHAKELAAR -> {
                    out += Circle(x, y, 3.5f, filled = true)
                    out += Line(x, y, x + 8f, y - 8f, 1.3f)
                    out += Line(x + 8f, y - 8f, x + 11f, y - 5f, 1.3f)
                }
                BlockType.WISSELSCHAKELAAR -> {
                    out += Circle(x, y, 3.5f, filled = true)
                    out += Line(x, y, x + 8f, y - 8f, 1.3f)
                    out += Line(x + 8f, y - 8f, x + 11f, y - 5f, 1.3f)
                    out += Line(x, y, x - 8f, y + 8f, 1.3f)
                    out += Line(x - 8f, y + 8f, x - 11f, y + 5f, 1.3f)
                }
                BlockType.KRUISSCHAKELAAR -> {
                    out += Circle(x, y, 3.5f, filled = true)
                    for ((dx, dy) in listOf(1f to -1f, -1f to 1f, 1f to 1f, -1f to -1f)) {
                        out += Line(x, y, x + 8f * dx, y + 8f * dy, 1.3f)
                        out += Line(x + 8f * dx, y + 8f * dy, x + 8f * dx + 3f * dy, y + 8f * dy - 3f * dx, 1.3f)
                    }
                }
                BlockType.TELERUPTOR -> {
                    out += Rect(x - 8f, y - 6f, 16f, 12f, 1.3f)
                    out += Line(x - 8f, y + 6f, x + 8f, y - 6f, 1f)
                }
                else -> {
                    out += Rect(x - 10f, y - 6.5f, 20f, 13f, 1.3f)
                    out += Text(x, y + 3f, type.short, 7f, bold = true, anchor = Anchor.MIDDLE, color = color)
                }
            }
        }
    }

    /**
     * @param area drawing area (left, top, right, bottom) in sheet points
     * @param selected highlighted id: a block id (all its items) or an item id / room id with prefix
     * @param itemHitId id used for an item's hit box (a block id on schema sheets, "item:<id>" on the plan screen)
     * @param roomHits add hit boxes "room:<id>" for the rooms
     */
    fun layout(
        project: Project,
        level: PlanLevel,
        area: List<Float> = listOf(SheetFrame.AREA_L, SheetFrame.AREA_T, SheetFrame.AREA_R, SheetFrame.AREA_B),
        selected: String? = null,
        itemHitId: (PlanItem) -> String = { it.blockId },
        roomHits: Boolean = false,
    ): Sheet {
        val (aL, aT, aR, aB) = area
        val shapes = mutableListOf<Shape>()
        val hits = mutableListOf<HitBox>()
        val planR = aR - LEGEND_W - 16f
        val planT = aT + 6f
        val planB = aB - 34f

        // extents of rooms and items, at least 10 × 6 m
        val xs = level.rooms.flatMap { listOf(it.x, it.x + it.w) } + level.items.map { it.x }
        val ys = level.rooms.flatMap { listOf(it.y, it.y + it.h) } + level.items.map { it.y }
        val minX = minOf(0.0, xs.minOrNull() ?: 0.0); val minY = minOf(0.0, ys.minOrNull() ?: 0.0)
        val bw = maxOf(10.0, (xs.maxOrNull() ?: 0.0) - minX) + 1.0
        val bh = maxOf(6.0, (ys.maxOrNull() ?: 0.0) - minY) + 1.0
        val availW = planR - aL; val availH = planB - planT
        val ratio = ratios.firstOrNull { r -> bw * PT_PER_M_AT_1_1 / r <= availW && bh * PT_PER_M_AT_1_1 / r <= availH }
        val scale = if (ratio != null) PT_PER_M_AT_1_1 / ratio else minOf(availW / bw, availH / bh).toFloat()
        val ox = aL + 0.5f * scale - (minX * scale).toFloat()
        val oy = planT + 0.5f * scale - (minY * scale).toFloat()
        fun sx(x: Double) = (ox + x * scale).toFloat()
        fun sy(y: Double) = (oy + y * scale).toFloat()
        fun m(v: Double) = String.format(Locale.ROOT, "%.2f", v).trimEnd('0').trimEnd('.').replace('.', ',')

        shapes += Text(aL + 6, aT - 14, "SITUATIESCHEMA — ${level.name.uppercase()}", 14f, bold = true, underline = true)

        // rooms
        for (r in level.rooms) {
            val x = sx(r.x); val y = sy(r.y); val w = (r.w * scale).toFloat(); val h = (r.h * scale).toFloat()
            val sel = selected == ROOM_PREFIX + r.id
            shapes += Rect(x, y, w, h, 2.4f, if (sel) Color.ACCENT else Color.INK)
            shapes += Text(x + 5f, y + 13f, r.name, 9.5f, bold = true, color = if (sel) Color.ACCENT else Color.INK)
            shapes += Text(x + 5f, y + 24f, "${m(r.w)} × ${m(r.h)} m", 7f, color = Color.MUTED)
            if (roomHits) hits += HitBox(ROOM_PREFIX + r.id, x, y, w, h)
        }
        if (level.rooms.isEmpty()) {
            shapes += Text((aL + planR) / 2, (planT + planB) / 2, "Nog geen kamers — voeg kamers toe", 11f, anchor = Anchor.MIDDLE, color = Color.MUTED)
        }

        // devices with their reference in the schema
        val names = HashMap<String, String>()
        for (root in project.roots) {
            val num = Numbering.compute(root)
            for ((id, n) in num) {
                val board = root.ancestorsOf(id).lastOrNull { it.type == BlockType.VERDEELBORD }
                val prefix = when {
                    board != null -> board.label.ifBlank { "VB" } + " "
                    project.hasSeveralSupplies && root.id != project.root.id -> project.titleOf(root) + " "
                    else -> ""
                }
                names[id] = prefix + n
            }
        }
        val used = LinkedHashMap<BlockType, Int>()
        for (item in level.items) {
            val block = project.findBlock(item.blockId) ?: continue
            used.merge(block.type, 1, Int::plus)
            val x = sx(item.x); val y = sy(item.y)
            val sel = selected != null && (selected == item.blockId || selected == ITEM_PREFIX + item.id)
            symbol(block.type, x, y, shapes)
            names[block.id]?.let { shapes += Text(x + 10f, y + 13f, it, 7.5f, bold = true, color = Color.ACCENT) }
            if (sel) shapes += Rect(x - 13f, y - 13f, 26f, 26f, 1.6f, Color.ACCENT)
            hits += HitBox(itemHitId(item), x - 13f, y - 13f, 26f, 26f)
        }

        // scale bar: 0 – 1 – 5 m (or 0 – 1 m when 5 m does not fit)
        val barY = aB - 14f
        val five = if (5 * scale < planR - aL - 120f) 5 else 1
        shapes += Line(aL + 6f, barY, aL + 6f + five * scale, barY, 1.6f)
        for (i in 0..five) {
            val tx = aL + 6f + i * scale
            shapes += Line(tx, barY - 4f, tx, barY + 4f, 1f)
            if (i == 0 || i == 1 || i == five) shapes += Text(tx, barY - 7f, "$i", 7f, anchor = Anchor.MIDDLE, color = Color.MUTED)
        }
        shapes += Text(aL + 14f + five * scale, barY + 3f, "m" + (ratio?.let { "    Schaal 1:$it (A3)" } ?: ""), 8f, color = Color.MUTED)

        // legend
        val lx = aR - LEGEND_W
        shapes += Rect(lx, aT, LEGEND_W, aB - aT, 1f)
        shapes += Text(lx + 8f, aT + 16f, "LEGENDE", 10f, bold = true)
        var ly = aT + 38f
        for ((type, n) in used) {
            symbol(type, lx + 20f, ly, shapes)
            shapes += Text(lx + 40f, ly + 3.5f, "${type.nl} ($n)", 8.5f)
            ly += 26f
            if (ly > aB - 60f) break
        }
        if (used.isEmpty()) shapes += Text(lx + 8f, ly, "Geen toestellen geplaatst", 8f, color = Color.MUTED)
        shapes += Text(lx + 8f, aB - 26f, "A.3 = kring A, punt 3", 7.5f, color = Color.MUTED)
        shapes += Text(lx + 8f, aB - 14f, "van het eendraadschema", 7.5f, color = Color.MUTED)

        return Sheet(shapes, hits, scale, ox, oy, ratio ?: 0)
    }

    /** A whole sheet for the plan screen: frame, title block and the plan of [level]. */
    fun sheet(project: Project, level: PlanLevel, selected: String?, sheetText: String = "Situatieschema"): Pair<Drawing, Sheet> {
        val plan = layout(project, level, selected = selected, itemHitId = { ITEM_PREFIX + it.id }, roomHits = true)
        val frame = SheetFrame.shapes(project, level.name, "Situatieschema", sheetText, plan.ratio.takeIf { it > 0 }?.let { "Schaal 1:$it" } ?: "")
        return Drawing(SheetFrame.PAGE_W, SheetFrame.PAGE_H, frame + plan.shapes, plan.hits, "Situatieschema · ${level.name}") to plan
    }
}
