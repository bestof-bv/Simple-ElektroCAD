package com.simpleelektrocad.core

import com.simpleelektrocad.core.calc.Calculations
import com.simpleelektrocad.core.io.ProjectJson
import com.simpleelektrocad.core.model.*
import com.simpleelektrocad.core.render.EplanLayout
import com.simpleelektrocad.core.render.PlanLayout
import com.simpleelektrocad.core.render.Shape
import com.simpleelektrocad.core.report.Bom
import com.simpleelektrocad.core.rules.RuleEngine
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CableRoutesTest {
    private val circuit = Block.create(BlockType.AUTOMAAT).copy(ampere = 20, cableSection = 2.5, cableType = "XVB")
    private val other = Block.create(BlockType.AUTOMAAT).copy(ampere = 16, cableSection = 1.5, cableType = "XVB")

    /** One room of 10 × 8 m, the board at (1, 1), sockets of the circuit at (6, 1) and (6, 5); cables at socket height. */
    private fun project(height: Double = 0.0): Project {
        val root = Block.create(BlockType.AANSLUITING).copy(ampere = 40, children = listOf(circuit, other))
        var p = Plans.addLevel(Project(root = root), "Gelijkvloers")
        val l = p.plan.levels.single().id
        p = Plans.addRoom(p, l, "Berging", 10.0, 8.0).first
        p = Plans.place(p, l, circuit.id, BlockType.VERDEELBORD, 1.0, 1.0, free = true).first
        p = Plans.place(p, l, circuit.id, BlockType.STOPCONTACT, 6.0, 1.0, free = true).first
        p = Plans.place(p, l, circuit.id, BlockType.STOPCONTACT, 6.0, 5.0, free = true).first
        p = Plans.place(p, l, other.id, BlockType.STOPCONTACT, 9.0, 7.0, free = true).first
        return p.copy(plan = p.plan.copy(cabling = CableSettings(routeHeightM = height)))
    }
    private val Project.level get() = plan.levels.single()
    private fun Project.item(x: Double, y: Double) = level.items.first { abs(it.x - x) < 0.01 && abs(it.y - y) < 0.01 }
    private fun near(a: Double, b: Double) = assertTrue(abs(a - b) < 0.11, "$a ≠ $b")

    @Test fun autoRouteMeasuresTheFarthestPointAndTheWholeCable() {
        val q = project()
        val p = CableRoutes.auto(q, q.level.id, circuit.id)
        val m = assertNotNull(CableRoutes.measure(p, circuit.id))
        // 5 m along + 4 m down; 1,50 m to the board, 0,25 m at each socket (in and out at the first one)
        near(5.0 + 4.0 + 1.5 + 3 * 0.25, m.farthestM)
        assertEquals(m.farthestM, m.totalM)
        near(m.totalM * 1.1, m.orderM)
        assertEquals(0, m.missing)
        // routing again replaces the runs
        assertEquals(p.level.cables.size, CableRoutes.auto(p, p.level.id, circuit.id).level.cables.size)
    }

    @Test fun aBranchCountsForTheTotalNotForTheFarthestPoint() {
        var p = project()
        val l = p.level.id
        val (p1, run) = assertNotNull(CableRoutes.extend(p, l, circuit.id, null, 0.0, 0.0, p.item(6.0, 1.0).id))
        // half way a branch straight down to the second socket's height, then to it
        assertEquals(1, CableRoutes.measure(p1, circuit.id)!!.missing)
        val (p2, branch) = assertNotNull(CableRoutes.extend(p1, l, circuit.id, null, 3.0, 1.05))
        assertTrue(run != branch)
        val (p3, _) = assertNotNull(CableRoutes.extend(p2, l, circuit.id, branch, 0.0, 0.0, p.item(6.0, 5.0).id))
        val m = CableRoutes.measure(p3, circuit.id)!!
        assertEquals(0, m.missing)
        near(2.0 + 3.0 + 4.0 + 1.5 + 0.25, m.farthestM)
        near(5.0 + 7.0 + 1.5 + 0.25 + 0.25, m.totalM)
        // a device of another circuit is refused
        assertNull(CableRoutes.extend(p, l, circuit.id, null, 0.0, 0.0, p.item(9.0, 7.0).id))
        p = CableRoutes.removeAll(p3, l, circuit.id)
        assertNull(CableRoutes.measure(p, circuit.id))
    }

    @Test fun bendsCanBeMovedAndCablesFollowTheirDevices() {
        val q = project(); val l = q.level.id
        val p = CableRoutes.auto(q, l, circuit.id)
        val before = CableRoutes.measure(p, circuit.id)!!.farthestM
        val hit = assertNotNull(CableRoutes.hit(p.level, circuit.id, 3.5, 1.05, 0.2))
        assertTrue(hit.insert)
        val bent = CableRoutes.moveBend(CableRoutes.insert(p, l, hit.cableId, hit.index, 3.5, 1.0), l, hit.cableId, hit.index, 3.5, 3.0)
        assertTrue(CableRoutes.measure(bent, circuit.id)!!.farthestM > before + 1)
        // a device takes its cable along, and is not moved by dragging the cable
        val moved = Plans.moveItem(p, l, p.item(6.0, 5.0).id, 6.0, 7.0)
        near(before + 2, CableRoutes.measure(moved, circuit.id)!!.farthestM)
        // the last point comes off again
        val run = p.level.cables.first { c -> c.points.last().itemId == p.item(6.0, 5.0).id }
        assertEquals(1, CableRoutes.measure(CableRoutes.removeLast(p, l, run.id), circuit.id)!!.missing)
    }

    @Test fun cablesGoWithTheSchema() {
        val q = project(); val l = q.level.id
        val p = CableRoutes.auto(q, l, circuit.id)
        // a socket removed from the plan: its end of the cable goes too
        val less = Plans.prune(Plans.removeItem(p, l, p.item(6.0, 5.0).id))
        near(5.0 + 1.5 + 0.25, CableRoutes.measure(less, circuit.id)!!.farthestM)
        // the circuit removed: no cable left
        val none = Plans.prune(p.mapRoots { it.remove(circuit.id) })
        assertTrue(none.level.cables.isEmpty())
        assertEquals(p, ProjectJson.decode(ProjectJson.encode(p)))
    }

    @Test fun storeysAddTheRiser() {
        var p = project(); val l = p.level.id
        p = Plans.addLevel(p, "Verdieping")
        val up = p.plan.levels.last().id
        p = Plans.addRoom(p, up, "Zolder", 10.0, 8.0).first
        p = Plans.place(p, up, circuit.id, BlockType.STOPCONTACT, 4.0, 1.0, free = true).first
        p = CableRoutes.auto(CableRoutes.auto(p, l, circuit.id), up, circuit.id)
        val m = CableRoutes.measure(p, circuit.id)!!
        assertEquals(0, m.missing)
        val ground = CableRoutes.measure(CableRoutes.removeAll(p, up, circuit.id), circuit.id)!!
        near(ground.totalM + p.plan.cabling.storeyM + 3.0 + 0.25, m.totalM)
    }

    @Test fun lengthOfThePlanControlsTheSchema() {
        val q = project(height = 2.5); val l = q.level.id
        val p = CableRoutes.auto(q, l, circuit.id)
        val m = CableRoutes.measure(p, circuit.id)!!
        // no length given: the calculation takes the plan
        assertEquals(m.farthestM, Calculations.analyze(p).first { it.circuitId == circuit.id }.lengthM)
        assertTrue(RuleEngine.check(p).none { it.ruleId == "CABLE_LENGTH" })
        // too short in the schema: a warning whose fix takes the length over
        fun with(len: Double) = p.mapRoots { r -> r.update(circuit.id) { it.copy(cableLengthM = len) } }
        val f = RuleEngine.check(with(3.0)).single { it.ruleId == "CABLE_LENGTH" }
        assertEquals(m.farthestM, f.fix!!.apply(with(3.0).root).find(circuit.id)!!.cableLengthM)
        assertTrue(RuleEngine.check(with(m.farthestM + 5)).none { it.ruleId == "CABLE_LENGTH" })
        // the material list counts all runs with the reserve
        assertEquals(m.orderM, Bom.of(p).first { it.description.startsWith("Kabel XVB") && "G2,5" in it.description }.qty)
    }

    @Test fun longestCableIsWhereTheChecksTurn() {
        val p = Examples.all[3].build()
        for (c in Calculations.analyze(p)) {
            val max = assertNotNull(c.maxLengthM)
            fun at(len: Double) = Calculations.analyze(p.mapRoots { r -> r.update(c.circuitId) { it.copy(cableLengthM = len) } }).first { it.circuitId == c.circuitId }
            assertTrue(at(max - 0.1).let { it.dropOk && it.tripOk }, c.name)
            assertTrue(at(max + 0.1).let { !it.dropOk || !it.tripOk }, c.name)
        }
    }

    // ------------------------------------------------------------------ names of the circuits

    @Test fun circuitNameSaysWhatHangsOnIt() {
        fun k(label: String, vararg c: Block) = Block.create(BlockType.AUTOMAAT).copy(label = label, children = c.toList())
        fun d(t: BlockType, room: String, n: Int = 1) = Block.create(t).copy(room = room, count = n)
        assertEquals("Stopcontacten keuken", k("", d(BlockType.STOPCONTACT, "Keuken", 4)).circuitName())
        assertEquals("Stopcontacten keuken", k("Keuken", d(BlockType.STOPCONTACT, "Keuken", 4)).circuitName())
        assertEquals("Stopcontact + verlichting badkamer", k("", d(BlockType.STOPCONTACT, "Badkamer"), d(BlockType.LICHTPUNT, "Badkamer", 2)).circuitName())
        assertEquals("Verlichting living, hal e.a.", k("", d(BlockType.LICHTPUNT, "Living"), d(BlockType.WANDLICHTPUNT, "Hal"), d(BlockType.LICHTPUNT, "Garage")).circuitName())
        // the user's own name stays as it is
        assertEquals("Kookplaat", k("Kookplaat", d(BlockType.KOOKFORNUIS, "Keuken")).circuitName())
        assertEquals("Oven keuken", k("", d(BlockType.OVEN, "Keuken")).circuitName())
        assertEquals("Voeding GARAGE", k("GARAGE", Block.create(BlockType.VERDEELBORD).copy(label = "GARAGE")).circuitName())
        assertEquals("", k("").circuitName())
        assertEquals("-F1 – Stopcontacten keuken", k("", d(BlockType.STOPCONTACT, "Keuken", 4)).circuitTitle("-F1"))
    }

    @Test fun namesStandUnderTheBreakersAndInTheTables() {
        for (ex in Examples.all) {
            val p = ex.build()
            val sheets = EplanLayout().layout(p)
            val tags = p.roots.fold(emptyMap<String, String>()) { m, r -> m + Numbering.tags(r) }
            val calc = sheets.filter { d -> d.title == "Berekeningen" }.flatMap { it.shapes }.filterIsInstance<Shape.Text>().map { it.text }
            for (k in p.roots.flatMap { it.circuits() }) {
                val name = k.circuitName()
                if (name.isBlank()) continue
                val first = name.split(' ').first()
                val sheet = sheets.first { d -> d.hitBoxes.any { it.blockId == k.id } && !d.title.startsWith("Titelblad") }
                val texts = sheet.shapes.filterIsInstance<Shape.Text>()
                val box = sheet.hitBoxes.first { it.blockId == k.id }
                assertTrue(texts.any { it.text.startsWith(first) && it.bold && box.contains(it.x, it.y - 3f) }, "${ex.title}: $name under ${tags[k.id]}")
                assertTrue(calc.any { it.contains("${tags[k.id]} – ${name.take(20)}") }, "${ex.title}: $name in the calculation")
            }
        }
    }

    @Test fun cablePlanFollowsTheSituationPlan() {
        val p = Examples.all[3].build()
        val sheets = EplanLayout().layout(p)
        val kinds = sheets.map { d -> d.shapes.filterIsInstance<Shape.Text>().map { it.text }.firstOrNull { it.startsWith("SITUATIESCHEMA") || it.startsWith("KABELPLAN") }?.substringBefore(" —") }
        assertEquals(listOf("SITUATIESCHEMA", "KABELPLAN STOPCONTACTEN EN SCHAKELAARS", "KABELPLAN VERLICHTING"), kinds.filterNotNull())
        val plain = PlanLayout().layout(p, p.plan.levels.single())
        assertTrue(plain.shapes.none { it is Shape.Line && it.color == Shape.Color.ACCENT })
    }

    // ------------------------------------------------------------------ proposals through the doorways

    /** Room A, hall under A and B, room B: A and B share a wall, both have a door to the hall. */
    private fun house(doors: Boolean = true, hall: String = "Hal"): Project {
        val root = Block.create(BlockType.AANSLUITING).copy(ampere = 40, children = listOf(circuit, other))
        var p = Plans.addLevel(Project(root = root), "Gelijkvloers")
        val l = p.plan.levels.single().id
        fun door(side: WallSide) = if (doors) listOf(PlanOpening(side = side, offset = 0.5, width = 0.9)) else emptyList()
        fun room(name: String, x: Double, y: Double, w: Double, h: Double, o: List<PlanOpening>) {
            val (n, r) = Plans.addRoom(p, l, name, w, h)
            p = Plans.updateRoom(n, l, r!!.copy(x = x, y = y, openings = o))
        }
        room("Bureau", 0.0, 0.0, 4.0, 4.0, door(WallSide.S)); room("Slaapkamer", 4.0, 0.0, 4.0, 4.0, door(WallSide.S))
        room(hall, 0.0, 4.0, 8.0, 1.5, emptyList())
        p = Plans.place(p, l, circuit.id, BlockType.VERDEELBORD, 3.9, 1.0).first
        return Plans.place(p, l, circuit.id, BlockType.STOPCONTACT, 4.1, 1.0).first
    }

    @Test fun theProposalGoesThroughTheDoorwaysAndTheHall() {
        val q = house(); val p = CableRoutes.auto(q, q.level.id, circuit.id)
        val way = p.level.cables.single().points.map { CableRoutes.at(p.level, it) }
        assertTrue(way.any { (_, y) -> y > 4.0 }, "through the hall: $way")
        assertEquals(0, CableRoutes.holes(p.level, circuit.id))
        // every piece is level or upright, the rooms are left at their doors
        for ((a, b) in way.zipWithNext()) assertTrue(abs(a.first - b.first) < 0.2 || abs(a.second - b.second) < 0.2, "$a – $b")
        assertEquals(0, CableRoutes.measure(p, circuit.id)!!.missing)
        // straight on: through the wall, much shorter
        val s = q.copy(plan = q.plan.copy(cabling = q.plan.cabling.copy(viaDoors = false)))
        val straight = CableRoutes.auto(s, s.level.id, circuit.id)
        assertEquals(1, CableRoutes.holes(straight.level, circuit.id))
        assertTrue(CableRoutes.measure(straight, circuit.id)!!.totalM + 5 < CableRoutes.measure(p, circuit.id)!!.totalM)
        // tapping the device by hand takes the same way
        val item = q.level.items.first { it.blockId != Plans.boardOf(q, circuit.id)!!.id }
        val (hand, _) = assertNotNull(CableRoutes.extend(q, q.level.id, circuit.id, null, 0.0, 0.0, item.id))
        assertEquals(0, CableRoutes.holes(hand.level, circuit.id))
    }

    @Test fun withoutDoorwaysTheWallIsPierced() {
        val q = house(doors = false); val p = CableRoutes.auto(q, q.level.id, circuit.id)
        assertEquals(0, CableRoutes.measure(p, circuit.id)!!.missing)
        assertEquals(1, CableRoutes.holes(p.level, circuit.id))
    }

    @Test fun theCorridorIsPreferredToAnotherRoom() {
        // from the left room to the right one: through the hall below or the just as near bedroom above
        val root = Block.create(BlockType.AANSLUITING).copy(ampere = 40, children = listOf(circuit, other))
        var p = Plans.addLevel(Project(root = root), "Gelijkvloers")
        val l = p.plan.levels.single().id
        for ((n, box, o) in listOf(
            Triple("Links", listOf(0.0, 0.0, 3.0, 6.0), listOf(PlanOpening(side = WallSide.E, offset = 1.0), PlanOpening(side = WallSide.E, offset = 4.1))),
            Triple("Slaapkamer", listOf(3.0, 0.0, 4.0, 3.0), emptyList()), Triple("Nachthal", listOf(3.0, 3.0, 4.0, 3.0), emptyList()),
            Triple("Rechts", listOf(7.0, 0.0, 3.0, 6.0), listOf(PlanOpening(side = WallSide.W, offset = 1.0), PlanOpening(side = WallSide.W, offset = 4.1))),
        )) { val (q, r) = Plans.addRoom(p, l, n, box[2], box[3]); p = Plans.updateRoom(q, l, r!!.copy(x = box[0], y = box[1], openings = o)) }
        p = Plans.place(p, l, circuit.id, BlockType.VERDEELBORD, 0.1, 2.8).first
        p = Plans.place(p, l, circuit.id, BlockType.STOPCONTACT, 9.9, 2.8).first
        p = CableRoutes.auto(p, l, circuit.id)
        val c = p.level.cables.single().points.map { CableRoutes.at(p.level, it) }
        assertTrue(c.zipWithNext().any { (a, b) -> a.second > 3 && b.second > 3 && minOf(a.first, b.first) < 3.2 && maxOf(a.first, b.first) > 6.8 }, "$c")
        assertEquals(0, CableRoutes.holes(p.level, circuit.id))
    }

    @Test fun allCircuitsAtOnceKeepTheCablesThatAreThere() {
        var p = Examples.all[3].build()
        val l = p.level.id; val ids = p.root.circuits().map { it.id }.toList()
        assertEquals(0, CableRoutes.autoAll(p, l).second)
        assertTrue(ids.sumOf { CableRoutes.holes(p.level, it) } == 0, "the example house needs no holes")
        val first = CableRoutes.ofCircuit(p.level, ids[0])
        for (id in ids.drop(1)) p = CableRoutes.removeAll(p, l, id)
        val (n, laid) = CableRoutes.autoAll(p, l)
        assertEquals(ids.size - 1, laid)
        assertEquals(first, CableRoutes.ofCircuit(n.level, ids[0]))
        for (id in ids) assertEquals(0, CableRoutes.measure(n, id)!!.missing)
    }

    @Test fun outdoorsAndUpstairsAreReached() {
        var p = house(); val l = p.level.id
        p = Plans.place(p, l, circuit.id, BlockType.STOPCONTACT, 11.0, 2.0, free = true).first
        p = CableRoutes.auto(p, l, circuit.id)
        assertEquals(0, CableRoutes.measure(p, circuit.id)!!.missing)
        assertEquals(1, CableRoutes.holes(p.level, circuit.id)) // through the outer wall
    }

    // ------------------------------------------------------------------ switches and lights

    /** A room of 8 × 6 m with a hall: two-way, two intermediate and two-way switch in series, and a plain switch with two lights. */
    internal fun lights(): Project {
        val root = Block.create(BlockType.AANSLUITING).copy(ampere = 40, children = listOf(circuit, other))
        var p = Plans.addLevel(Project(root = root), "Gelijkvloers")
        val l = p.plan.levels.single().id
        val (a, r) = Plans.addRoom(p, l, "Living", 8.0, 6.0); p = Plans.updateRoom(a, l, r!!.copy(openings = listOf(PlanOpening(side = WallSide.E, offset = 2.0))))
        p = Plans.addRoom(p, l, "Hal", 2.0, 6.0).first
        fun put(k: Block, t: BlockType, x: Double, y: Double) { val (n, i) = Plans.place(p, l, k.id, t, x, y); assertNotNull(i, "$t"); p = n }
        put(circuit, BlockType.VERDEELBORD, 9.9, 3.0)
        put(circuit, BlockType.WISSELSCHAKELAAR, 7.9, 1.0); put(circuit, BlockType.KRUISSCHAKELAAR, 4.0, 0.1)
        put(circuit, BlockType.WISSELSCHAKELAAR, 0.1, 5.0); put(circuit, BlockType.LICHTPUNT, 4.0, 3.0)
        // one more intermediate switch when the chain is closed already
        put(circuit, BlockType.KRUISSCHAKELAAR, 0.1, 1.0)
        put(other, BlockType.SCHAKELAAR, 8.1, 5.0); put(other, BlockType.LICHTPUNT, 9.0, 5.0); put(other, BlockType.LICHTPUNT, 9.0, 1.5)
        put(other, BlockType.STOPCONTACT, 9.0, 0.1)
        return p
    }

    @Test fun everyGroupOfLampsHasItsColourAndCablesAreDashed() {
        val p = lights().let { q -> q.level.id.let { l -> CableRoutes.auto(CableRoutes.auto(q, l, circuit.id), l, other.id) } }
        val groups = CableRoutes.groups(p)
        // one group behind the four switches in series, one behind the plain switch
        assertEquals(2, groups.size)
        assertEquals(setOf(groups[0]), p.findBlock(circuit.id)!!.localDescendants().mapNotNull { CableRoutes.groupOf(p, it) }.toSet())
        assertEquals(CableRoutes.metres(p, p.level, other.id, PlanLayer.LIGHT).first, CableRoutes.groupMetres(p, p.level)[groups[1]])

        fun lines(layer: PlanLayer) = PlanLayout().sheet(p, p.level, null, cables = PlanLayout.CableView(), layer = layer).first.shapes.filterIsInstance<Shape.Line>().filter { it.color != Shape.Color.INK && it.color != Shape.Color.MUTED }
        val light = lines(PlanLayer.LIGHT); val power = lines(PlanLayer.POWER)
        assertEquals(setOf(Shape.Color.GROUP_1, Shape.Color.GROUP_2), light.map { it.color }.toSet())
        assertEquals(setOf(Shape.Color.ACCENT), power.map { it.color }.toSet())
        assertTrue((light + power).all { hypot(it.x2 - it.x1, it.y2 - it.y1) < 6f }, "dashes only")
        // the numbers of the lamps have the colour of their wire
        val text = PlanLayout().sheet(p, p.level, null, cables = PlanLayout.CableView(), layer = PlanLayer.LIGHT).first.shapes.filterIsInstance<Shape.Text>()
        assertEquals(setOf(Shape.Color.GROUP_2), text.filter { it.text == "B.1" || it.text == "B.2" }.map { it.color }.toSet())
    }

    @Test fun neighbouringGroupsOfLampsNeverShareAColour() {
        val k = circuit.copy(label = "Verlichting")
        var p = Plans.addLevel(Project(root = Block.create(BlockType.AANSLUITING).copy(ampere = 40, children = listOf(k))), "Gelijkvloers")
        val l = p.level.id
        repeat(12) { p = Plans.addRoom(p, l, "Kamer $it", 4.0, 4.0).first }
        for (r in p.level.rooms) {
            p = Plans.place(p, l, k.id, BlockType.SCHAKELAAR, r.x + 0.1, r.y + 1).first
            p = Plans.place(p, l, k.id, BlockType.LICHTPUNT, r.x + 2, r.y + 2).first
        }
        val colors = CableRoutes.groupColors(p, 8)
        assertEquals(12, colors.size); assertEquals(8, colors.values.toSet().size)
        for ((a, b) in colors.keys.flatMap { a -> colors.keys.map { a to it } }.filter { (a, b) -> a != b && colors[a] == colors[b] }) {
            val x = p.level.items.first { it.blockId == a }; val y = p.level.items.first { it.blockId == b }
            assertTrue(hypot(x.x - y.x, x.y - y.y) > 4.5, "same colour in neighbouring rooms")
        }
    }

    private fun Project.itemOf(b: Block) = level.items.first { it.blockId == b.id }

    @Test fun twoWayAndIntermediateSwitchesHangInSeries() {
        val p = lights()
        val chain = generateSequence(p.findBlock(circuit.id)!!.children.single()) { it.children.singleOrNull() }.map { it.type }.toList()
        assertEquals(listOf(BlockType.WISSELSCHAKELAAR, BlockType.KRUISSCHAKELAAR, BlockType.KRUISSCHAKELAAR, BlockType.WISSELSCHAKELAAR, BlockType.LICHTPUNT), chain)
        val q = CableRoutes.auto(p, p.level.id, circuit.id)
        // the feed goes to the first switch only; from there one wire of free arcs, switch by switch, to the light
        val feed = CableRoutes.part(q, q.level, PlanLayer.POWER).single(); val wire = CableRoutes.part(q, q.level, PlanLayer.LIGHT).single()
        val blocks = generateSequence(q.findBlock(circuit.id)!!.children.single()) { it.children.singleOrNull() }.toList()
        assertEquals(q.itemOf(blocks[0]).id, feed.points.last().itemId)
        assertEquals(blocks.map { q.itemOf(it).id }, wire.points.map { it.itemId })
        assertTrue(wire.points.drop(1).all { (it.arc ?: 0.0) != 0.0 }, "$wire")
        assertEquals(0, CableRoutes.measure(q, circuit.id)!!.missing)
        assertEquals(0, CableRoutes.holes(q.level, circuit.id), "the arcs stay in the room")
    }

    @Test fun theWireToALightIsAnArcWithTheWall() {
        val q = lights(); val p = CableRoutes.auto(q, q.level.id, other.id)
        val wire = CableRoutes.part(p, p.level, PlanLayer.LIGHT).single()
        val (total, walls) = CableRoutes.metres(p, p.level, other.id, PlanLayer.LIGHT)
        assertEquals(1.4, walls, 0.001) // from the switch at 1,10 m up to the ceiling at 2,50 m
        val straight = wire.points.zipWithNext().sumOf { (a, b) -> kotlin.math.hypot(b.x - a.x, b.y - a.y) }
        assertTrue(total > straight + walls && total < straight * 1.2 + walls + 0.1, "$total for $straight + $walls")
        // also with the other cables in the floor the light is wired over the ceiling
        val floor = p.copy(plan = p.plan.copy(cabling = p.plan.cabling.copy(routeHeightM = 0.0)))
        assertEquals(total, CableRoutes.metres(floor, floor.level, other.id, PlanLayer.LIGHT).first, 0.001)
        // dragging the arc bends it, and makes the wire longer
        val (a, b) = wire.points.drop(1)
        val (mx, my) = CableRoutes.line(a.x, a.y, b.x, b.y, b.arc).let { it[it.size / 2] }
        val g = assertNotNull(CableRoutes.grip(p.level, other.id, mx, my, 0.2) { c, i -> CableRoutes.inLayer(p, p.level, c, i, PlanLayer.LIGHT) })
        assertNull(CableRoutes.grip(p.level, other.id, mx, my, 0.2) { c, i -> CableRoutes.inLayer(p, p.level, c, i, PlanLayer.POWER) })
        val bent = CableRoutes.drag(p, p.level.id, g, if (mx < a.x) -0.8 else 0.8, 0.0)
        assertTrue(CableRoutes.metres(bent, bent.level, other.id, PlanLayer.LIGHT).first > total + 0.2)
        assertEquals(wire.points.size, CableRoutes.part(bent, bent.level, PlanLayer.LIGHT).single().points.size)
        // and it survives saving
        assertEquals(bent, ProjectJson.decode(ProjectJson.encode(bent)))
    }

    @Test fun powerAndLightAreLaidApartWithoutDoubles() {
        val q = lights(); val l = q.level.id
        val both = CableRoutes.auto(q, l, other.id)
        val total = CableRoutes.measure(both, other.id)!!.totalM
        val sum = listOf(PlanLayer.POWER, PlanLayer.LIGHT).sumOf { CableRoutes.metres(both, both.level, other.id, it).first }
        assertEquals(total, sum, 0.11) // every metre on one sheet
        val power = CableRoutes.auto(q, l, other.id, PlanLayer.POWER)
        assertTrue(CableRoutes.part(power, power.level, PlanLayer.LIGHT).isEmpty())
        assertEquals(2, CableRoutes.measure(power, other.id)!!.missing)
        val light = CableRoutes.auto(power, l, other.id, PlanLayer.LIGHT)
        assertEquals(total, CableRoutes.measure(light, other.id)!!.totalM, 0.001)
        assertEquals(total, CableRoutes.measure(CableRoutes.auto(light, l, other.id, PlanLayer.LIGHT), other.id)!!.totalM, 0.001)
        assertEquals(power.level.cables.map { it.points }, CableRoutes.removeAll(light, l, other.id, PlanLayer.LIGHT).level.cables.map { it.points })
        assertEquals(listOf(circuit.id, other.id), CableRoutes.withoutCable(power, l, PlanLayer.LIGHT))
        assertEquals(listOf(circuit.id), CableRoutes.withoutCable(power, l, PlanLayer.POWER))
        // the switch stands on both sheets, the lights and the socket each on their own
        fun shown(layer: PlanLayer) = PlanLayout().layout(both, both.level, layer = layer).hits.mapNotNull { both.findBlock(it.blockId)?.type }.toSet()
        assertTrue(BlockType.SCHAKELAAR in shown(PlanLayer.POWER) && BlockType.SCHAKELAAR in shown(PlanLayer.LIGHT))
        assertTrue(BlockType.LICHTPUNT !in shown(PlanLayer.POWER) && BlockType.STOPCONTACT !in shown(PlanLayer.LIGHT))
    }
}
