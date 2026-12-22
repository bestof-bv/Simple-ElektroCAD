package com.simpleelektrocad.core.render

import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.render.Shape.Anchor
import com.simpleelektrocad.core.render.Shape.Circle
import com.simpleelektrocad.core.render.Shape.Line
import com.simpleelektrocad.core.render.Shape.Rect
import com.simpleelektrocad.core.render.Shape.Text

/**
 * A small icon for every block type, for lists and menus of the interface: the plan symbol for sockets, lights and
 * switches, the pictogram for appliances and a simple single-line symbol for the devices of the board.
 * The icon fills a square of [SIZE] units with its centre at (SIZE / 2, SIZE / 2).
 */
object TypeIcons {
    const val SIZE = 28f

    private val cache = HashMap<BlockType, Drawing>()

    fun drawing(type: BlockType): Drawing = synchronized(cache) {
        cache.getOrPut(type) { Drawing(SIZE, SIZE, shapes(type), emptyList()) }
    }

    fun shapes(type: BlockType): List<Shape> {
        val out = mutableListOf<Shape>()
        val c = SIZE / 2
        when (type) {
            in PlanLayout.pointSymbols -> {
                // the plan symbols (AREI tabel 2.23) are about 22 units wide around their point
                when (type) {
                    BlockType.STOPCONTACT -> PlanLayout.symbol(type, c, c + 2f, out)
                    BlockType.SCHAKELAAR, BlockType.DIMMER -> PlanLayout.symbol(type, c - 4f, c + 4f, out)
                    BlockType.WANDLICHTPUNT -> PlanLayout.symbol(type, c, c + 2f, out)
                    else -> PlanLayout.symbol(type, c, c, out)
                }
            }
            BlockType.AUTOMAAT -> {
                // breaker: lead, blade and the cross of the overcurrent release
                out += Line(c, 3f, c, 9f, 1.5f)
                out += Line(c, 9f, c + 7f, 19f, 1.5f)
                out += Line(c, 19f, c, 25f, 1.5f)
                out += Line(c - 3f, 6f, c + 3f, 12f, 1.3f)
                out += Line(c - 3f, 12f, c + 3f, 6f, 1.3f)
            }
            BlockType.DIFFERENTIEEL -> {
                out += Line(c - 4f, 3f, c - 4f, 9f, 1.5f)
                out += Line(c - 4f, 9f, c + 3f, 19f, 1.5f)
                out += Line(c - 4f, 19f, c - 4f, 25f, 1.5f)
                // the sensing ring with Δ
                out += Circle(c + 6f, 21f, 4f, width = 1.2f)
                out += Text(c + 6f, 12f, "Δ", 9f, bold = true, anchor = Anchor.MIDDLE)
            }
            BlockType.HOOFDSCHAKELAAR -> {
                out += Line(c, 3f, c, 9f, 1.5f)
                out += Line(c, 9f, c + 7f, 19f, 1.5f)
                out += Line(c, 19f, c, 25f, 1.5f)
                out += Line(c - 4f, 9f, c + 4f, 9f, 1.5f)
            }
            BlockType.AANSLUITING -> {
                // meter: box with kWh
                out += Rect(3f, 7f, SIZE - 6f, SIZE - 14f, 1.4f)
                out += Text(c, c + 3f, "kWh", 8f, bold = true, anchor = Anchor.MIDDLE)
            }
            BlockType.VERDEELBORD -> out += Rect(4f, 9f, SIZE - 8f, SIZE - 18f, 1.8f)
            BlockType.TRANSFORMATOR -> {
                out += Circle(c, c - 4f, 6f, width = 1.4f)
                out += Circle(c, c + 4f, 6f, width = 1.4f)
            }
            else -> if (ApplianceSymbols.has(type)) ApplianceSymbols.draw(type, c, c, 24f, out) else {
                // a box with the short code: modular devices, other loads
                out += Rect(3f, 7f, SIZE - 6f, SIZE - 14f, 1.4f)
                out += Text(c, c + 3f, type.short, 8f, bold = true, anchor = Anchor.MIDDLE)
            }
        }
        return out
    }
}
