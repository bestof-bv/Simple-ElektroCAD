package com.simpleelektrocad.core.model

import com.simpleelektrocad.core.calc.BoardSize
import kotlinx.serialization.Serializable
import kotlin.math.ceil

/**
 * Manual arrangement of the DIN rails of one board (bordaanzicht). Only what the user changed is stored:
 * rows hold block ids and [SPARE] for an empty module. Devices added to the schema later are appended
 * automatically, devices removed from the schema disappear.
 */
@Serializable
data class BoardView(
    val boardId: String,
    val rowWidth: Int = 13,
    val rows: List<List<String>> = emptyList(),
)

object BoardViews {
    const val SPARE = "~"
    val widths = listOf(12, 13, 18, 24)

    /** One position on a rail: a device (null = empty module) and its width in modules. */
    data class Slot(val block: Block?, val modules: Int) {
        val isSpare: Boolean get() = block == null
    }

    data class Arrangement(val boardId: String, val rowWidth: Int, val rows: List<List<Slot>>, val manual: Boolean) {
        val used: Int get() = rows.sumOf { r -> r.filter { !it.isSpare }.sumOf { it.modules } }
        val capacity: Int get() = rows.size * rowWidth
    }

    /** Devices that sit on the rails of [board], in schema order. */
    fun devices(board: Block): List<Block> = BoardSize.devices(board).filter { BoardSize.modules(it) > 0 }
        .flatMap { d -> if (d.type == BlockType.TELERUPTOR && d.count > 1) List(d.count) { d } else listOf(d) }

    fun width(b: Block) = BoardSize.modules(b)

    /**
     * Automatic arrangement: devices in schema order, an RCD with its circuits kept on one rail when the group fits,
     * then enough rails for the reserve of the check profile.
     */
    fun auto(board: Block, rowWidth: Int, reservePct: Int): List<List<String>> {
        val devs = devices(board)
        val rows = mutableListOf(mutableListOf<String>())
        var used = 0
        // size of the group an RCD opens: itself and its devices up to the next RCD
        fun groupSize(i: Int): Int {
            var s = width(devs[i])
            var j = i + 1
            while (j < devs.size && devs[j].type != BlockType.DIFFERENTIEEL && devs[j].type != BlockType.HOOFDSCHAKELAAR) { s += width(devs[j]); j++ }
            return s
        }
        for ((i, d) in devs.withIndex()) {
            val w = width(d).coerceAtMost(rowWidth)
            val opensGroup = d.type == BlockType.DIFFERENTIEEL
            val needsBreak = used + w > rowWidth || (opensGroup && used > 0 && groupSize(i) <= rowWidth && used + groupSize(i) > rowWidth)
            if (needsBreak) { rows += mutableListOf<String>(); used = 0 }
            rows.last() += d.id
            used += w
        }
        val total = devs.sumOf { width(it) }
        val wanted = ceil(total * (100 + reservePct) / 100.0 / rowWidth).toInt()
        while (rows.size < wanted) rows += mutableListOf<String>()
        return rows
    }

    fun stored(project: Project, boardId: String): BoardView? = project.boardViews.firstOrNull { it.boardId == boardId }

    /** The arrangement shown: the stored one brought up to date with the schema, else the automatic one. */
    fun arrangement(project: Project, board: Block): Arrangement {
        val v = stored(project, board.id)
        val width = v?.rowWidth ?: defaultWidth(board)
        val devs = devices(board)
        val byId = devs.associateBy { it.id }
        val ids = if (v == null || v.rows.isEmpty()) auto(board, width, project.checks.spareModulesPct)
        else merge(v.rows, devs, width)
        val rows = flow(ids, width, byId).toMutableList()
        return Arrangement(board.id, width, rows, v != null)
    }

    /** 18 modules for large boards, otherwise 13. */
    private fun defaultWidth(board: Block): Int = if (devices(board).sumOf { width(it) } > 40) 18 else 13

    /** Drops ids no longer in the board, keeps a teleruptor id as often as the board has it, appends new devices. */
    private fun merge(rows: List<List<String>>, devs: List<Block>, width: Int): List<List<String>> {
        val left = devs.groupingBy { it.id }.eachCount().toMutableMap()
        val out = rows.map { r ->
            r.filter { id ->
                if (id == SPARE) true else {
                    val n = left[id] ?: 0
                    if (n > 0) { left[id] = n - 1; true } else false
                }
            }.toMutableList()
        }.toMutableList()
        val missing = mutableListOf<Block>()
        for (d in devs) {
            val n = left[d.id] ?: 0
            if (n > 0) { missing += d; left[d.id] = n - 1 }
        }
        for (d in missing) {
            val w = width(d)
            // into the first rail that still has room
            val target = out.firstOrNull { r -> r.sumOf { id -> devs.firstOrNull { it.id == id }?.let(::width) ?: 1 } + w <= width }
            if (target != null) target += d.id else out += mutableListOf(d.id)
        }
        return out
    }

    /** Turns ids into slots; a rail that is too full wraps its tail onto the next rail. */
    private fun flow(rows: List<List<String>>, width: Int, byId: Map<String, Block>): List<List<Slot>> {
        val out = mutableListOf<List<Slot>>()
        var carry = emptyList<Slot>()
        for (r in rows) {
            val slots = carry + r.map { id -> byId[id]?.let { Slot(it, width(it).coerceAtMost(width)) } ?: Slot(null, 1) }
            var used = 0
            val keep = mutableListOf<Slot>()
            val over = mutableListOf<Slot>()
            for (s in slots) {
                if (over.isEmpty() && used + s.modules <= width) { keep += s; used += s.modules } else over += s
            }
            out += keep
            carry = over
        }
        while (carry.isNotEmpty()) {
            var used = 0
            val keep = carry.takeWhile { s -> (used + s.modules <= width).also { if (it) used += s.modules } }
            out += keep
            carry = carry.drop(keep.size.coerceAtLeast(1))
        }
        return out
    }

    // ------------------------------------------------------------------ edits (all return a new project)

    private fun ids(a: Arrangement): List<MutableList<String>> =
        a.rows.map { r -> r.map { it.block?.id ?: SPARE }.toMutableList() }

    private fun save(project: Project, a: Arrangement, rows: List<List<String>>, width: Int = a.rowWidth): Project {
        val v = BoardView(a.boardId, width, rows.map { it.toList() })
        return project.copy(boardViews = project.boardViews.filter { it.boardId != a.boardId } + v)
    }

    /** Moves the slot at ([row], [index]) one place left/right ([dx]) or onto the rail above/below ([dy]). */
    fun move(project: Project, board: Block, row: Int, index: Int, dx: Int, dy: Int): Project {
        val a = arrangement(project, board)
        val rows = ids(a).toMutableList()
        val r = rows.getOrNull(row) ?: return project
        if (index !in r.indices) return project
        val id = r[index]
        if (dy == 0) {
            val j = index + dx
            if (j in r.indices) { r[index] = r[j]; r[j] = id }
            else if (j < 0 && row > 0) { r.removeAt(index); rows[row - 1] += id }
            else if (j >= r.size && row < rows.size - 1) { r.removeAt(index); rows[row + 1].add(0, id) }
            else return project
        } else {
            val t = row + dy
            if (t < 0) return project
            while (t >= rows.size) rows += mutableListOf<String>()
            r.removeAt(index)
            rows[t].add(index.coerceAtMost(rows[t].size), id)
        }
        return save(project, a, rows)
    }

    /** Puts an empty module before the slot at ([row], [index]) (or at the end of the rail when index = size). */
    fun insertSpare(project: Project, board: Block, row: Int, index: Int): Project {
        val a = arrangement(project, board)
        val rows = ids(a).toMutableList()
        while (row >= rows.size) rows += mutableListOf<String>()
        val r = rows[row]
        r.add(index.coerceIn(0, r.size), SPARE)
        return save(project, a, rows)
    }

    fun removeSpare(project: Project, board: Block, row: Int, index: Int): Project {
        val a = arrangement(project, board)
        val rows = ids(a).toMutableList()
        if (rows.getOrNull(row)?.getOrNull(index) != SPARE) return project
        rows[row].removeAt(index)
        return save(project, a, rows)
    }

    fun addRow(project: Project, board: Block): Project {
        val a = arrangement(project, board)
        return save(project, a, ids(a) + listOf(mutableListOf()))
    }

    /** Removes the last rail when it is empty. */
    fun removeRow(project: Project, board: Block): Project {
        val a = arrangement(project, board)
        val rows = ids(a).toMutableList()
        if (rows.size <= 1 || rows.last().any { it != SPARE }) return project
        rows.removeAt(rows.size - 1)
        return save(project, a, rows)
    }

    /** New rail width: the devices are laid out again automatically for that width. */
    fun setWidth(project: Project, board: Block, width: Int): Project {
        val a = arrangement(project, board)
        return save(project, a, auto(board, width, project.checks.spareModulesPct), width)
    }

    /** Back to the automatic arrangement. */
    fun reset(project: Project, boardId: String): Project = project.copy(boardViews = project.boardViews.filter { it.boardId != boardId })
}
