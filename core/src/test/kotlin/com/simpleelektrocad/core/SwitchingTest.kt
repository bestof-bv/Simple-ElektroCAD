package com.simpleelektrocad.core

import com.simpleelektrocad.core.model.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Two-way switches, lights and their numbers find each other, whatever the order of the edits. */
class SwitchingTest {
    private val S = BlockType.SCHAKELAAR
    private val W = BlockType.WISSELSCHAKELAAR
    private val K = BlockType.KRUISSCHAKELAAR
    private val L = BlockType.LICHTPUNT
    private fun b(t: BlockType, room: String = "Living", vararg c: Block) = Block.create(t).copy(room = room, children = c.toList())
    private fun root(vararg c: Block) = Block.create(BlockType.AANSLUITING).copy(children = listOf(Block.create(BlockType.AUTOMAAT).copy(children = c.toList())))
    private fun Block.circuit() = children.single()
    private fun shape(b: Block): String = b.type.sign + if (b.children.isEmpty()) "" else b.children.joinToString(",", "[", "]") { shape(it) }
    private val BlockType.sign get() = when (this) { S -> "S"; W -> "W"; K -> "K"; L -> "L"; else -> name }
    private fun shape(r: Block, circuit: Boolean) = r.circuit().children.joinToString(" ") { shape(it) }
    private fun numbers(r: Block) = Numbering.compute(r).let { n -> r.circuit().descendants().filter { it.type.isSwitch }.map { n[it.id] }.toList() }

    @Test
    fun secondTwoWaySwitchFromTheSchemaTakesTheLights() {
        val first = b(W, "Living", b(L), b(L))
        val r = root(first)
        val second = b(W, "")
        // under the first switch, and beside it on the circuit: the same result
        for (parent in listOf(first.id, r.circuit().id)) {
            val n = Switching.add(r, parent, second)
            assertEquals("W[W[L,L]]", shape(n, true))
            assertEquals(listOf<String?>("A.1–2", "A.1–2"), numbers(n))
            assertEquals("Living", n.find(second.id)!!.room)
        }
        // the state on the user's tablet: an empty second switch before the lights
        val broken = root(b(W, "Living", b(W), b(L), b(L)))
        assertEquals("W[W[L,L]]", shape(Switching.tidy(broken), true))
        assertEquals(listOf<String?>("A.1–2", "A.1–2"), numbers(broken))
    }

    @Test
    fun ordinarySwitchBecomesTwoWayAndFindsItsPartner() {
        val sw = b(S, "Living", b(L), b(L)); val open = b(W, "Living")
        val r = Switching.setType(root(b(S, "Keuken", b(L, "Keuken")), sw, open), sw.id, W)
        assertEquals("S[L] W[W[L,L]]", shape(r, true))
        assertEquals(listOf<String?>("A.1", "A.2–3", "A.2–3"), numbers(r))
        // and back: it keeps the lights, the other one is alone again
        assertEquals("S[L] S[L,L] W", shape(Switching.setType(r, sw.id, S), true))
        // two rooms with lights of their own are not one circuit of lights
        val hall = root(b(W, "Hal", b(L, "Hal")), sw)
        assertEquals("W[L] W[L,L]", shape(Switching.setType(hall, sw.id, W), true))
    }

    @Test
    fun intermediateSwitch() {
        val third = b(S, "Living")
        val r = root(b(W, "Living", b(W, "Living", b(L))), third)
        assertTrue(K in Switching.choices(Project(root = r), third))
        val k = Switching.setType(r, third.id, K)
        assertEquals("W[K[W[L]]]", shape(k, true))
        assertEquals("W[W[L]] S", shape(Switching.setType(k, third.id, S), true))
        // an ordinary switch with lights of its own brings them along
        val own = b(S, "Living", b(L))
        assertEquals("W[K[W[L,L]]]", shape(Switching.setType(root(b(W, "Living", b(W, "Living", b(L))), own), own.id, K), true))
        // without a two-way switch there is nothing to stand between
        val alone = root(own)
        assertTrue(K !in Switching.choices(Project(root = alone), own))
        assertEquals(alone, Switching.setType(alone, own.id, K))
    }

    @Test
    fun deletingOneSwitchOfAPairKeepsTheLights() {
        val last = b(W, "Living", b(L), b(L)); val first = b(W, "Living", last)
        assertEquals("W[L,L]", shape(Switching.delete(root(first), last.id), true))
        assertEquals("W[L,L]", shape(Switching.delete(root(first), first.id), true))
    }

    @Test
    fun replacedSwitchOnThePlanTakesTheLightsOfItsRoom() {
        var p = Plans.addLevel(Project(root = root()), "Gelijkvloers")
        val lvl = p.plan.levels.single().id; val circuit = p.root.circuit().id
        p = Plans.addRoom(p, lvl, "Living", 6.0, 4.0).first
        fun put(t: BlockType, x: Double, y: Double): PlanItem { val (n, i) = Plans.place(p, lvl, circuit, t, x, y); p = n; return i!! }
        val old = put(S, 0.1, 2.0); put(L, 2.0, 2.0); put(L, 4.0, 2.0)
        p = Plans.removeItem(p, lvl, old.id)
        assertEquals("L L", shape(p.root, true))
        put(W, 0.1, 2.0)
        assertEquals("W[L,L]", shape(p.root, true))
        val second = put(W, 5.9, 2.0)
        assertEquals("W[W[L,L]]", shape(p.root, true))
        assertEquals(listOf<String?>("A.1–2", "A.1–2"), numbers(p.root))
        // one light becomes a wall light: it goes to the wall and stays with its switches
        val lamp = p.plan.levels.single().items.first { p.findBlock(it.blockId)!!.type == L }
        p = Switching.setItemType(p, lvl, lamp.id, BlockType.WANDLICHTPUNT)
        assertEquals("W[W[WANDLICHTPUNT,L]]", shape(p.root, true))
        assertTrue(p.plan.levels.single().items.first { it.id == lamp.id }.let { it.y < 1 || it.y > 3 || it.x < 1 })
        assertEquals(1, Plans.placedCount(p, second.blockId))
    }

    @Test
    fun otherDevices() {
        val socket = b(BlockType.STOPCONTACT, "Keuken").copy(outlets = 2, splashProof = true)
        val r = root(socket)
        val c = Switching.choices(Project(root = r), socket)
        assertTrue(BlockType.OVEN in c && L !in c && BlockType.LAADPAAL !in c && BlockType.ZONNEPANELEN !in c)
        val oven = Switching.setType(r, socket.id, BlockType.OVEN).find(socket.id)!!
        assertEquals(listOf(BlockType.OVEN, 1, false, "Keuken"), listOf(oven.type, oven.outlets, oven.splashProof, oven.room))
        // behind a switch only what a switch may work
        val fan = b(BlockType.VENTILATIE); assertEquals(setOf(BlockType.STOPCONTACT, BlockType.VENTILATIE), Switching.choices(Project(root = root(b(S, "", fan))), fan).toSet())
        assertTrue(Switching.choices(Project(root = r), r.circuit()).isEmpty())
        for (e in Examples.all) e.build().let { assertEquals(it, Switching.tidy(it), e.title) }
    }
}
