package com.simpleelektrocad.core

import com.simpleelektrocad.core.ai.Description
import com.simpleelektrocad.core.ai.TextParser
import com.simpleelektrocad.core.model.*
import com.simpleelektrocad.core.render.EplanLayout
import com.simpleelektrocad.core.render.PlanLayout
import com.simpleelektrocad.core.render.Shape
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlanLockAndSupplyTest {
    private val house = Examples.all[3].build()
    private val level = house.plan.levels.single()
    private fun hit(p: Project, x: Double, y: Double, room: String? = null) =
        Plans.hit(p, p.plan.levels.single(), x, y, 0.1, selectedRoom = room)

    @Test fun lockedRoomKeepsItselfItsOpeningsAndItsFurnitureInPlace() {
        val bedroom = level.rooms.first { it.name == "Slaapkamer" }
        // free: the bed, a window and the selected room can be dragged
        assertTrue(hit(house, 2.0, 5.95) is PlanTarget.Obj)
        assertTrue(hit(house, 0.0, 5.2) is PlanTarget.Opening)
        assertTrue(hit(house, 0.6, 3.9, bedroom.id) is PlanTarget.Room)
        val p = Plans.setLocked(house, level.id, bedroom.id, true)
        assertNull(hit(p, 2.0, 5.95)); assertNull(hit(p, 0.0, 5.2)); assertNull(hit(p, 0.6, 3.9, bedroom.id))
        // devices stay movable, other rooms are not affected
        val socket = level.items.first { bedroom.contains(it.x, it.y) }
        assertTrue(hit(p, socket.x, socket.y) is PlanTarget.Item)
        assertTrue(hit(p, 2.0, 2.0) is PlanTarget.Obj)
        val all = Plans.setLocked(house, level.id, null, true)
        assertNull(hit(all, 2.0, 2.0))
        assertEquals(house.plan, Plans.setLocked(all, level.id, null, false).plan)
    }

    @Test fun pickerGroupsEveryPlaceableDevice() {
        val types = Plans.placeable + BlockType.VERDEELBORD
        val groups = PaletteGroup.of(types)
        assertEquals(types.toSet(), groups.flatMap { it.second }.map { it.type }.toSet())
        assertEquals(listOf(1, 2, 3, 4, 1), groups.first().second.map { it.outlets })
        for (t in BlockType.entries) for ((_, vs) in PaletteGroup.of(BlockType.allowedChildren(t))) assertTrue(vs.isNotEmpty())
        assertEquals(BlockType.entries.toSet() - BlockType.AANSLUITING, PaletteGroup.entries.flatMap { g -> g.variants.map { it.type } }.toSet())
    }

    @Test fun multipleSocketIsOnePoint() {
        val k = Block.create(BlockType.AUTOMAAT).copy(children = List(8) { Variant(BlockType.STOPCONTACT, 3).create() })
        assertEquals(8, k.socketCount())
        fun part(t: String) = TextParser.parse(t).parts.single().let { it.count to it.outlets }
        assertEquals(1 to 2, part("Keuken: dubbel stopcontact"))
        assertEquals(3 to 2, part("Кухня: 3 двойные розетки"))
        assertEquals(2 to 3, part("Cuisine : 2 prises triples"))
        assertEquals(4 to 1, part("Kitchen: 4 sockets"))
        val r = Description.apply(Project(), TextParser.parse("Keuken: 4 stopcontacten, 2 dubbele stopcontacten").parts)
        val s = r.root.walk().filter { it.type == BlockType.STOPCONTACT }.toList()
        assertEquals(6, s.sumOf { it.count }); assertEquals(2, s.filter { it.outlets == 2 }.sumOf { it.count })
        // the same text again changes nothing
        val again = Description.apply(Project(root = r.root), TextParser.parse("Keuken: 4 stopcontacten, 2 dubbele stopcontacten").parts)
        assertEquals(2, again.root.walk().filter { it.outlets == 2 }.sumOf { it.count })
    }

    @Test fun schemaShowsMainBreakerMeterAndEarthing() {
        val sheet = EplanLayout().layout(house)[1].shapes.filterIsInstance<Shape.Text>()
        val y = { t: String -> assertNotNull(sheet.firstOrNull { it.text == t }, t).y }
        // from the grid upwards: main breaker, meter, first RCD
        assertTrue(y("NET") > y("Hoofdautomaat") && y("Hoofdautomaat") > y("kWh") && y("kWh") > y("-FD1"))
        y("Aardingsonderbreker"); y("Aardelektrode")
        assertTrue(sheet.any { it.text.contains("Ra = 22 Ω") })
        val plan = PlanLayout().layout(house, level).shapes.filterIsInstance<Shape.Text>().map { it.text }
        assertTrue(plan.any { it.startsWith("Aardelektrode Ra = 22 Ω") } && "Aardingsonderbreker" in plan && "Teller" in plan)
    }

    @Test fun everyWayOfLayingHasItsOwnMarks() {
        fun marks(m: String?): Set<Shape> {
            val k = Block.create(BlockType.AUTOMAAT).copy(id = "k", installMethod = m, children = listOf(Block(id = "s", type = BlockType.STOPCONTACT)))
            val d = Project.defaultRoot().let { r -> r.copy(id = "r", children = listOf(r.children[0].copy(id = "d", children = listOf(k)))) }
            return EplanLayout().layout(Project(root = d), covers = false, extras = false).first().shapes.toSet()
        }
        val all = Standards.InstallMethod.entries.map { marks(it.name) }
        assertEquals(all.size, all.toSet().size)
        assertEquals(marks("BUIS"), marks(null))
    }
}
