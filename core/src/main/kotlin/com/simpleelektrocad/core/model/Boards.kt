package com.simpleelektrocad.core.model

/** Adding boards to a project: a sub-board fed from an existing board, or a board with its own supply. */
object Boards {

    /** Feeder breaker with a sub-board (verdeelbord) behind it; the sub-board starts with its own 300 mA RCD. */
    fun feeder(name: String, poles: Int = 2, ampere: Int = 25, lengthM: Double? = null): Block {
        val p = poles.coerceIn(2, 4)
        val section = Standards.minSectionFor(ampere).let { if (it < 6.0) 6.0 else it }
        val rcd = Block.create(BlockType.DIFFERENTIEEL).copy(ampere = maxOf(40, ampere), poles = p)
        val board = Block.create(BlockType.VERDEELBORD).copy(label = name.ifBlank { "Onderverdeelbord" }, poles = p, children = listOf(rcd))
        return Block.create(BlockType.AUTOMAAT).copy(
            ampere = ampere, poles = p, cableSection = section, cableType = "XVB",
            cableLengthM = lengthM, label = name, children = listOf(board),
        )
    }

    /**
     * The node a new circuit of [board] hangs from: follows a chain of single main switch / RCD
     * (TELLER -> Q0 -> FD1) down to the bus.
     */
    fun busNode(board: Block): Block {
        var n = board
        while (n.children.size == 1 && n.children[0].type.let { it == BlockType.HOOFDSCHAKELAAR || it == BlockType.DIFFERENTIEEL }) n = n.children[0]
        return n
    }

    /** Adds a sub-board fed from board [boardId] of [root]. */
    fun addSubBoard(root: Block, boardId: String, name: String, poles: Int = 2, ampere: Int = 25): Block {
        val board = root.find(boardId) ?: return root
        return root.insert(busNode(board).id, feeder(name, poles, ampere))
    }

    /** A separate board with its own supply (own meter). */
    fun newSupply(name: String, poles: Int = 2, ampere: Int = 40): NamedBoard {
        val p = poles.coerceIn(2, 4)
        val main = Block.create(BlockType.DIFFERENTIEEL).copy(label = "Hoofddifferentieel", poles = p, ampere = maxOf(40, ampere))
        val supply = Block.create(BlockType.AANSLUITING).copy(label = "TELLER", ampere = ampere, poles = p, children = listOf(main))
        return NamedBoard(name.ifBlank { "BORD" }, supply)
    }

    /** Every board of the project: (supply tree, board node) — supplies and their sub-boards. */
    fun all(project: Project): List<Pair<Block, Block>> = project.roots.flatMap { r -> Numbering.boards(r).map { r to it } }

    fun title(project: Project, root: Block, board: Block): String =
        if (board.id == root.id) project.titleOf(root) else board.label.ifBlank { "Onderverdeelbord" }
}
