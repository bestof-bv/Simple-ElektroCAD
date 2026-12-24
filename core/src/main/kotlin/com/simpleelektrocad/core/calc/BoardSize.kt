package com.simpleelektrocad.core.calc

import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Boards
import com.simpleelektrocad.core.model.Project
import kotlin.math.ceil

/**
 * DIN-rail modules (17.5 mm) of a distribution board and a proposed board size.
 * Widths are those of standard modular devices: a breaker takes one module per pole (1P = 1, 2P = 2, 3P = 3, 4P = 4),
 * a compact 1P+N breaker one, a 2P RCD two, a 3P/4P RCD four; any device can be given its own width.
 */
object BoardSize {
    /** Row widths offered by common board ranges (modules per row). */
    val rowWidths = listOf(13, 18)

    /** Width on the rail: the block's own [Block.modules] when given, else the standard width of its type. */
    fun modules(b: Block): Int = b.modules?.coerceIn(1, 36) ?: when (b.type) {
        BlockType.AUTOMAAT -> b.poles.coerceIn(1, 4)
        BlockType.DIFFERENTIEEL -> if (b.poles >= 3) 4 else 2
        BlockType.HOOFDSCHAKELAAR -> b.poles.coerceIn(2, 4)
        BlockType.TELERUPTOR, BlockType.TIJDSCHAKELAAR, BlockType.SCHAKELKLOK -> 1
        BlockType.TRANSFORMATOR -> 2
        BlockType.MODULAIR -> 1
        else -> 0
    }

    /** A rail device whose width the user still has to give. */
    fun sizeUnknown(b: Block): Boolean = b.type == BlockType.MODULAIR && b.modules == null

    /** The devices inside [board] itself: its own tree without the sub-boards it feeds (the feeder breaker counts). */
    fun devices(board: Block): List<Block> {
        val out = mutableListOf<Block>()
        fun go(b: Block) {
            for (c in b.children) {
                if (c.type == BlockType.VERDEELBORD) continue
                out += c
                go(c)
            }
        }
        go(board)
        return out
    }

    data class Result(
        val boardId: String,
        val title: String,
        val modules: Int,
        val withReserve: Int,
        /** Rows needed per offered row width, e.g. 13 -> 3, 18 -> 2. */
        val rows: Map<Int, Int>,
    ) {
        /** e.g. "24 mod. (+20 % = 29) → 3×13 of 2×18" */
        fun text(reservePct: Int): String =
            "$modules mod. (+$reservePct % = $withReserve) → " + rows.entries.joinToString(" of ") { (w, n) -> "$n×$w" }
    }

    fun of(board: Block, title: String, reservePct: Int): Result {
        val m = devices(board).sumOf { modules(it) * if (it.type == BlockType.TELERUPTOR) it.count else 1 }
        val withReserve = ceil(m * (100 + reservePct) / 100.0).toInt()
        val rows = rowWidths.associateWith { w -> maxOf(1, ceil(withReserve / w.toDouble()).toInt()) }
        return Result(board.id, title, m, withReserve, rows)
    }

    /** Every board of the project, main boards first. */
    fun of(project: Project): List<Result> = Boards.all(project).map { (r, b) ->
        of(b, Boards.title(project, r, b), project.checks.spareModulesPct)
    }
}
