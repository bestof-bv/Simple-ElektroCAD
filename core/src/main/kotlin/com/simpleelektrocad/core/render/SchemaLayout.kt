package com.simpleelektrocad.core.render

import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.render.Shape.Anchor
import com.simpleelektrocad.core.render.Shape.Circle
import com.simpleelektrocad.core.render.Shape.Color
import com.simpleelektrocad.core.render.Shape.Line
import com.simpleelektrocad.core.render.Shape.Polyline
import com.simpleelektrocad.core.render.Shape.Rect
import com.simpleelektrocad.core.render.Shape.Text
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lays out an eendraadschema in the usual Belgian style: the supply and RCDs at the top,
 * each RCD feeds a horizontal collector bar, every circuit (kring) hangs down vertically
 * from its bar with its consumers drawn in series along the circuit line.
 */
class SchemaLayout(
    private val colW: Float = 150f,
    private val rowH: Float = 62f,
    private val margin: Float = 30f,
    private val busGap: Float = 18f,
) {
    private val shapes = mutableListOf<Shape>()
    private val hits = mutableListOf<HitBox>()
    private var names: Map<String, String> = emptyMap()
    private var highlight: Set<String> = emptySet()
    private var selected: String? = null
    private var maxY = 0f

    /**
     * @param highlight block ids that have errors (drawn in red labels)
     * @param title optional title block text
     */
    fun layout(root: Block, title: String = "", highlight: Set<String> = emptySet(), selected: String? = null): Drawing {
        shapes.clear(); hits.clear(); maxY = 0f
        names = Numbering.compute(root)
        this.highlight = highlight
        this.selected = selected
        val top = margin + if (title.isNotBlank()) 30f else 0f
        if (title.isNotBlank()) shapes += Text(margin, margin + 12f, title, 16f, bold = true)
        val w = measure(root)
        drawNode(root, margin, top)
        val width = margin * 2 + w
        val height = maxY + margin
        return Drawing(width, height, shapes.toList(), hits.toList())
    }

    private fun isDistribution(b: Block) =
        b.type == BlockType.AANSLUITING || b.type == BlockType.HOOFDSCHAKELAAR || b.type == BlockType.DIFFERENTIEEL

    private fun measure(b: Block): Float =
        if (isDistribution(b)) maxOf(colW + 70f, b.children.sumOf { measure(it).toDouble() }.toFloat())
        else colW

    private fun color(b: Block) = if (b.id in highlight) Color.ERROR else Color.INK

    private fun hit(b: Block, x: Float, y: Float, w: Float, h: Float) {
        hits += HitBox(b.id, x, y, w, h)
        if (b.id == selected) shapes += Rect(x + 2, y + 1, w - 4, h - 2, width = 2f, color = Color.ACCENT)
    }

    /** Draws node whose anchor column starts at x; the wire enters at (x+colW/2, y). Returns nothing. */
    private fun drawNode(b: Block, x: Float, y: Float) {
        val cx = x + colW / 2
        if (b.type == BlockType.AUTOMAAT) { drawCircuit(b, x, y); return }
        if (!isDistribution(b)) { drawChain(listOf(b), cx, y, x); return }

        // symbol slot
        when (b.type) {
            BlockType.AANSLUITING -> symMeter(cx, y)
            BlockType.HOOFDSCHAKELAAR -> symSwitchDisconnector(cx, y)
            else -> symRcd(cx, y)
        }
        val tx = cx + 22
        shapes += Text(tx, y + 18, b.displayName(), 10f, bold = true, color = color(b))
        val info = buildList {
            b.ampere?.let { add("${it}A") }
            add(if (b.poles == 4) "4P" else "2P")
            b.sensitivityMa?.let { add("${it}mA") }
            b.rcdType?.let { add("type $it") }
        }.joinToString(" ")
        shapes += Text(tx, y + 31, info, 10f, color = Color.MUTED)
        hit(b, x, y, colW, rowH)

        if (b.children.isEmpty()) { maxY = maxOf(maxY, y + rowH); return }
        val busY = y + rowH + busGap
        shapes += Line(cx, y + rowH, cx, busY)
        var childX = x
        val centers = mutableListOf<Float>()
        for (c in b.children) {
            val w = measure(c)
            centers += childX + colW / 2
            childX += w
        }
        shapes += Line(centers.first(), busY, centers.last(), busY, width = 2.5f)
        shapes += Circle(cx, busY, 2.5f, filled = true)
        childX = x
        for ((i, c) in b.children.withIndex()) {
            val w = measure(c)
            shapes += Line(centers[i], busY, centers[i], busY + busGap)
            drawNode(c, childX, busY + busGap)
            childX += w
        }
    }

    private fun drawCircuit(k: Block, x: Float, y: Float) {
        val cx = x + colW / 2
        symBreaker(cx, y)
        val tx = cx + 20
        val name = names[k.id] ?: "?"
        shapes += Text(cx - 22, y + 36, name, 16f, bold = true, anchor = Anchor.END, color = color(k))
        shapes += Text(tx, y + 22, "${k.ampere ?: "?"}A ${if (k.poles == 4) "4P" else "2P"}", 10f, bold = true, color = color(k))
        k.cableDescription()?.let { shapes += Text(tx, y + 35, it, 10f, color = Color.MUTED) }
        if (k.label.isNotBlank()) shapes += Text(tx, y + 48, k.label, 9f, color = Color.MUTED)
        hit(k, x, y, colW, rowH)
        // flatten consumers in drawing order (switch followed by what it controls)
        val chain = k.children.flatMap { flatten(it) }
        if (chain.isEmpty()) {
            maxY = maxOf(maxY, y + rowH); return
        }
        shapes += Line(cx, y + rowH - 10, cx, y + rowH)
        drawChain(chain, cx, y + rowH, x)
    }

    private fun flatten(b: Block): List<Block> = listOf(b) + b.children.flatMap { flatten(it) }

    private fun drawChain(chain: List<Block>, cx: Float, startY: Float, x: Float) {
        var y = startY
        for ((i, b) in chain.withIndex()) {
            val last = i == chain.lastIndex
            val bottom = symConsumer(b, cx, y)
            if (!last) shapes += Line(cx, bottom, cx, y + rowH)
            val label = names[b.id] ?: ""
            val tx = cx + 22
            shapes += Text(cx - 20, y + 30, label, 9f, anchor = Anchor.END, color = Color.MUTED)
            val title = b.displayName() + if (b.count > 1) " ×${b.count}" else ""
            shapes += Text(tx, y + 24, title, 10f, color = color(b))
            if (b.room.isNotBlank()) shapes += Text(tx, y + 37, b.room, 9f, color = Color.MUTED)
            hit(b, x, y, colW, rowH)
            y += rowH
        }
        maxY = maxOf(maxY, y)
    }

    // ------------------------------------------------------------------ symbols
    // Each symbol receives the slot top y; wire enters at (cx, y).

    private fun symMeter(cx: Float, y: Float) {
        shapes += Line(cx, y, cx, y + 14)
        shapes += Rect(cx - 18, y + 14, 36f, 24f)
        shapes += Text(cx, y + 30, "kWh", 10f, bold = true, anchor = Anchor.MIDDLE)
        shapes += Line(cx, y + 38, cx, y + rowH)
    }

    /** Blade switch; returns nothing. Open contact between y+18 and y+42. */
    private fun blade(cx: Float, y: Float) {
        shapes += Line(cx, y, cx, y + 18)
        shapes += Line(cx, y + 42, cx - 12, y + 20, width = 2f)
        shapes += Line(cx, y + 42, cx, y + rowH)
    }

    private fun symSwitchDisconnector(cx: Float, y: Float) {
        blade(cx, y)
        shapes += Line(cx - 5, y + 18, cx + 5, y + 18, width = 2f)
    }

    private fun symBreaker(cx: Float, y: Float) {
        blade(cx, y)
        // cross on the fixed contact = circuit breaker (automaat)
        shapes += Line(cx - 4, y + 14, cx + 4, y + 22)
        shapes += Line(cx - 4, y + 22, cx + 4, y + 14)
    }

    private fun symRcd(cx: Float, y: Float) {
        blade(cx, y)
        shapes += Line(cx - 5, y + 18, cx + 5, y + 18, width = 2f)
        // toroid around the conductor
        shapes += ellipse(cx, y + 50, 10f, 4f)
        shapes += Line(cx + 10, y + 50, cx + 16, y + 50)
        shapes += Line(cx + 16, y + 50, cx + 16, y + 30)
        shapes += Line(cx + 16, y + 30, cx - 6, y + 30, width = 1f)
    }

    private fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float): Polyline =
        Polyline((0..32).map { i -> val a = 2 * PI * i / 32; (cx + rx * cos(a)).toFloat() to (cy + ry * sin(a)).toFloat() })

    /** Draws a consumer symbol and returns the y where an outgoing wire would start. */
    private fun symConsumer(b: Block, cx: Float, y: Float): Float = when (b.type) {
        BlockType.STOPCONTACT -> {
            val cy = y + 30
            shapes += Line(cx, y, cx, cy - 10)
            // earth bar + half circle opening downwards
            shapes += Line(cx - 12, cy - 10, cx + 12, cy - 10)
            shapes += Line(cx - 12, cy - 4, cx + 12, cy - 4, width = 1f)
            shapes += Polyline((0..16).map { i -> val a = PI * i / 16; (cx + 12 * cos(a)).toFloat() to (cy - 4 + 12 * sin(a)).toFloat() })
            cy + 8
        }
        BlockType.LICHTPUNT -> {
            val cy = y + 28
            shapes += Line(cx, y, cx, cy - 11)
            shapes += Circle(cx, cy, 11f)
            val d = 7.8f
            shapes += Line(cx - d, cy - d, cx + d, cy + d)
            shapes += Line(cx - d, cy + d, cx + d, cy - d)
            cy + 11
        }
        BlockType.SCHAKELAAR -> {
            val cy = y + 30
            shapes += Line(cx, y, cx, cy - 5)
            shapes += Circle(cx, cy, 5f)
            shapes += Line(cx + 3.5f, cy - 3.5f, cx + 14, cy - 14)
            shapes += Line(cx + 14, cy - 14, cx + 18, cy - 10)
            cy + 5
        }
        else -> {
            shapes += Line(cx, y, cx, y + 16)
            shapes += Rect(cx - 17, y + 16, 34f, 24f)
            shapes += Text(cx, y + 32, b.type.short, 10f, bold = true, anchor = Anchor.MIDDLE)
            y + 40
        }
    }
}
