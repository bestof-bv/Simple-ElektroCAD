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
    /** Chosen enclosure: an [Enclosures] id, [Enclosures.CUSTOM] for a free size, null = suggested automatically. */
    val enclosure: String? = null,
    /** Number of rails of the enclosure (fixed for a chosen enclosure); null = as many as needed. */
    val rowCount: Int? = null,
    /** Draw comb busbars (kamrail) over the breakers fed by the same RCD. */
    val busbar: Boolean = true,
)

object BoardViews {
    const val SPARE = "~"

    /** One position on a rail: a device (null = empty module) and its width in modules. */
    data class Slot(val block: Block?, val modules: Int) {
        val isSpare: Boolean get() = block == null
    }

    /**
     * @param enclosure the chosen enclosure, or the suggested one when [suggested]
     * @param rowCount rails of a chosen enclosure / free size; null = as many as needed
     */
    data class Arrangement(
        val boardId: String, val rowWidth: Int, val rows: List<List<Slot>>, val manual: Boolean,
        val enclosure: Enclosures.Enclosure? = null, val suggested: Boolean = true, val custom: Boolean = false,
        val rowCount: Int? = null, val busbar: Boolean = true,
    ) {
        val used: Int get() = rows.sumOf { r -> r.filter { !it.isSpare }.sumOf { it.modules } }
        val capacity: Int get() = rows.size * rowWidth
        /** Rails needed beyond those of the chosen enclosure (> 0: the devices do not fit). */
        val overflowRows: Int get() = rowCount?.let { maxOf(0, rows.size - it) } ?: 0
        val unknownSize: List<Block> get() = rows.flatten().mapNotNull { it.block }.filter { BoardSize.sizeUnknown(it) }.distinctBy { it.id }
    }

    /** A comb busbar over consecutive breakers of one rail fed by the same RCD: slot indexes [from]..[to]. */
    data class Busbar(val row: Int, val from: Int, val to: Int, val poles: Int, val modules: Int, val type: String = "${poles}P")

    /** Devices that sit on the rails of [board], in schema order. */
    fun devices(board: Block): List<Block> = BoardSize.devices(board).filter { BoardSize.modules(it) > 0 }
        .flatMap { d -> if (d.type == BlockType.TELERUPTOR && d.count > 1) List(d.count) { d } else listOf(d) }

    fun width(b: Block) = BoardSize.modules(b)

    /**
     * Automatic arrangement: devices in schema order, an RCD with its circuits kept on one rail when the group fits,
     * then enough rails for the reserve of the check profile.
     */
    fun auto(board: Block, rowWidth: Int, reservePct: Int): List<List<String>> {
        val devs = railOrder(devices(board))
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

    /**
     * Rail order: per RCD group the RCD, its breakers next to each other (so one comb busbar feeds them), then the
     * other modular devices of the group (relays, contactors, transformers).
     */
    private fun railOrder(devs: List<Block>): List<Block> {
        val out = mutableListOf<Block>()
        var group = mutableListOf<Block>()
        fun flush() {
            out += group.filter { it.type.category == Category.PROTECTION || it.type == BlockType.AUTOMAAT }
            out += group.filter { !(it.type.category == Category.PROTECTION || it.type == BlockType.AUTOMAAT) }
            group = mutableListOf()
        }
        for (d in devs) {
            if (d.type == BlockType.DIFFERENTIEEL || d.type == BlockType.HOOFDSCHAKELAAR) flush()
            group += d
        }
        flush()
        return out
    }

    fun stored(project: Project, boardId: String): BoardView? = project.boardViews.firstOrNull { it.boardId == boardId }

    /** The arrangement shown: the stored one brought up to date with the schema, else the automatic one. */
    fun arrangement(project: Project, board: Block): Arrangement {
        val v = stored(project, board.id)
        val chosen = Enclosures.byId(v?.enclosure)
        val width = chosen?.modules ?: v?.rowWidth ?: defaultWidth(board)
        val rowCount = chosen?.rows ?: v?.rowCount
        val devs = devices(board)
        val byId = devs.associateBy { it.id }
        val manual = v != null && v.rows.isNotEmpty()
        val ids = if (!manual) auto(board, width, project.checks.spareModulesPct) else merge(v!!.rows, devs, width)
        val rows = flow(ids, width, byId).toMutableList()
        if (rowCount != null) {
            // the enclosure has a fixed number of rails: empty ones beyond it go, missing ones are added
            while (rows.size > rowCount && rows.last().isEmpty()) rows.removeAt(rows.size - 1)
            while (rows.size < rowCount) rows += emptyList<Slot>()
        }
        val used = rows.sumOf { r -> r.filter { !it.isSpare }.sumOf { it.modules } }
        val enclosure = chosen ?: if (v?.enclosure == Enclosures.CUSTOM) null
            else Enclosures.suggest(width, rows.size, (used * (100 + project.checks.spareModulesPct) + 99) / 100)
        return Arrangement(
            board.id, width, rows, manual, enclosure, suggested = chosen == null && v?.enclosure != Enclosures.CUSTOM,
            custom = v?.enclosure == Enclosures.CUSTOM, rowCount = rowCount, busbar = v?.busbar ?: true,
        )
    }

    /**
     * Comb busbars: runs of at least two neighbouring breakers on one rail that hang below the same RCD
     * (or main switch) and have the same poles (1P, 1P+N, 2P, …: one comb busbar type).
     */
    fun busbars(a: Arrangement, root: Block): List<Busbar> {
        val feeder = HashMap<String, String?>()
        fun feederOf(b: Block): String? = feeder.getOrPut(b.id) {
            root.ancestorsOf(b.id).lastOrNull { it.type == BlockType.DIFFERENTIEEL || it.type == BlockType.HOOFDSCHAKELAAR }?.id
        }
        val out = mutableListOf<Busbar>()
        for ((ri, row) in a.rows.withIndex()) {
            var i = 0
            while (i < row.size) {
                val b = row[i].block
                if (b == null || b.type != BlockType.AUTOMAAT) { i++; continue }
                val f = feederOf(b)
                var j = i
                while (j + 1 < row.size && row[j + 1].block?.let { it.type == BlockType.AUTOMAAT && feederOf(it) == f && it.polesText == b.polesText } == true) j++
                if (j > i) {
                    val run = row.subList(i, j + 1)
                    out += Busbar(ri, i, j, b.poles.coerceIn(1, 4), run.sumOf { it.modules }, b.polesText)
                }
                i = j + 1
            }
        }
        return out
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

    /** Stores [rows] (and the other settings given) for the board, keeping what is not given. */
    private fun save(
        project: Project, a: Arrangement, rows: List<List<String>>?, width: Int = a.rowWidth,
        enclosure: String? = stored(project, a.boardId)?.enclosure, rowCount: Int? = stored(project, a.boardId)?.rowCount,
        busbar: Boolean = stored(project, a.boardId)?.busbar ?: true,
    ): Project {
        val v = BoardView(a.boardId, width, rows?.map { it.toList() } ?: emptyList(), enclosure, rowCount, busbar)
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

    /** One rail more: a chosen catalogue enclosure becomes a free size with that many rails. */
    fun addRow(project: Project, board: Block): Project {
        val a = arrangement(project, board)
        val count = a.rowCount?.let { maxOf(it, a.rows.size) + 1 }
        val enc = if (a.rowCount != null) Enclosures.CUSTOM else stored(project, board.id)?.enclosure
        return save(project, a, ids(a) + listOf(mutableListOf()), enclosure = enc, rowCount = count)
    }

    /** Removes the last rail when it is empty. */
    fun removeRow(project: Project, board: Block): Project {
        val a = arrangement(project, board)
        val rows = ids(a).toMutableList()
        if (rows.size <= 1 || rows.last().any { it != SPARE }) return project
        rows.removeAt(rows.size - 1)
        val enc = if (a.rowCount != null) Enclosures.CUSTOM else stored(project, board.id)?.enclosure
        return save(project, a, rows, enclosure = enc, rowCount = a.rowCount?.let { rows.size })
    }

    /** New rail width (free size): the devices are laid out again automatically for that width. */
    fun setWidth(project: Project, board: Block, width: Int): Project {
        val a = arrangement(project, board)
        val w = width.coerceIn(4, 36)
        return save(project, a, auto(board, w, project.checks.spareModulesPct), w, enclosure = Enclosures.CUSTOM, rowCount = a.rowCount)
    }

    /** A free size: [width] modules per rail and [rows] rails (null = as many as needed). */
    fun setCustom(project: Project, board: Block, width: Int, rows: Int?): Project {
        val a = arrangement(project, board)
        val w = width.coerceIn(4, 36)
        return save(project, a, auto(board, w, project.checks.spareModulesPct), w, enclosure = Enclosures.CUSTOM, rowCount = rows?.coerceIn(1, 12))
    }

    /** A Hager enclosure from the catalogue; null = back to the suggested one. The devices are laid out again. */
    fun setEnclosure(project: Project, board: Block, id: String?): Project {
        val a = arrangement(project, board)
        val e = Enclosures.byId(id) ?: return save(project, a, null, defaultWidth(board), enclosure = null, rowCount = null)
        return save(project, a, null, e.modules, enclosure = e.id, rowCount = e.rows)
    }

    fun setBusbar(project: Project, board: Block, on: Boolean): Project = save(project, arrangement(project, board), stored(project, board.id)?.rows, busbar = on)

    /** Back to the automatic arrangement; the chosen enclosure stays. */
    fun reset(project: Project, boardId: String): Project {
        val v = stored(project, boardId) ?: return project
        val keep = v.copy(rows = emptyList())
        val others = project.boardViews.filter { it.boardId != boardId }
        return project.copy(boardViews = if (keep == BoardView(boardId, keep.rowWidth)) others else others + keep)
    }
}
