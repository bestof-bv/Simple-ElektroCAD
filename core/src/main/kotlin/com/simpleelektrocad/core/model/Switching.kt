package com.simpleelektrocad.core.model

/**
 * Which switch works which lights, kept right by itself: two-way switches find their partner, a new switch takes the
 * lights of its room that have none yet, and a device can become another type without losing its place and its links.
 *
 * A two-way circuit is a chain in the tree: two-way switch → intermediate switches → two-way switch → the lights.
 */
object Switching {
    private class Chain(val head: Block) {
        val switches: List<Block> = chainOf(head)
        val ids = switches.map { it.id }.toSet()
        val loads: List<Block> = switches.flatMap { s -> s.children.filter { !it.type.isMultiWay } }
        val twoWay = switches.count { it.type == BlockType.WISSELSCHAKELAAR }
        val rooms = switches.map { it.room }.filter { it.isNotBlank() }.toSet()
    }

    private fun chainOf(b: Block): List<Block> = listOf(b) + b.children.filter { it.type.isMultiWay }.flatMap(::chainOf)

    /** The chain [id] is in; null for anything but a two-way or intermediate switch. */
    private fun chain(root: Block, id: String): Chain? {
        val b = root.find(id)?.takeIf { it.type.isMultiWay } ?: return null
        return Chain(root.ancestorsOf(id).takeLastWhile { it.type.isMultiWay }.firstOrNull() ?: b)
    }

    private fun circuitOf(root: Block, id: String): Block? = root.ancestorsOf(id).lastOrNull { it.type == BlockType.AUTOMAAT }

    /** The other chains on the circuit of [c]. */
    private fun others(root: Block, c: Chain): List<Chain> = circuitOf(root, c.head.id)?.localDescendants().orEmpty()
        .filter { it.type.isMultiWay && it.id !in c.ids && root.parentOf(it.id)?.type?.isMultiWay != true }.map(::Chain).toList()

    /** One chain in the right order: two-way switches at the ends, the lights behind the last one. */
    private fun build(switches: List<Block>, loads: List<Block>): Block {
        val ends = switches.filter { it.type == BlockType.WISSELSCHAKELAAR }
        val middle = switches.filter { it.type != BlockType.WISSELSCHAKELAAR }
        val order = ends.take(1) + middle + ends.drop(1)
        // without a second two-way switch the lights wait at the first one: an intermediate switch carries none
        val carrier = if (ends.size >= 2) order.last() else order.first()
        var below: Block? = null
        for (s in order.asReversed()) below = s.copy(children = listOfNotNull(below) + if (s.id == carrier.id) loads else emptyList())
        return below!!
    }

    /** Every two-way circuit of the tree in the right order. Returns an equal tree when nothing is wrong. */
    fun tidy(b: Block): Block {
        if (b.type.isMultiWay) {
            val c = Chain(b)
            // three two-way switches or an intermediate one alone: no way to know what was meant, the check reports it
            if (c.twoWay in 1..2 && c.switches.size > 1) return build(c.switches, c.loads.map(::tidy))
        }
        return if (b.children.isEmpty()) b else b.copy(children = b.children.map(::tidy))
    }

    fun tidy(p: Project): Project = p.mapRoots(::tidy).let { if (it == p) p else it }

    /**
     * Links the two-way or intermediate switch [id] with the chain on its circuit that waits for it: one of the same
     * room first. Two switches that both have lights already, in different rooms, stay apart.
     */
    fun join(root: Block, id: String): Block {
        val own = chain(root, id) ?: return root
        val me = root.find(id)!!
        val open = others(root, own).filter {
            if (me.type == BlockType.KRUISSCHAKELAAR) own.switches.size == 1 && it.twoWay > 0
            else own.twoWay == 1 && it.twoWay == 1 && (it.rooms.any { r -> r in own.rooms } || it.loads.isEmpty() || own.loads.isEmpty())
        }
        val other = open.firstOrNull { it.rooms.any { r -> r in own.rooms } } ?: open.firstOrNull() ?: return root
        // the chain stays where the lights are, so their numbers do not jump
        val (stay, go) = if (other.loads.isEmpty() && own.loads.isNotEmpty()) own to other else other to own
        val named = go.switches.map { s -> if (s.room.isBlank() && s.id == id) s.copy(room = stay.rooms.firstOrNull() ?: "") else s }
        val whole = build(stay.switches + named, stay.loads + go.loads)
        val parent = root.parentOf(stay.head.id) ?: return root
        return root.remove(go.head.id).update(parent.id) { p -> p.copy(children = p.children.map { if (it.id == stay.head.id) whole else it }) }
    }

    /** A switch without lights takes the lights of its room that no switch works yet. */
    fun adopt(root: Block, id: String): Block {
        val sw = root.find(id)?.takeIf { it.type.isSwitch } ?: return root
        val c = chain(root, id)
        if (c != null && c.twoWay == 0) return root
        if ((c?.loads ?: sw.children).isNotEmpty()) return root
        val rooms = c?.rooms ?: setOf(sw.room).filter { it.isNotBlank() }.toSet()
        val lights = circuitOf(root, id)?.children.orEmpty()
            .filter { it.type.isLight && it.room in rooms && it.type in BlockType.allowedChildren(BlockType.SCHAKELAAR) }
        if (lights.isEmpty()) return root
        return tidy(lights.fold(root) { r, l -> r.remove(l.id).insert(c?.head?.id ?: id, l) })
    }

    // ------------------------------------------------------------------ another type

    private val switches = listOf(BlockType.SCHAKELAAR, BlockType.WISSELSCHAKELAAR, BlockType.KRUISSCHAKELAAR, BlockType.DIMMER,
        BlockType.DRUKKNOP, BlockType.BEWEGINGSMELDER)
    private val lights = listOf(BlockType.LICHTPUNT, BlockType.WANDLICHTPUNT, BlockType.TL_ARMATUUR, BlockType.PROJECTOR, BlockType.NOODVERLICHTING)
    private val devices = BlockType.consumers.filter { !it.isSource && !it.isLight && it != BlockType.LAADPAAL }

    /** The types [b] can become where it stands, its own included; empty when its type is fixed (breakers, sources, a charger). */
    fun choices(p: Project, b: Block): List<BlockType> {
        val family = listOf(switches, lights, devices).firstOrNull { b.type in it } ?: return emptyList()
        val root = p.rootOf(b.id) ?: return emptyList()
        if (family === switches) {
            // an intermediate switch only makes sense beside a two-way switch on the same circuit
            val pair = circuitOf(root, b.id)?.localDescendants().orEmpty().any { it.type == BlockType.WISSELSCHAKELAAR && it.id != b.id }
            return family.filter { it != BlockType.KRUISSCHAKELAAR || pair || b.type == it }
        }
        val allowed = root.parentOf(b.id)?.let { BlockType.allowedChildren(it.type) } ?: return emptyList()
        return family.filter { it in allowed || it == b.type }
    }

    /** [b] as a [type]: what only the old type had is cleared. */
    fun retyped(b: Block, type: BlockType): Block = if (type == b.type) b else b.copy(
        type = type, powerW = null,
        outlets = if (type == BlockType.STOPCONTACT) b.outlets else 1,
        splashProof = type == BlockType.STOPCONTACT && b.splashProof,
        smart = if (type.canBeSmart) b.smart else emptyList(),
    )

    /** Block [id] becomes a [type]; it keeps its id, so its place on the plan, and the switches and lights around it follow. */
    fun setType(root: Block, id: String, type: BlockType): Block {
        val b = root.find(id)?.takeIf { it.type != type } ?: return root
        if (!type.isSwitch || !b.type.isSwitch) return root.update(id) { retyped(it, type) }
        val c = chain(root, id)
        if (type.isMultiWay) {
            val loads = b.children
            var r = root.update(id) { retyped(it, type) }
            r = if (type == BlockType.KRUISSCHAKELAAR && c == null) {
                // its lights go along to the chain it joins; without one it cannot be an intermediate switch
                val joined = join(r, id)
                if (joined == r) return root
                joined.takeIf { j -> loads.all { l -> j.find(l.id) != null } } ?: return root
            } else join(tidy(r), id)
            return adopt(tidy(r), id)
        }
        // an ordinary switch leaves its chain; the lights stay with a pair that is still complete, else they come along
        if (c == null || c.switches.size == 1) return adopt(root.update(id) { retyped(it, type) }, id)
        val rest = c.switches.filter { it.id != id }
        val pair = rest.count { it.type == BlockType.WISSELSCHAKELAAR } >= 2
        val single = retyped(b, type).copy(children = if (pair) emptyList() else c.loads)
        val left = if (rest.any { it.type == BlockType.WISSELSCHAKELAAR }) listOf(build(rest, if (pair) c.loads else emptyList()))
            else rest.map { it.copy(children = emptyList()) }
        val parent = root.parentOf(c.head.id) ?: return root
        return root.update(parent.id) { p ->
            p.copy(children = p.children.flatMap { if (it.id != c.head.id) listOf(it) else if (pair) left + single else listOf(single) + left })
        }
    }

    fun setType(p: Project, id: String, type: BlockType): Project {
        val root = p.rootOf(id) ?: return p
        return p.mapRoot(root.id) { setType(it, id, type) }
    }

    /** The point of a plan item becomes a [type]: only this point when its block has several. */
    fun setItemType(p: Project, levelId: String, itemId: String, type: BlockType): Project {
        val (split, id) = Plans.ownBlock(p, levelId, itemId)
        val n = setType(split, id, type)
        if (n.findBlock(id)?.type != type) return p
        // a wall light goes to the wall, a ceiling light may stay
        val item = Plans.level(n, levelId)?.items?.firstOrNull { it.id == itemId } ?: return n
        return Plans.moveItem(n, levelId, itemId, item.x, item.y)
    }

    /** Adds [b] below [parentId] in the schema: it takes the room of its switch and finds its partner and its lights. */
    fun add(root: Block, parentId: String, b: Block): Block {
        val room = b.room.ifBlank { root.find(parentId)?.takeIf { it.type.isSwitch }?.room ?: "" }
        val r = tidy(root.insert(parentId, b.copy(room = room)))
        return if (b.type.isSwitch) adopt(join(r, b.id), b.id) else r
    }

    /** Deletes block [id] with all below it; a switch of a two-way circuit goes alone, the others keep the lights. */
    fun delete(root: Block, id: String): Block {
        val c = chain(root, id)
        return if (c == null || c.switches.size < 2) root.remove(id) else tidy(Plans.removeKeepingChildren(root, id))
    }
}
