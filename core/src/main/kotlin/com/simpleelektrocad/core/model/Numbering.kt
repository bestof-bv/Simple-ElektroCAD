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

    /**
     * Circuit letters restart in every (sub)board, like on Belgian drawings:
     * circuits get "A", "B", …; items inside a circuit "A.1", "A.2", ….
     */
    fun compute(root: Block): Map<String, String> {
        val result = HashMap<String, String>()
        for (board in boards(root)) {
            circuitsOf(board).forEachIndexed { i, k ->
                val l = letter(i)
                result[k.id] = l
                var j = 0
                fun visit(b: Block) {
                    if (b.type == BlockType.VERDEELBORD) return
                    result[b.id] = "$l.${++j}"
                    b.children.forEach { visit(it) }
                }
                k.children.forEach { visit(it) }
            }
        }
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
