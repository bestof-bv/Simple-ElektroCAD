package com.simpleelektrocad.core.model

import kotlinx.serialization.Serializable

/**
 * Floor plans of the installation (situatieschema): levels with rectangular rooms and the devices placed on them.
 * A placed item points to a block of the eendraadschema, so plan and schema always describe the same
 * installation. Coordinates are metres, x to the right and y downwards, from the top-left corner of the level.
 */
@Serializable
data class FloorPlan(val levels: List<PlanLevel> = emptyList())

@Serializable
data class PlanLevel(
    val id: String = newId(),
    val name: String = "Gelijkvloers",
    val rooms: List<PlanRoom> = emptyList(),
    val items: List<PlanItem> = emptyList(),
)

@Serializable
data class PlanRoom(
    val id: String = newId(),
    val name: String,
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double,
    /** Doors and windows in the walls of the room. */
    val openings: List<PlanOpening> = emptyList(),
) {
    fun contains(px: Double, py: Double) = px >= x && px <= x + w && py >= y && py <= y + h

    /** Length of the wall on [side]. */
    fun wallLength(side: WallSide) = if (side == WallSide.N || side == WallSide.S) w else h
}

/** Wall of a rectangular room: top (N), right (E), bottom (S), left (W) as drawn on the sheet. */
enum class WallSide(val nl: String, val ru: String) { N("boven", "верхняя"), E("rechts", "правая"), S("onder", "нижняя"), W("links", "левая") }

enum class OpeningKind(val nl: String, val ru: String) { DOOR("deur", "дверь"), WINDOW("raam", "окно") }

/**
 * A door or window in a wall of a room: [offset] metres from the left (top/bottom walls) or top (side walls)
 * end of the wall, [width] metres wide. A door opens into the room; [flip] puts its hinge on the other side.
 */
@Serializable
data class PlanOpening(
    val id: String = newId(),
    val kind: OpeningKind = OpeningKind.DOOR,
    val side: WallSide = WallSide.S,
    val offset: Double = 0.5,
    val width: Double = 0.9,
    val flip: Boolean = false,
) {
    /** The opening kept inside its wall of [room]. */
    fun fitted(room: PlanRoom): PlanOpening {
        val len = room.wallLength(side)
        val ww = width.coerceIn(0.3, maxOf(0.3, len))
        return copy(width = ww, offset = offset.coerceIn(0.0, maxOf(0.0, len - ww)))
    }
}

/** One physical device on the plan; [blockId] is its block in the schema (a block with count n has up to n items). */
@Serializable
data class PlanItem(val id: String = newId(), val blockId: String, val x: Double, val y: Double)

/** Editing operations on the floor plan; each returns a new project (plan and schema stay consistent). */
object Plans {
    /** Device types that can be placed on a plan: what may hang on a circuit, except a sub-board feeder. */
    val placeable: List<BlockType> = listOf(
        BlockType.STOPCONTACT, BlockType.LICHTPUNT, BlockType.SCHAKELAAR, BlockType.WISSELSCHAKELAAR,
        BlockType.KRUISSCHAKELAAR, BlockType.TELERUPTOR,
    ) + BlockType.consumers.filter { it != BlockType.STOPCONTACT && it != BlockType.LICHTPUNT }

    private fun Project.withLevel(levelId: String, f: (PlanLevel) -> PlanLevel): Project =
        copy(plan = plan.copy(levels = plan.levels.map { if (it.id == levelId) f(it) else it }))

    fun level(p: Project, levelId: String?): PlanLevel? = p.plan.levels.firstOrNull { it.id == levelId } ?: p.plan.levels.firstOrNull()

    fun addLevel(p: Project, name: String): Project =
        p.copy(plan = p.plan.copy(levels = p.plan.levels + PlanLevel(name = name.ifBlank { "Verdieping ${p.plan.levels.size}" })))

    fun renameLevel(p: Project, levelId: String, name: String): Project = p.withLevel(levelId) { it.copy(name = name) }

    fun removeLevel(p: Project, levelId: String): Project = p.copy(plan = p.plan.copy(levels = p.plan.levels.filter { it.id != levelId }))

    /** Adds a room of [w] × [h] m next to the existing ones (rows up to 20 m wide); returns the project and the room. */
    fun addRoom(p: Project, levelId: String, name: String, w: Double, h: Double): Pair<Project, PlanRoom?> {
        val lvl = level(p, levelId) ?: return p to null
        val ww = w.coerceIn(0.5, 100.0); val hh = h.coerceIn(0.5, 100.0)
        var x = 0.0; var y = 0.0
        if (lvl.rooms.isNotEmpty()) {
            // continue the last row; start a new row below when it would get wider than 20 m
            val rowY = lvl.rooms.maxOf { it.y }
            val row = lvl.rooms.filter { it.y == rowY }
            x = row.maxOf { it.x + it.w }; y = rowY
            if (x + ww > 20.0) { x = 0.0; y = lvl.rooms.maxOf { it.y + it.h } }
        }
        val room = PlanRoom(name = name.ifBlank { "Kamer ${lvl.rooms.size + 1}" }, x = x, y = y, w = ww, h = hh)
        return p.withLevel(lvl.id) { it.copy(rooms = it.rooms + room) } to room
    }

    /** Replaces a room; a new name is carried over to the blocks whose items stand in it. */
    fun updateRoom(p: Project, levelId: String, room: PlanRoom): Project {
        val lvl = level(p, levelId) ?: return p
        val old = lvl.rooms.firstOrNull { it.id == room.id } ?: return p
        var n = p.withLevel(lvl.id) { l -> l.copy(rooms = l.rooms.map { if (it.id == room.id) room else it }) }
        if (old.name != room.name) {
            val ids = lvl.items.filter { old.contains(it.x, it.y) }.map { it.blockId }.toSet()
            n = n.mapRoots { r -> ids.fold(r) { acc, id -> acc.update(id) { b -> if (b.room == old.name) b.copy(room = room.name) else b } } }
        }
        return n
    }

    fun removeRoom(p: Project, levelId: String, roomId: String): Project =
        p.withLevel(levelId) { l -> l.copy(rooms = l.rooms.filter { it.id != roomId }) }

    fun roomAt(level: PlanLevel, x: Double, y: Double): PlanRoom? = level.rooms.lastOrNull { it.contains(x, y) }

    /** Board (sub-board or the supply of a root) that feeds [circuitId]: what a "verdeelbord" item on the plan shows. */
    fun boardOf(p: Project, circuitId: String): Block? {
        val root = p.rootOf(circuitId) ?: return null
        return root.ancestorsOf(circuitId).lastOrNull { it.type == BlockType.VERDEELBORD } ?: root
    }

    /** True for an item that shows a board rather than a device. */
    fun isBoard(b: Block) = b.type == BlockType.VERDEELBORD || b.type == BlockType.AANSLUITING

    /** Number of plan items that show block [blockId], on all levels. */
    fun placedCount(p: Project, blockId: String): Int = p.plan.levels.sumOf { l -> l.items.count { it.blockId == blockId } }

    /** Ids of blocks that are shown on some plan. */
    fun placedBlockIds(p: Project): Set<String> = p.plan.levels.flatMap { l -> l.items.map { it.blockId } }.toSet()

    /** The end of a chain of two-way / intermediate switches that starts at [start]. */
    private fun chainEnd(start: Block): Block {
        var n = start
        while (true) n = n.children.firstOrNull { it.type.isMultiWay } ?: return n
    }

    /** A two-way switch of [circuit] that has no partner yet (no further two-way switch after it, not itself after one). */
    private fun openTwoWay(root: Block, circuit: Block): Block? = circuit.localDescendants().firstOrNull { s ->
        s.type == BlockType.WISSELSCHAKELAAR &&
            root.parentOf(s.id)?.type?.isMultiWay != true &&
            s.descendants().none { it.type == BlockType.WISSELSCHAKELAAR }
    }

    /**
     * Places a device of [type] for circuit [circuitId] at ([x], [y]) on level [levelId].
     * Sockets, lights and appliances of the same kind in the same room join one block (its count grows);
     * switches are separate blocks: a light hangs on the last switch of its room, a two-way switch
     * continues an open two-way chain (and takes over its lights), an intermediate switch goes into it.
     * Returns the project and the new item (null when nothing could be placed).
     */
    fun place(p: Project, levelId: String, circuitId: String, type: BlockType, x: Double, y: Double): Pair<Project, PlanItem?> {
        val lvl = level(p, levelId) ?: return p to null
        val root = p.rootOf(circuitId) ?: return p to null
        val circuit = root.find(circuitId)?.takeIf { it.type == BlockType.AUTOMAAT } ?: return p to null
        if (type == BlockType.VERDEELBORD) {
            // the board of this circuit: one mark per board in the whole project, placing it again moves it
            val board = boardOf(p, circuitId) ?: return p to null
            val item = PlanItem(blockId = board.id, x = x, y = y)
            val cleared = p.copy(plan = p.plan.copy(levels = p.plan.levels.map { l -> l.copy(items = l.items.filter { it.blockId != board.id }) }))
            return cleared.withLevel(lvl.id) { it.copy(items = it.items + item) } to item
        }
        val room = roomAt(lvl, x, y)?.name ?: ""
        val local = circuit.localDescendants().toList()

        var newRoot = root
        val blockId: String
        if (type.category == Category.CONTROL) {
            val sw = Block.create(type).copy(room = room)
            val open = if (type.isMultiWay) openTwoWay(root, circuit) else null
            if (open != null) {
                val end = chainEnd(open)
                if (type == BlockType.WISSELSCHAKELAAR) {
                    // the chain closes: every light of the chain moves to the new last switch
                    val chain = generateSequence(open) { n -> n.children.firstOrNull { it.type.isMultiWay } }.toList()
                    val loads = chain.flatMap { n -> n.children.filter { !it.type.isMultiWay } }
                    newRoot = loads.fold(newRoot) { acc, l -> acc.remove(l.id) }
                    newRoot = newRoot.insert(end.id, sw.copy(children = loads))
                } else {
                    // an intermediate switch carries no lights: they stay where they are until the second two-way switch
                    newRoot = newRoot.insert(end.id, sw)
                }
            } else if (type == BlockType.KRUISSCHAKELAAR) {
                return p to null // an intermediate switch needs a two-way switch before it
            } else {
                newRoot = newRoot.insert(circuit.id, sw)
            }
            blockId = sw.id
        } else {
            val same = local.firstOrNull { it.type == type && it.room == room }
            if (same != null) {
                val placed = placedCount(p, same.id)
                if (placed >= same.count) newRoot = newRoot.update(same.id) { it.copy(count = it.count + 1) }
                blockId = same.id
            } else {
                val b = Block.create(type).copy(room = room)
                // a light hangs on the last switch of its room that can carry it
                val host = if (type == BlockType.LICHTPUNT || type == BlockType.VENTILATIE) local.lastOrNull { s ->
                    s.type.isSwitch && s.room == room && type in BlockType.allowedChildren(s.type) &&
                        (s.type != BlockType.WISSELSCHAKELAAR || root.parentOf(s.id)?.type?.isMultiWay == true ||
                            s.descendants().none { it.type == BlockType.WISSELSCHAKELAAR })
                } else null
                newRoot = newRoot.insert(host?.id ?: circuit.id, b)
                blockId = b.id
            }
        }
        val item = PlanItem(blockId = blockId, x = x, y = y)
        val n = p.mapRoot(root.id) { newRoot }.withLevel(lvl.id) { it.copy(items = it.items + item) }
        return n to item
    }

    /**
     * Removes a placed item. Its block loses one from its count, or disappears from the schema when it was the
     * last one (what hung below it moves up to its parent).
     */
    fun removeItem(p: Project, levelId: String, itemId: String): Project {
        val lvl = level(p, levelId) ?: return p
        val item = lvl.items.firstOrNull { it.id == itemId } ?: return p
        val n = p.withLevel(lvl.id) { l -> l.copy(items = l.items.filter { it.id != itemId }) }
        val block = n.findBlock(item.blockId) ?: return n
        if (isBoard(block)) return n
        return if (block.count > 1) n.mapRoots { it.update(block.id) { b -> b.copy(count = b.count - 1) } }
        else n.mapRoots { r -> removeKeepingChildren(r, block.id) }
    }

    /** Removes [id] from the tree; its children take its place in the parent. */
    fun removeKeepingChildren(root: Block, id: String): Block {
        val parent = root.parentOf(id) ?: return root
        val node = parent.children.first { it.id == id }
        val idx = parent.children.indexOf(node)
        return root.update(parent.id) { pa ->
            val list = pa.children.toMutableList()
            list.removeAt(idx)
            list.addAll(idx, node.children)
            pa.copy(children = list)
        }
    }

    /** Moves an item; when it lands in another room, a single device takes the name of the new room. */
    fun moveItem(p: Project, levelId: String, itemId: String, x: Double, y: Double): Project {
        val lvl = level(p, levelId) ?: return p
        val item = lvl.items.firstOrNull { it.id == itemId } ?: return p
        var n = p.withLevel(lvl.id) { l -> l.copy(items = l.items.map { if (it.id == itemId) it.copy(x = x, y = y) else it }) }
        val room = roomAt(lvl, x, y)?.name ?: return n
        val block = n.findBlock(item.blockId) ?: return n
        if (!isBoard(block) && block.count == 1 && block.room != room) n = n.mapRoots { it.update(block.id) { b -> b.copy(room = room) } }
        return n
    }

    /** Drops items whose block is gone from the schema (after edits in the block tree). */
    fun prune(p: Project): Project {
        val alive = p.roots.flatMap { r -> r.walk().map { it.id }.toList() }.toSet()
        if (p.plan.levels.all { l -> l.items.all { it.blockId in alive } }) return p
        return p.copy(plan = p.plan.copy(levels = p.plan.levels.map { l -> l.copy(items = l.items.filter { it.blockId in alive }) }))
    }
}
