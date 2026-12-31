package com.simpleelektrocad.core.model

import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * Floor plans of the installation (situatieschema): levels with rectangular rooms and the devices placed on them.
 * A placed item points to a block of the eendraadschema, so plan and schema always describe the same
 * installation. Coordinates are metres, x to the right and y downwards, from the top-left corner of the level.
 */
@Serializable
data class FloorPlan(
    val levels: List<PlanLevel> = emptyList(),
    /** Heights and reserve that turn the cable runs on the plan into metres. */
    val cabling: CableSettings = CableSettings(),
    /** Lines between the points of a circuit on the situatieschema; in print ACTIVE is the same as ALL. */
    val circuitLines: CircuitLines = CircuitLines.NONE,
)

@Serializable
data class PlanLevel(
    val id: String = newId(),
    val name: String = "Gelijkvloers",
    val rooms: List<PlanRoom> = emptyList(),
    val items: List<PlanItem> = emptyList(),
    /** Furniture and other free objects, drawn dashed: no part of the installation. */
    val objects: List<PlanObject> = emptyList(),
    /** Cable runs of the circuits, drawn on the cable plan (kabelplan). */
    val cables: List<PlanCable> = emptyList(),
    /** The plan of the architect to draw over. */
    val underlay: PlanUnderlay? = null,
)

/** A free object on the plan (furniture, appliance outline, …): a rectangle or an ellipse in metres. */
@Serializable
data class PlanObject(
    val id: String = newId(),
    val name: String,
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double,
    val round: Boolean = false,
    /** A bath or shower makes the bathroom volumes around it, a washbasin a splash zone. */
    val wet: WetKind = WetKind.NONE,
    /** Fixed in place: it cannot be dragged (it can still be edited). */
    val locked: Boolean = false,
    /** Furniture (drawn dashed), or a part of the connection and the earthing with its AREI symbol. */
    val kind: ObjectKind = ObjectKind.FURNITURE,
) {
    fun contains(px: Double, py: Double) = px >= x && px <= x + w && py >= y && py <= y + h

    /** Horizontal distance from ([px], [py]) to the object (0 inside). */
    fun distance(px: Double, py: Double): Double {
        val dx = maxOf(x - px, 0.0, px - (x + w)); val dy = maxOf(y - py, 0.0, py - (y + h))
        return Math.hypot(dx, dy)
    }
}

/**
 * Wet zone of an object. BATH and SHOWER give the volumes of AREI 7.01 (in plan): volume 1 over the bath or
 * shower, volume 2 up to 0,60 m from it, volume 3 a further 2,40 m. A washbasin gives a splash zone of 0,60 m.
 */
enum class WetKind(val nl: String, val ru: String) {
    NONE("geen", "нет"), BATH("bad", "ванна"), SHOWER("douche", "душ"), SINK("lavabo", "раковина"),
}

/** Bathroom volumes in plan (AREI 7.01), in metres from the bath or shower. */
object WetZones {
    const val V2 = 0.60
    const val V3 = 2.40

    /**
     * Volume (1, 2 or 3) of the point ([x], [y]) of [level] from the baths and showers in the same room,
     * else 0 in the splash zone of a washbasin, null outside every wet zone.
     */
    fun volumeAt(level: PlanLevel, x: Double, y: Double): Pair<Int, PlanObject>? {
        val room = Plans.roomAt(level, x, y)
        fun sameRoom(o: PlanObject) = room == null || room.contains(o.x + o.w / 2, o.y + o.h / 2)
        val near = level.objects.filter { it.wet == WetKind.BATH || it.wet == WetKind.SHOWER }.filter(::sameRoom)
            .map { o -> val d = o.distance(x, y); (if (d < 1e-9) 1 else if (d <= V2) 2 else if (d <= V2 + V3) 3 else 9) to o }
            .filter { it.first < 9 }.minByOrNull { it.first }
        if (near != null) return near
        return splashAt(level, x, y)?.let { 0 to it }
    }

    /** Washbasin whose splash zone (0,60 m, same room) holds ([x], [y]). */
    fun splashAt(level: PlanLevel, x: Double, y: Double): PlanObject? {
        val room = Plans.roomAt(level, x, y)
        return level.objects.firstOrNull { it.wet == WetKind.SINK && it.distance(x, y) <= V2 && (room == null || room.contains(it.x + it.w / 2, it.y + it.h / 2)) }
    }

    /** Rooms of [level] with a bath or shower: wet rooms whatever their name. */
    fun wetRooms(level: PlanLevel): List<PlanRoom> = level.rooms.filter { r ->
        level.objects.any { (it.wet == WetKind.BATH || it.wet == WetKind.SHOWER) && r.contains(it.x + it.w / 2, it.y + it.h / 2) }
    }
}

/** Usual objects with their size in metres. */
enum class ObjectPreset(val nl: String, val ru: String, val w: Double, val h: Double, val round: Boolean = false, val wet: WetKind = WetKind.NONE,
    val kind: ObjectKind = ObjectKind.FURNITURE) {
    BED("Bed", "Кровать", 1.6, 2.0), BED1("Bed 1p", "Кровать 1-сп.", 0.9, 2.0),
    TABLE("Tafel", "Стол", 1.6, 0.9), ROUND_TABLE("Ronde tafel", "Круглый стол", 1.1, 1.1, true),
    SOFA("Zetel", "Диван", 2.2, 0.9), WARDROBE("Kast", "Шкаф", 1.2, 0.6),
    KITCHEN("Keukenblok", "Кухня", 2.4, 0.6), ISLAND("Eiland", "Остров", 1.8, 0.9),
    BATH("Bad", "Ванна", 1.7, 0.75, wet = WetKind.BATH), SHOWER("Douche", "Душ", 0.9, 0.9, wet = WetKind.SHOWER),
    WC("WC", "Унитаз", 0.4, 0.65), SINK("Lavabo", "Раковина", 0.6, 0.45, wet = WetKind.SINK),
    DOUBLE_SINK("Dubbele lavabo", "Двойная раковина", 1.2, 0.5, wet = WetKind.SINK),
    DESK("Bureau", "Письм. стол", 1.4, 0.7), TV("TV-meubel", "ТВ-тумба", 1.8, 0.45),
    CAR("Auto", "Авто", 1.9, 4.5), OTHER("Object", "Объект", 1.0, 1.0),
    METER("Teller", "Счётчик (ввод сети)", 0.6, 0.4, kind = ObjectKind.METER),
    EARTH_SWITCH("Aardingsonderbreker", "Разъединитель заземления", 0.6, 0.4, kind = ObjectKind.EARTH_SWITCH),
    EARTH("Aardelektrode", "Заземлитель", 0.6, 0.4, kind = ObjectKind.EARTH_ELECTRODE),
    ;

    companion object {
        val furniture: List<ObjectPreset> get() = entries.filter { it.kind == ObjectKind.FURNITURE }
        /** The connection to the grid and the earthing: drawn with their symbol, not part of a circuit. */
        val supply: List<ObjectPreset> get() = entries.filter { it.kind != ObjectKind.FURNITURE }
    }
}

/** What a free object of the plan is. */
@Serializable
enum class ObjectKind { FURNITURE, METER, EARTH_SWITCH, EARTH_ELECTRODE }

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
    /** Fixed in place: the room, its doors and windows and the furniture in it cannot be dragged. */
    val locked: Boolean = false,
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

/**
 * One point on the plan; [blockId] is its block in the schema (a block with count n has up to n items).
 * Wall devices stand against a wall; [free] lets one stand anywhere (it is not pulled to the wall when moved).
 */
@Serializable
data class PlanItem(val id: String = newId(), val blockId: String, val x: Double, val y: Double, val free: Boolean = false)

/** What a pointer is on, for dragging on the plan editor. */
sealed interface PlanTarget {
    data class Item(val itemId: String) : PlanTarget
    /** [part]: START / END move that end of the opening, BODY slides it along the wall. */
    data class Opening(val roomId: String, val openingId: String, val part: Part) : PlanTarget
    /** [edges]: the room edges that follow the pointer (all four for the room itself). */
    data class Room(val roomId: String, val edges: Set<WallSide>) : PlanTarget
    /** A free object: all four edges move it, one or two resize it. */
    data class Obj(val objectId: String, val edges: Set<WallSide>) : PlanTarget
    /** Bend [index] of a cable run at ([x], [y]); with [insert] a new bend there in the piece that ends at [index]. */
    data class Cable(val cableId: String, val index: Int, val insert: Boolean, val x: Double, val y: Double) : PlanTarget
    /** The plan of the architect under the level. */
    data object Underlay : PlanTarget
    enum class Part { START, END, BODY }
}

/** Editing operations on the floor plan; each returns a new project (plan and schema stay consistent). */
object Plans {
    /** Device types that can be placed on a plan: what may hang on a circuit, except a sub-board feeder. */
    val placeable: List<BlockType> = listOf(
        BlockType.STOPCONTACT, BlockType.LICHTPUNT, BlockType.SCHAKELAAR, BlockType.WISSELSCHAKELAAR,
        BlockType.KRUISSCHAKELAAR, BlockType.DIMMER, BlockType.DRUKKNOP, BlockType.BEWEGINGSMELDER, BlockType.THERMOSTAAT,
        BlockType.TELERUPTOR,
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

    /** A room between two opposite corners, drawn over the underlay; its walls stick to those of the other rooms. Null when it is too small. */
    fun addRoomAt(p: Project, levelId: String, name: String, ax: Double, ay: Double, bx: Double, by: Double): Pair<Project, PlanRoom?> {
        val lvl = level(p, levelId) ?: return p to null
        val xs = lvl.rooms.flatMap { listOf(it.x, it.x + it.w) }; val ys = lvl.rooms.flatMap { listOf(it.y, it.y + it.h) }
        val l = stick(minOf(ax, bx), xs); val r = stick(maxOf(ax, bx), xs)
        val t = stick(minOf(ay, by), ys); val b = stick(maxOf(ay, by), ys)
        if (r - l < 0.5 || b - t < 0.5) return p to null
        val room = PlanRoom(name = name.ifBlank { "Kamer ${lvl.rooms.size + 1}" }, x = l, y = t, w = r - l, h = b - t)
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
     * Places a new point: a device of [type] for circuit [circuitId] at ([x], [y]) on level [levelId], pulled
     * against the nearest wall ([snap]) unless [free]. Every point is a block of its own (a double socket is
     * one point with [Block.outlets] 2). Switches: a light hangs on the last switch of its room, a two-way switch
     * continues an open two-way chain (and takes over its lights), an intermediate switch goes into it, also when it is closed.
     * Returns the project and the new item (null when nothing could be placed).
     */
    fun place(p: Project, levelId: String, circuitId: String, type: BlockType, x0: Double, y0: Double, free: Boolean = false): Pair<Project, PlanItem?> {
        val lvl = level(p, levelId) ?: return p to null
        val (x, y) = if (free) x0 to y0 else snap(lvl, type, x0, y0)
        val root = p.rootOf(circuitId) ?: return p to null
        val circuit = root.find(circuitId)?.takeIf { it.type == BlockType.AUTOMAAT } ?: return p to null
        if (type == BlockType.VERDEELBORD) {
            // the board of this circuit: one mark per board in the whole project, placing it again moves it
            val board = boardOf(p, circuitId) ?: return p to null
            val item = PlanItem(blockId = board.id, x = x, y = y, free = free)
            val cleared = p.copy(plan = p.plan.copy(levels = p.plan.levels.map { l -> l.copy(items = l.items.filter { it.blockId != board.id }) }))
            return cleared.withLevel(lvl.id) { it.copy(items = it.items + item) } to item
        }
        val room = roomName(lvl, x, y) ?: ""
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
                // the chain is closed already: in series before its last two-way switch (of this room if there is one)
                val ends = local.filter { it.type == BlockType.WISSELSCHAKELAAR && root.parentOf(it.id)?.type?.isMultiWay == true }
                val last = ends.lastOrNull { e -> e.room == room || root.ancestorsOf(e.id).any { it.type.isMultiWay && it.room == room } } ?: ends.lastOrNull()
                if (last != null) newRoot = newRoot.update(root.parentOf(last.id)!!.id) { pa -> pa.copy(children = pa.children.map { if (it.id == last.id) sw.copy(children = listOf(last)) else it }) }
                else return p to null // an intermediate switch needs a two-way switch before it
            } else {
                newRoot = newRoot.insert(circuit.id, sw)
            }
            newRoot = Switching.adopt(newRoot, sw.id)
            blockId = sw.id
        } else {
            run {
                // every tap is a new point (a block of its own); more sockets in one point: [setOutlets]
                val b = Block.create(type).copy(room = room)
                // a light hangs on the last switch of its room that can carry it
                val host = if (type.isLight || type == BlockType.VENTILATIE) local.lastOrNull { s ->
                    s.type.isSwitch && s.room == room && type in BlockType.allowedChildren(s.type) &&
                        (s.type != BlockType.WISSELSCHAKELAAR || root.parentOf(s.id)?.type?.isMultiWay == true ||
                            s.descendants().none { it.type == BlockType.WISSELSCHAKELAAR })
                } else if (type.isDcSource) {
                    // panels and a battery hang on the inverter of the circuit; without one it comes along
                    local.lastOrNull { it.type == BlockType.OMVORMER } ?: Block.create(BlockType.OMVORMER).copy(room = room).also { newRoot = newRoot.insert(circuit.id, it) }
                } else null
                newRoot = newRoot.insert(host?.id ?: circuit.id, b)
                blockId = b.id
            }
        }
        val item = PlanItem(blockId = blockId, x = x, y = y, free = free)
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

    /**
     * Moves an item (against the nearest wall unless it is free); when it lands in another room, a single device
     * takes the name of the new room.
     */
    fun moveItem(p: Project, levelId: String, itemId: String, x0: Double, y0: Double): Project {
        val lvl = level(p, levelId) ?: return p
        val item = lvl.items.firstOrNull { it.id == itemId } ?: return p
        val type = p.findBlock(item.blockId)?.type
        val (x, y) = if (item.free || type == null) x0 to y0 else snap(lvl, type, x0, y0)
        var n = p.withLevel(lvl.id) { l -> l.copy(items = l.items.map { if (it.id == itemId) it.copy(x = x, y = y) else it }) }
        val room = roomName(lvl, x, y) ?: return n
        val block = n.findBlock(item.blockId) ?: return n
        if (!isBoard(block) && block.count == 1 && block.room != room) n = n.mapRoots { it.update(block.id) { b -> b.copy(room = room) } }
        return n
    }

    // ------------------------------------------------------------------ points: existing devices, sockets, walls

    /** Types that go against a wall: everything but ceiling lights. */
    val wallSnapped: Set<BlockType> = (placeable - BlockType.LICHTPUNT).toSet() + BlockType.VERDEELBORD

    /**
     * Where a device of [type] put at ([x], [y]) stands: against the nearest wall of its room (or of the nearest room
     * when outside all rooms), next to a door or window rather than in it. Ceiling lights stay where they are.
     */
    /**
     * For a point outside every room: the nearest room within [max] metres and the wall of it that the point is in
     * front of (the facade), else null.
     */
    fun facade(level: PlanLevel, x: Double, y: Double, max: Double): Pair<PlanRoom, WallSide>? {
        if (roomAt(level, x, y) != null) return null
        return level.rooms.mapNotNull { r ->
            val out = listOf(WallSide.W to r.x - x, WallSide.E to x - r.x - r.w, WallSide.N to r.y - y, WallSide.S to y - r.y - r.h)
            val (side, d) = out.maxBy { it.second }
            val alongOk = if (side == WallSide.N || side == WallSide.S) x >= r.x - 0.05 && x <= r.x + r.w + 0.05 else y >= r.y - 0.05 && y <= r.y + r.h + 0.05
            // the wall must be an outer one there: no other room right behind the point
            if (d < 0 || d > max || !alongOk) null else Triple(r, side, d)
        }.minByOrNull { it.third }?.let { it.first to it.second }
    }

    /** Name of the room at ([x], [y]); [OUTDOOR] outside the building. */
    fun roomName(level: PlanLevel, x: Double, y: Double): String? = roomAt(level, x, y)?.name ?: if (isOutdoor(level, x, y)) OUTDOOR else null

    const val OUTDOOR = "Buiten"

    /** A point outside every room: outdoors (garden, terrace, facade). */
    fun isOutdoor(level: PlanLevel, x: Double, y: Double) = level.rooms.isNotEmpty() && roomAt(level, x, y) == null

    fun snap(level: PlanLevel, type: BlockType, x: Double, y: Double): Pair<Double, Double> {
        if (type !in wallSnapped) return x to y
        // appliances are drawn as a box: their centre stays off the wall
        val inset = if (type.category == Category.CONSUMER && type != BlockType.STOPCONTACT) 0.3 else 0.05
        if (roomAt(level, x, y) == null) {
            // outdoors: on the facade when close to it (within 1 m), else where it was put (garden post, charger)
            val (r, side) = facade(level, x, y, 1.0) ?: return x to y
            val len = r.wallLength(side)
            var a = (if (side == WallSide.N || side == WallSide.S) x - r.x else y - r.y).coerceIn(0.15, maxOf(0.15, len - 0.15))
            for (o in r.openings.map { it.fitted(r) }.filter { it.side == side }) {
                if (a > o.offset - 0.15 && a < o.offset + o.width + 0.15) a = if (a - o.offset < o.offset + o.width - a) o.offset - 0.15 else o.offset + o.width + 0.15
            }
            return when (side) {
                WallSide.N -> r.x + a to r.y - inset
                WallSide.S -> r.x + a to r.y + r.h + inset
                WallSide.W -> r.x - inset to r.y + a
                WallSide.E -> r.x + r.w + inset to r.y + a
            }
        }
        val room = roomAt(level, x, y)!!
        val cx = x.coerceIn(room.x, room.x + room.w); val cy = y.coerceIn(room.y, room.y + room.h)
        val sides = listOf(WallSide.N to cy - room.y, WallSide.S to room.y + room.h - cy, WallSide.W to cx - room.x, WallSide.E to room.x + room.w - cx)
        for ((side, _) in sides.sortedBy { it.second }) {
            val len = room.wallLength(side)
            var a = (if (side == WallSide.N || side == WallSide.S) cx - room.x else cy - room.y).coerceIn(0.15, maxOf(0.15, len - 0.15))
            for (o in room.openings.map { it.fitted(room) }.filter { it.side == side }) {
                if (a > o.offset - 0.15 && a < o.offset + o.width + 0.15) {
                    a = if (a - o.offset < o.offset + o.width - a) o.offset - 0.15 else o.offset + o.width + 0.15
                }
            }
            if (a < 0.05 || a > len - 0.05) continue
            return when (side) {
                WallSide.N -> room.x + a to room.y + inset
                WallSide.S -> room.x + a to room.y + room.h - inset
                WallSide.W -> room.x + inset to room.y + a
                WallSide.E -> room.x + room.w - inset to room.y + a
            }
        }
        return cx to cy
    }

    /** Devices of the schema with fewer items on the plans than points: what can still be placed ("from the schema"). */
    fun unplaced(p: Project, circuitId: String): List<Block> {
        val circuit = p.findBlock(circuitId) ?: return emptyList()
        return circuit.localDescendants().filter { it.type in placeable && placedCount(p, it.id) < it.count }.toList()
    }

    /** Puts one point of an existing block (one that has fewer items than points) on the plan. */
    fun placeExisting(p: Project, levelId: String, blockId: String, x0: Double, y0: Double, free: Boolean = false): Pair<Project, PlanItem?> {
        val lvl = level(p, levelId) ?: return p to null
        val block = p.findBlock(blockId) ?: return p to null
        if (placedCount(p, blockId) >= block.count) return p to null
        val (x, y) = if (free) x0 to y0 else snap(lvl, block.type, x0, y0)
        val item = PlanItem(blockId = blockId, x = x, y = y, free = free)
        var n = p.withLevel(lvl.id) { it.copy(items = it.items + item) }
        val room = roomName(lvl, x, y)
        // the room it stands in now; a switch takes the lights of that room that have none yet
        if (room != null && block.count == 1) n = n.mapRoots { r -> if (r.find(blockId) == null) r else Switching.adopt(r.update(blockId) { b -> b.copy(room = room) }, blockId) }
        return n to item
    }

    /**
     * Number of sockets in the point of item [itemId] (1–4): a double or triple socket stays one point. A point of a
     * block with several points gets a block of its own first, so the other points keep their sockets.
     */
    fun setOutlets(p: Project, levelId: String, itemId: String, outlets: Int): Project {
        val item = level(p, levelId)?.items?.firstOrNull { it.id == itemId } ?: return p
        if (p.findBlock(item.blockId)?.type != BlockType.STOPCONTACT) return p
        val (split, id) = ownBlock(p, levelId, itemId)
        return split.mapRoots { it.update(id) { b -> b.copy(outlets = outlets.coerceIn(1, 4)) } }
    }

    /**
     * The point of item [itemId] as a block of its own: a block with several points gives one up (count − 1) to a
     * new block of one point next to it. Returns the project and the block id of the item.
     */
    fun ownBlock(p: Project, levelId: String, itemId: String): Pair<Project, String> {
        val lvl = level(p, levelId) ?: return p to ""
        val item = lvl.items.firstOrNull { it.id == itemId } ?: return p to ""
        val block = p.findBlock(item.blockId) ?: return p to item.blockId
        if (block.count <= 1) return p to block.id
        val own = block.copy(id = newId(), count = 1, children = emptyList())
        val split = p.mapRoots { r ->
            val parent = r.parentOf(block.id) ?: return@mapRoots r
            r.update(block.id) { it.copy(count = it.count - 1) }.insertAfter(block.id, own)
        }
        return split.withLevel(lvl.id) { l -> l.copy(items = l.items.map { if (it.id == itemId) it.copy(blockId = own.id) else it }) } to own.id
    }

    /** Moves the point of item [itemId] to [circuitId] (another circuit, also on another board); a light leaves its switch. */
    fun moveToCircuit(p: Project, levelId: String, itemId: String, circuitId: String): Project {
        val (split, id) = ownBlock(p, levelId, itemId)
        val moved = Moves.move(split, id, circuitId, Drop.INTO)
        return if (moved == split) p else moved
    }

    /**
     * Places a device on [parentId]: on a circuit as [place] does, on a group (an RCD or a board) with a new circuit
     * from [Macros]. Returns the project, the item and the circuit the device is on.
     */
    fun placeOn(p: Project, levelId: String, parentId: String, type: BlockType, x: Double, y: Double, free: Boolean = false): Triple<Project, PlanItem?, String?> {
        val parent = p.findBlock(parentId) ?: return Triple(p, null, null)
        if (parent.type == BlockType.AUTOMAAT) { val (n, i) = place(p, levelId, parentId, type, x, y, free); return Triple(n, i, parentId) }
        if (BlockType.AUTOMAAT !in BlockType.allowedChildren(parent.type) || type == BlockType.VERDEELBORD) return Triple(p, null, null)
        if (type == BlockType.LAADPAAL) {
            // a charging point gets its own RCD type B beside the main one
            val root = p.rootOf(parentId) ?: return Triple(p, null, null)
            val lvl = level(p, levelId) ?: return Triple(p, null, null)
            val (n, kit) = Macros.insertKit(root, parentId, Macros.Kit.EV)
            val (sx, sy) = if (free) x to y else snap(lvl, type, x, y)
            val charger = kit.walk().first { it.type == BlockType.LAADPAAL }
            val room = roomName(lvl, sx, sy) ?: ""
            val item = PlanItem(blockId = charger.id, x = sx, y = sy, free = free)
            val placed = p.mapRoot(root.id) { n.update(charger.id) { it.copy(room = room) } }.withLevel(lvl.id) { it.copy(items = it.items + item) }
            return Triple(placed, item, kit.children.first().id)
        }
        val k = Macros.circuitFor(type)
        val withCircuit = p.mapRoots { it.insert(parentId, k) }
        val (n, i) = place(withCircuit, levelId, k.id, type, x, y, free)
        return if (i == null) Triple(p, null, null) else Triple(n, i, k.id)
    }

    /** Free placement of an item on or off; back on the wall when it is switched off. */
    fun setFree(p: Project, levelId: String, itemId: String, free: Boolean): Project {
        val lvl = level(p, levelId) ?: return p
        val item = lvl.items.firstOrNull { it.id == itemId } ?: return p
        val n = p.withLevel(lvl.id) { l -> l.copy(items = l.items.map { if (it.id == itemId) it.copy(free = free) else it }) }
        return if (free) n else moveItem(n, levelId, itemId, item.x, item.y)
    }

    // ------------------------------------------------------------------ dragging rooms, doors and windows

    private fun grid(v: Double) = Math.round(v * 20) / 20.0

    /** [v] on the nearest of [lines] within 0.15 m, else on the 5 cm grid. */
    private fun stick(v: Double, lines: List<Double>): Double = lines.minByOrNull { abs(it - v) }?.takeIf { abs(it - v) < 0.15 } ?: grid(v)

    /**
     * Drags [edges] of room [roomId] by ([dx], [dy]) from where they are in [p] (all four edges: the room moves).
     * Edges stick to the walls of the other rooms and to a 5 cm grid; the points in the room go with it (against
     * their wall), doors and windows stay in their walls.
     */
    fun dragRoom(p: Project, levelId: String, roomId: String, edges: Set<WallSide>, dx: Double, dy: Double): Project {
        val lvl = level(p, levelId) ?: return p
        val r = lvl.rooms.firstOrNull { it.id == roomId } ?: return p
        val others = lvl.rooms.filter { it.id != roomId }
        val xs = others.flatMap { listOf(it.x, it.x + it.w) }; val ys = others.flatMap { listOf(it.y, it.y + it.h) }
        var l = r.x; var t = r.y; var rr = r.x + r.w; var b = r.y + r.h
        if (edges.size == 4) {
            // the whole room: the edge closest to another wall decides where it sticks
            val nl = stick(l + dx, xs); val nr = stick(rr + dx, xs)
            val sx = if (abs(nl - (l + dx)) <= abs(nr - (rr + dx)) && nl in xs) nl - l else if (nr in xs) nr - rr else grid(l + dx) - l
            val nt = stick(t + dy, ys); val nb = stick(b + dy, ys)
            val sy = if (abs(nt - (t + dy)) <= abs(nb - (b + dy)) && nt in ys) nt - t else if (nb in ys) nb - b else grid(t + dy) - t
            l += sx; rr += sx; t += sy; b += sy
        } else {
            if (WallSide.W in edges) l = stick(l + dx, xs).coerceAtMost(rr - 0.5)
            if (WallSide.E in edges) rr = stick(rr + dx, xs).coerceAtLeast(l + 0.5)
            if (WallSide.N in edges) t = stick(t + dy, ys).coerceAtMost(b - 0.5)
            if (WallSide.S in edges) b = stick(b + dy, ys).coerceAtLeast(t + 0.5)
        }
        val moved = r.copy(x = l, y = t, w = rr - l, h = b - t).let { m -> m.copy(openings = m.openings.map { it.fitted(m) }) }
        var n = p.withLevel(lvl.id) { lv ->
            lv.copy(
                rooms = lv.rooms.map { if (it.id == roomId) moved else it },
                // points in the room keep their place relative to its walls
                items = lv.items.map { i ->
                    if (!r.contains(i.x, i.y) || Plans.roomAt(lvl, i.x, i.y)?.id != roomId) i
                    else i.copy(x = moved.x + (i.x - r.x) / r.w * moved.w, y = moved.y + (i.y - r.y) / r.h * moved.h)
                },
                // furniture goes along when the whole room moves
                objects = if (edges.size != 4) lv.objects else lv.objects.map { o ->
                    if (!r.contains(o.x + o.w / 2, o.y + o.h / 2)) o else o.copy(x = o.x + moved.x - r.x, y = o.y + moved.y - r.y)
                },
                // the bends of the cables keep their place in the room, like the devices
                cables = lv.cables.map { c -> c.copy(points = c.points.map { b ->
                    if (Plans.roomAt(lvl, b.x, b.y)?.id != roomId) b
                    else b.copy(x = moved.x + (b.x - r.x) / r.w * moved.w, y = moved.y + (b.y - r.y) / r.h * moved.h)
                }) },
            )
        }
        val newLvl = level(n, lvl.id)!!
        n = n.withLevel(lvl.id) { lv ->
            lv.copy(items = lv.items.map { i ->
                val type = n.findBlock(i.blockId)?.type
                if (i.free || type == null || !moved.contains(i.x, i.y)) i
                else snap(newLvl, type, i.x, i.y).let { (x, y) -> i.copy(x = x, y = y) }
            })
        }
        return n
    }

    /** Drags a door or window along its wall ([part] BODY) or one of its ends, by [d] metres along the wall. */
    fun dragOpening(p: Project, levelId: String, roomId: String, openingId: String, part: PlanTarget.Part, d: Double): Project {
        val lvl = level(p, levelId) ?: return p
        val r = lvl.rooms.firstOrNull { it.id == roomId } ?: return p
        val o = r.openings.firstOrNull { it.id == openingId }?.fitted(r) ?: return p
        val len = r.wallLength(o.side)
        val moved = when (part) {
            PlanTarget.Part.BODY -> o.copy(offset = grid(o.offset + d).coerceIn(0.0, maxOf(0.0, len - o.width)))
            PlanTarget.Part.START -> {
                val start = grid(o.offset + d).coerceIn(0.0, o.offset + o.width - 0.3)
                o.copy(offset = start, width = o.offset + o.width - start)
            }
            PlanTarget.Part.END -> o.copy(width = grid(o.width + d).coerceIn(0.3, len - o.offset))
        }
        return p.withLevel(lvl.id) { lv -> lv.copy(rooms = lv.rooms.map { rm ->
            if (rm.id != roomId) rm else rm.copy(openings = rm.openings.map { if (it.id == openingId) moved else it })
        }) }
    }

    /**
     * What is at ([x], [y]) within [tol] metres, for dragging: a point, the end or middle of a door or window, and
     * for the [selectedRoom] its corners, edges and inside. Null: nothing to drag (the view pans).
     */
    fun hit(p: Project, level: PlanLevel, x: Double, y: Double, tol: Double, selectedRoom: String?, selectedObject: String? = null): PlanTarget? {
        level.items.filter { p.findBlock(it.blockId) != null }.minByOrNull { (it.x - x) * (it.x - x) + (it.y - y) * (it.y - y) }
            ?.takeIf { abs(it.x - x) < tol * 1.3 && abs(it.y - y) < tol * 1.3 }?.let { return PlanTarget.Item(it.id) }
        val lockedRooms = level.rooms.filter { it.locked }
        fun objectLocked(o: PlanObject) = o.locked || lockedRooms.any { it.contains(o.x + o.w / 2, o.y + o.h / 2) }
        for (r in level.rooms) for (o0 in r.openings) {
            if (r.locked) continue
            val o = o0.fitted(r)
            val (a, across) = when (o.side) {
                WallSide.N -> x - r.x to y - r.y; WallSide.S -> x - r.x to y - r.y - r.h
                WallSide.W -> y - r.y to x - r.x; WallSide.E -> y - r.y to x - r.x - r.w
            }
            if (abs(across) > tol || a < o.offset - tol || a > o.offset + o.width + tol) continue
            val part = when {
                abs(a - o.offset) < tol * 0.8 -> PlanTarget.Part.START
                abs(a - o.offset - o.width) < tol * 0.8 -> PlanTarget.Part.END
                else -> PlanTarget.Part.BODY
            }
            return PlanTarget.Opening(r.id, o.id, part)
        }
        // the selected object resizes at its edges; any object moves from its inside
        level.objects.firstOrNull { it.id == selectedObject && !objectLocked(it) }?.let { o ->
            // a symbol has no size of its own: it only moves
            val e = if (o.kind == ObjectKind.FURNITURE) edgesAt(x, y, o.x, o.y, o.w, o.h, tol) else emptySet()
            if (e.isNotEmpty()) return PlanTarget.Obj(o.id, e)
        }
        level.objects.lastOrNull { it.contains(x, y) }?.let { return if (objectLocked(it)) null else PlanTarget.Obj(it.id, WallSide.entries.toSet()) }
        val r = level.rooms.firstOrNull { it.id == selectedRoom && !it.locked } ?: return null
        val edges = edgesAt(x, y, r.x, r.y, r.w, r.h, tol)
        if (edges.isNotEmpty()) return PlanTarget.Room(r.id, edges)
        return if (r.contains(x, y)) PlanTarget.Room(r.id, WallSide.entries.toSet()) else null
    }

    /** Fixes ([locked] = true) or frees a room; with [roomId] null every room and every object of the level. */
    fun setLocked(p: Project, levelId: String, roomId: String?, locked: Boolean): Project = p.withLevel(levelId) { l ->
        if (roomId == null) l.copy(rooms = l.rooms.map { it.copy(locked = locked) }, objects = l.objects.map { it.copy(locked = locked) })
        else l.copy(rooms = l.rooms.map { if (it.id == roomId) it.copy(locked = locked) else it })
    }

    /** Fixes or frees one object (furniture). */
    fun setObjectLocked(p: Project, levelId: String, objectId: String, locked: Boolean): Project =
        p.withLevel(levelId) { l -> l.copy(objects = l.objects.map { if (it.id == objectId) it.copy(locked = locked) else it }) }

    // ------------------------------------------------------------------ free objects (furniture)

    /** Adds an object of [preset] centred at ([cx], [cy]). */
    fun addObject(p: Project, levelId: String, preset: ObjectPreset, cx: Double, cy: Double, name: String = preset.nl): Pair<Project, PlanObject?> {
        val lvl = level(p, levelId) ?: return p to null
        val o = PlanObject(name = name, x = grid(cx - preset.w / 2), y = grid(cy - preset.h / 2), w = preset.w, h = preset.h, round = preset.round, wet = preset.wet, kind = preset.kind)
        return p.withLevel(lvl.id) { it.copy(objects = it.objects + o) } to o
    }

    fun updateObject(p: Project, levelId: String, o: PlanObject): Project =
        p.withLevel(levelId) { l -> l.copy(objects = l.objects.map { if (it.id == o.id) o.copy(w = maxOf(0.1, o.w), h = maxOf(0.1, o.h)) else it }) }

    fun removeObject(p: Project, levelId: String, objectId: String): Project =
        p.withLevel(levelId) { l -> l.copy(objects = l.objects.filter { it.id != objectId }) }

    /** Object turned a quarter around its centre. */
    fun rotateObject(p: Project, levelId: String, objectId: String): Project {
        val o = level(p, levelId)?.objects?.firstOrNull { it.id == objectId } ?: return p
        val cx = o.x + o.w / 2; val cy = o.y + o.h / 2
        return updateObject(p, levelId, o.copy(x = grid(cx - o.h / 2), y = grid(cy - o.w / 2), w = o.h, h = o.w))
    }

    /** Drags [edges] of an object (all four: moves it); sticks to walls and the 5 cm grid, at least 10 cm. */
    fun dragObject(p: Project, levelId: String, objectId: String, edges: Set<WallSide>, dx: Double, dy: Double): Project {
        val lvl = level(p, levelId) ?: return p
        val o = lvl.objects.firstOrNull { it.id == objectId } ?: return p
        val xs = lvl.rooms.flatMap { listOf(it.x, it.x + it.w) }; val ys = lvl.rooms.flatMap { listOf(it.y, it.y + it.h) }
        var l = o.x; var t = o.y; var r = o.x + o.w; var b = o.y + o.h
        if (edges.size == 4) {
            val nl = stick(l + dx, xs); val nr = stick(r + dx, xs)
            val sx = if (nl in xs) nl - l else if (nr in xs) nr - r else grid(l + dx) - l
            val nt = stick(t + dy, ys); val nb = stick(b + dy, ys)
            val sy = if (nt in ys) nt - t else if (nb in ys) nb - b else grid(t + dy) - t
            l += sx; r += sx; t += sy; b += sy
        } else {
            if (WallSide.W in edges) l = stick(l + dx, xs).coerceAtMost(r - 0.1)
            if (WallSide.E in edges) r = stick(r + dx, xs).coerceAtLeast(l + 0.1)
            if (WallSide.N in edges) t = stick(t + dy, ys).coerceAtMost(b - 0.1)
            if (WallSide.S in edges) b = stick(b + dy, ys).coerceAtLeast(t + 0.1)
        }
        return updateObject(p, levelId, o.copy(x = l, y = t, w = r - l, h = b - t))
    }

    private fun edgesAt(x: Double, y: Double, l: Double, t: Double, w: Double, h: Double, tol: Double): Set<WallSide> = buildSet {
        if (abs(x - l) < tol && y > t - tol && y < t + h + tol) add(WallSide.W)
        if (abs(x - l - w) < tol && y > t - tol && y < t + h + tol) add(WallSide.E)
        if (abs(y - t) < tol && x > l - tol && x < l + w + tol) add(WallSide.N)
        if (abs(y - t - h) < tol && x > l - tol && x < l + w + tol) add(WallSide.S)
    }

    /** Drops items whose block is gone from the schema (after edits in the block tree), and the cables that went to them. */
    fun prune(p: Project): Project {
        val alive = p.roots.flatMap { r -> r.walk().map { it.id }.toList() }.toSet()
        if (p.plan.levels.all { l -> l.items.all { it.blockId in alive } }) return CableRoutes.clean(p)
        return CableRoutes.clean(p.copy(plan = p.plan.copy(levels = p.plan.levels.map { l -> l.copy(items = l.items.filter { it.blockId in alive }) })))
    }
}
