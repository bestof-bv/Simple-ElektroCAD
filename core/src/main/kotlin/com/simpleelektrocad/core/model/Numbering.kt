package com.simpleelektrocad.core.model

/**
 * Belgian-style numbering: circuits get letters (A, B, C, … Z, AA, AB …),
 * the items inside a circuit get "A.1", "A.2", … in drawing order.
 */
object Numbering {
    fun letter(i: Int): String {
        var n = i
        val sb = StringBuilder()
        do {
            sb.insert(0, 'A' + (n % 26))
            n = n / 26 - 1
        } while (n >= 0)
        return sb.toString()
    }

    /** Blocks that switch or feed points but are no point themselves (switches, teleruptor, transformer). */
    fun isCarrier(t: BlockType) = t.category == Category.CONTROL || t == BlockType.TRANSFORMATOR

    /** "A.3", or "A.3–6" for a range. */
    fun label(letter: String, range: IntRange?): String = when {
        range == null -> letter
        range.first == range.last -> "$letter.${range.first}"
        else -> "$letter.${range.first}–${range.last}"
    }

    /**
     * Point numbers per circuit: every physical point (socket, light, appliance) gets its own number, so a block
     * with count 4 holds 4 numbers. Switches and other carriers hold the range of the points they switch.
     * Returns, per block id, the circuit letter and the range (null for a carrier without points).
     */
    fun points(root: Block): Map<String, Pair<String, IntRange?>> {
        val result = HashMap<String, Pair<String, IntRange?>>()
        for (board in boards(root)) {
            circuitsOf(board).forEachIndexed { i, k ->
                val l = letter(i)
                var j = 0
                fun visit(b: Block): IntRange? {
                    if (b.type == BlockType.VERDEELBORD) return null
                    var first: Int? = null
                    if (!isCarrier(b.type)) { first = j + 1; j += maxOf(1, b.count) }
                    val own = first?.let { it..j }
                    var lo = own?.first; var hi = own?.last
                    for (c in b.children) visit(c)?.let { r -> lo = minOf(lo ?: r.first, r.first); hi = maxOf(hi ?: r.last, r.last) }
                    val all = if (lo != null && hi != null) lo!!..hi!! else null
                    result[b.id] = l to (if (isCarrier(b.type)) all else own)
                    // every switch of a two-way circuit works the same lights, also one that comes after them in the tree
                    if (b.type.isMultiWay && all != null) for (s in b.descendants()) if (s.type.isMultiWay && result[s.id]?.second == null) result[s.id] = l to all
                    return all
                }
                k.children.forEach { visit(it) }
            }
        }
        return result
    }

    /**
     * Circuit letters restart in every (sub)board, like on Belgian drawings: circuits get "A", "B", …;
     * points inside a circuit "A.1", "A.2", … (a block of 4 sockets "A.1–4"); a switch shows the points it switches.
     */
    fun compute(root: Block): Map<String, String> {
        val result = HashMap<String, String>()
        for (board in boards(root)) circuitsOf(board).forEachIndexed { i, k -> result[k.id] = letter(i) }
        for ((id, p) in points(root)) result[id] = label(p.first, p.second)
        return result
    }

    /** The main board (root) followed by every sub-board, depth first. */
    fun boards(root: Block): List<Block> = listOf(root) + root.descendants().filter { it.type == BlockType.VERDEELBORD }.toList()

    /** Circuits that belong to [board] itself (not to its sub-boards). */
    fun circuitsOf(board: Block): List<Block> {
        val out = mutableListOf<Block>()
        fun go(b: Block) {
            for (c in b.children) {
                if (c.type == BlockType.AUTOMAAT) out += c
                else if (c.type != BlockType.VERDEELBORD) go(c)
            }
        }
        go(board)
        return out
    }

    /** EPLAN-style device tags per board: -Q main switch, -FD/-FI RCDs, -F breakers. */
    fun tags(root: Block): Map<String, String> {
        val result = HashMap<String, String>()
        for ((bi, board) in boards(root).withIndex()) {
            val prefix = if (bi == 0) "" else "$bi."
            var q = 0; var fd = 0; var fi = 0; var f = 0
            fun go(b: Block) {
                for (c in b.children) {
                    if (c.type == BlockType.VERDEELBORD) continue
                    val auto = when (c.type) {
                        BlockType.HOOFDSCHAKELAAR -> "-Q$prefix${q++}"
                        BlockType.DIFFERENTIEEL -> if ((c.sensitivityMa ?: 300) <= 30) "-FI$prefix${++fi}" else "-FD$prefix${++fd}"
                        BlockType.AUTOMAAT -> "-F$prefix${++f}"
                        else -> null
                    }
                    if (auto != null) result[c.id] = c.tag.ifBlank { auto }
                    if (c.type != BlockType.AUTOMAAT) go(c)
                }
            }
            go(board)
        }
        return result
    }
}
