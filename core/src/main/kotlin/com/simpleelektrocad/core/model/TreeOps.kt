package com.simpleelektrocad.core.model

/** Immutable tree helpers. All functions return a new tree; the receiver is the root. */

fun Block.find(id: String): Block? {
    if (this.id == id) return this
    for (c in children) c.find(id)?.let { return it }
    return null
}

fun Block.parentOf(id: String): Block? {
    if (children.any { it.id == id }) return this
    for (c in children) c.parentOf(id)?.let { return it }
    return null
}

/** Ancestors of [id], from the root down to (excluding) the node itself. Empty if not found or root. */
fun Block.ancestorsOf(id: String): List<Block> {
    fun go(node: Block, acc: List<Block>): List<Block>? {
        if (node.id == id) return acc
        for (c in node.children) go(c, acc + node)?.let { return it }
        return null
    }
    return go(this, emptyList()) ?: emptyList()
}

/** Depth-first, pre-order traversal including the receiver. */
fun Block.walk(): Sequence<Block> = sequence {
    yield(this@walk)
    for (c in children) yieldAll(c.walk())
}

/** All descendants (excluding the receiver). */
fun Block.descendants(): Sequence<Block> = children.asSequence().flatMap { it.walk() }

fun Block.update(id: String, f: (Block) -> Block): Block =
    if (this.id == id) f(this) else copy(children = children.map { it.update(id, f) })

fun Block.remove(id: String): Block =
    copy(children = children.filter { it.id != id }.map { it.remove(id) })

/** Inserts [child] below [parentId] at [index] (-1 = append). */
fun Block.insert(parentId: String, child: Block, index: Int = -1): Block = update(parentId) { p ->
    val list = p.children.toMutableList()
    if (index < 0 || index > list.size) list.add(child) else list.add(index, child)
    p.copy(children = list)
}

/** Inserts [child] as the next sibling of [siblingId]. */
fun Block.insertAfter(siblingId: String, child: Block): Block {
    val parent = parentOf(siblingId) ?: return this
    val idx = parent.children.indexOfFirst { it.id == siblingId }
    return insert(parent.id, child, idx + 1)
}

/** Moves node [id] below [newParentId]. No-op if that would create a cycle. */
fun Block.move(id: String, newParentId: String, index: Int = -1): Block {
    val node = find(id) ?: return this
    if (node.find(newParentId) != null) return this
    return remove(id).insert(newParentId, node, index)
}

/** Moves a node up/down among its siblings. */
fun Block.shift(id: String, delta: Int): Block {
    val parent = parentOf(id) ?: return this
    val list = parent.children.toMutableList()
    val i = list.indexOfFirst { it.id == id }
    val j = (i + delta).coerceIn(0, list.lastIndex)
    if (i == j) return this
    val n = list.removeAt(i)
    list.add(j, n)
    return update(parent.id) { it.copy(children = list) }
}

/** Gives every node in a subtree a fresh id (used when duplicating). */
fun Block.withNewIds(): Block = copy(id = newId(), children = children.map { it.withNewIds() })

/** Duplicates node [id] right after itself. */
fun Block.duplicate(id: String): Block {
    val n = find(id) ?: return this
    if (n.id == this.id) return this
    return insertAfter(id, n.withNewIds())
}

fun Block.circuits(): List<Block> = walk().filter { it.type == BlockType.AUTOMAAT }.toList()

/** Descendants that belong to this circuit/board itself: does not enter sub-boards (verdeelbord). */
fun Block.localDescendants(): Sequence<Block> = children.asSequence().flatMap { c ->
    if (c.type == BlockType.VERDEELBORD) sequenceOf(c) else sequenceOf(c) + c.localDescendants()
}

/** Number of socket outlets on this circuit (sub-boards excluded). */
fun Block.socketCount(): Int = localDescendants().filter { it.type == BlockType.STOPCONTACT }.sumOf { it.count }

fun Block.lightCount(): Int = localDescendants().filter { it.type.isLight }.sumOf { it.count }

/** Consumers on this circuit (sub-boards excluded). */
fun Block.consumers(): List<Block> = localDescendants().filter { it.type.isConsumer }.toList()

/** All consumers in the whole subtree, sub-boards included. */
fun Block.allConsumers(): List<Block> = descendants().filter { it.type.isConsumer }.toList()

/** Rooms served by this circuit (non blank, distinct). */
fun Block.rooms(): List<String> = (listOf(room) + localDescendants().map { it.room }).filter { it.isNotBlank() }.distinct()

/** True if this circuit feeds a sub-board. */
fun Block.feedsBoard(): Boolean = children.any { it.type == BlockType.VERDEELBORD }

/** An RCD that serves only a charging point or a source: nothing else belongs behind it, and it is not the main RCD. */
fun Block.isKitRcd(): Boolean = type == BlockType.DIFFERENTIEEL &&
    allConsumers().let { l -> l.isNotEmpty() && l.all { it.type == BlockType.LAADPAAL || it.type.isSource } }
