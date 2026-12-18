package com.simpleelektrocad.core.calc

import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Boards
import com.simpleelektrocad.core.model.Project
import kotlin.math.ceil

/**
 * DIN-rail modules (17.5 mm) of a distribution board and a proposed board size.
 * Widths are those of common modular devices on the Belgian market: a 1P+N breaker in one module,
 * a 2P RCD in two, three- and four-pole devices one module per pole (a 3P RCD takes four).
 */
object BoardSize {
    /** Row widths offered by common board ranges (modules per row). */
    val rowWidths = listOf(13, 18)

    fun modules(b: Block): Int = when (b.type) {
        BlockType.AUTOMAAT -> when (b.poles) { 3 -> 3; 4 -> 4; else -> 1 }
        BlockType.DIFFERENTIEEL -> if (b.poles >= 3) 4 else 2
        BlockType.HOOFDSCHAKELAAR -> b.poles.coerceIn(2, 4)
        BlockType.TELERUPTOR -> 1
        BlockType.TRANSFORMATOR -> 2
        else -> 0
    }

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
