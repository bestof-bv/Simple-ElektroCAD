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
        val kinds = sheets.map { d -> d.shapes.filterIsInstance<Shape.Text>().map { it.text }.firstOrNull { it.startsWith("SITUATIESCHEMA —") || it.startsWith("KABELPLAN —") }?.substringBefore(" ") }
        assertEquals(listOf("SITUATIESCHEMA", "KABELPLAN"), kinds.filterNotNull())
        val plain = PlanLayout().layout(p, p.plan.levels.single())
        assertTrue(plain.shapes.none { it is Shape.Line && it.color == Shape.Color.ACCENT })
    }
}
