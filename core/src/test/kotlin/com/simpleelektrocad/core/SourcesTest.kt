package com.simpleelektrocad.core

import com.simpleelektrocad.core.ai.Description
import com.simpleelektrocad.core.ai.TextParser
import com.simpleelektrocad.core.calc.Calculations
import com.simpleelektrocad.core.model.*
import com.simpleelektrocad.core.render.EplanLayout
import com.simpleelektrocad.core.render.Shape
import com.simpleelektrocad.core.io.ProjectJson
import com.simpleelektrocad.core.rules.RuleEngine
import com.simpleelektrocad.core.rules.Severity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Charging point (AREI 7.22), solar panels with inverter and battery (7.112), home automation (tabel 2.23, J). */
class SourcesTest {
    private fun ids(root: Block) = RuleEngine.check(root).filter { it.severity != Severity.INFO }.map { it.ruleId }
    private fun rcdOf(root: Block, t: BlockType) =
        root.walk().first { it.type == t }.let { b -> root.ancestorsOf(b.id).filter { it.type == BlockType.DIFFERENTIEEL } }

    @Test fun chargerKitHasItsOwnRcdTypeBBesideTheMainOne() {
        val root = Project.defaultRoot()
        // asked for on the main RCD, it still lands beside it
        val (r, kit) = Macros.insertKit(root, root.children.single().id, Macros.Kit.EV)
        assertEquals(root.id, r.parentOf(kit.id)!!.id)
        val rcd = rcdOf(r, BlockType.LAADPAAL).single()
        assertEquals(listOf("B", 30), listOf(rcd.rcdType, rcd.sensitivityMa))
        assertTrue(ids(r).none { it.startsWith("EV_") || it == "NO_RCD" || it == "IB_GT_IN" }, ids(r).toString())
        // three-phase: 11 kW on four poles
        val three = Macros.kit(Macros.Kit.EV, 4)
        assertTrue(three.walk().all { it.poles == 4 })
        assertEquals(11000, three.walk().last().powerW)
    }

    @Test fun chargerOnTheWrongRcdIsReportedAndFixed() {
        fun house(vararg rcd: Pair<String, Int>): Block {
            var b = Macros.chargerCircuit(Block.create(BlockType.LAADPAAL), 2)
            for ((type, ma) in rcd) b = Block.create(BlockType.DIFFERENTIEEL).copy(rcdType = type, sensitivityMa = ma, children = listOf(b))
            val lights = Block.create(BlockType.AUTOMAAT).copy(cableSection = 1.5, children = listOf(Block.create(BlockType.LICHTPUNT)))
            return Block.create(BlockType.AANSLUITING).copy(children = listOf(b.copy(children = b.children + lights)))
        }
        for ((root, rule) in listOf(house("A" to 300) to "EV_RCD", house("AC" to 30, "A" to 300) to "EV_RCD_TYPE", house("B" to 30, "A" to 300) to "EV_RCD_UPSTREAM", house("B" to 30) to "EV_RCD_SHARED")) {
            val f = RuleEngine.check(root).first { it.ruleId == rule }
            val fixed = f.fix!!.apply(root)
            val rcd = rcdOf(fixed, BlockType.LAADPAAL).single()
            assertEquals("B" to 30, rcd.rcdType to rcd.sensitivityMa, rule)
            assertTrue(ids(fixed).none { it.startsWith("EV_") }, rule)
            assertEquals(1, fixed.lightCount())
        }
    }

    @Test fun panelsReachTheGridOnlyThroughAnInverter() {
        val bare = Block.create(BlockType.AUTOMAAT).copy(ampere = 25, cableSection = 4.0, children = listOf(Block.create(BlockType.ZONNEPANELEN)))
        val root = Project.defaultRoot().let { r -> r.copy(children = listOf(r.children[0].copy(children = listOf(bare)))) }
        val fixed = RuleEngine.check(root).first { it.ruleId == "PV_NO_INVERTER" }.fix!!.apply(root)
        assertEquals(BlockType.OMVORMER, fixed.parentOf(fixed.walk().first { it.type == BlockType.ZONNEPANELEN }.id)!!.type)
        assertTrue("PV_NO_INVERTER" !in ids(fixed) && "DEDICATED" !in ids(fixed))
        // dropped on the plan, they bring their inverter; the next string hangs on the same one
        val p = Examples.all[3].build(); val lvl = p.plan.levels.single().id
        val group = p.root.walk().first { it.type == BlockType.DIFFERENTIEEL }.id
        val (p1, _, k) = Plans.placeOn(p, lvl, group, BlockType.ZONNEPANELEN, 2.0, 1.0)
        val (p2, _, _) = Plans.placeOn(p1, lvl, k!!, BlockType.THUISBATTERIJ, 3.0, 1.0)
        val inv = p2.findBlock(k)!!.children.single()
        assertEquals(BlockType.OMVORMER, inv.type)
        assertEquals(listOf(BlockType.ZONNEPANELEN, BlockType.THUISBATTERIJ), inv.children.map { it.type })
        assertTrue(inv.isBidirectional)
        // a charging point put on a group gets its kit
        val (p3, item, _) = Plans.placeOn(p, lvl, group, BlockType.LAADPAAL, 11.0, 6.0)
        assertEquals("B", rcdOf(p3.root, BlockType.LAADPAAL).single().rcdType)
        assertEquals(item!!.blockId, p3.root.walk().first { it.type == BlockType.LAADPAAL }.id)
    }

    @Test fun solarExampleIsCleanAndShowsTheDataOfItsSources() {
        val p = Examples.solarHouse()
        assertTrue(RuleEngine.check(p.root).none { it.severity == Severity.ERROR }, RuleEngine.check(p.root).filter { it.severity == Severity.ERROR }.joinToString { it.message })
        assertTrue(ids(p.root).all { it == "LOAD" }, ids(p.root).toString())
        val t = EplanLayout().layout(p).flatMap { d -> d.shapes.filterIsInstance<Shape.Text>().map { it.text } }
        for (s in listOf("Pmax 8 kVA", "3N~400V / 600 V=", "10 × 440 Wp", "4,4 kWp · 400 V=", "10 kWh", "2×6 mm²", "van TELLER /2")) assertTrue(s in t, s)
        assertEquals(p, ProjectJson.decode(ProjectJson.encode(p)))
        // the sources do not count as load
        assertEquals(RuleEngine.check(p.root).first { it.ruleId == "LOAD" }.message, RuleEngine.check(p.root.copy(children = p.root.children.filter { c -> c.walk().none { it.type.isSource } })).first { it.ruleId == "LOAD" }.message)
    }

    @Test fun describedSourcesGetTheirOwnGroup() {
        for (text in listOf("Garage: laadpaal, zonnepanelen, thuisbatterij; Keuken: 4 stopcontacten", "Гараж: зарядка электромобиля, солнечные панели, домашняя батарея; Кухня: 4 розетки")) {
            val fresh = Description.apply(Project(), TextParser.parse(text).parts).root
            val later = Description.apply(Description.apply(Project(), TextParser.parse("Keuken: 4 stopcontacten").parts).let { Project(root = it.root) }, TextParser.parse(text).parts).root
            for (r in listOf(fresh, later)) {
                assertEquals(1, r.walk().count { it.type == BlockType.OMVORMER })
                assertEquals("B", rcdOf(r, BlockType.LAADPAAL).single().rcdType)
                assertTrue(r.children.size == 3, r.children.map { it.label }.toString())
                assertTrue(ids(r).all { it == "LOAD" }, ids(r).toString())
            }
        }
    }

    @Test fun smartSwitchIsDrawnAsAControlUnit() {
        val v = PaletteGroup.DOMOTICS.variants.first()
        assertEquals(listOf(SmartControl.LOCAL, SmartControl.WIRELESS), v.create().smart)
        assertEquals(4, PaletteGroup.DOMOTICS.variants.last().create().modules)
        val t = EplanLayout().layout(Examples.solarHouse())[0].shapes.filterIsInstance<Shape.Text>().map { it.text }
        assertTrue("Draadloze sturing" in t && "Domotica: schakelaar enkelpolig" in t)
    }

    /** More panels: a larger inverter, more current in the circuit, and a warning when the breaker or the string can't take it. */
    @Test fun loadFollowsTheNumberOfPanels() {
        val (r, kit) = Project.defaultRoot().let { Macros.insertKit(it, it.id, Macros.Kit.PV) }
        fun with(n: Int) = r.update(kit.walk().first { it.type == BlockType.ZONNEPANELEN }.id) { Sources.withPanels(it, n) }
        fun inverter(b: Block) = b.walk().first { it.type == BlockType.OMVORMER }
        fun ib(b: Block) = Calculations.analyze(Project(root = b)).first { it.circuitId == kit.children.single().id }.ib
        assertEquals(5000, inverter(with(12)).effectivePowerW)
        assertEquals(8000, inverter(with(18)).effectivePowerW)
        assertTrue(ib(with(18)) > ib(with(12)))
        assertTrue("IB_GT_IN" !in ids(with(12)) && "PV_VOLT" !in ids(with(12)), ids(with(12)).toString())
        assertTrue("IB_GT_IN" in ids(with(18)) && "PV_VOLT" in ids(with(18)), ids(with(18)).toString())
        // a power given by the user stays; when the panels are too strong for it the check says so
        val fixed5 = with(18).let { b -> b.update(inverter(b).id) { it.copy(powerW = 5000) } }
        assertEquals(5000, inverter(fixed5).effectivePowerW)
        val repaired = RuleEngine.check(fixed5).first { it.ruleId == "PV_POWER" }.fix!!.apply(fixed5)
        assertEquals(8000, inverter(repaired).effectivePowerW)
        // a voltage typed together with the number of panels is kept
        val s = Block.create(BlockType.ZONNEPANELEN).copy(panels = 10, dcVolt = 400)
        assertEquals(480, Sources.edited(s, s.copy(panels = 12)).dcVolt)
        assertEquals(450, Sources.edited(s, s.copy(panels = 12, dcVolt = 450)).dcVolt)
    }

    /** On the sheets of the schema every device can be picked by itself: lamps behind a switch, panels behind an inverter. */
    @Test fun everyDeviceOfTheSchemaCanBePicked() {
        for (p in Examples.all.map { it.build() }) {
            val sheets = EplanLayout().layout(p, extras = false)
            for (b in p.roots.flatMap { it.walk() }) {
                val own = sheets.any { d -> d.hitBoxes.any { it.blockId == b.id && d.hit(it.x + it.w / 2, it.y + it.h / 2) == b.id } }
                assertTrue(own || b.type.category in listOf(Category.SUPPLY, Category.PROTECTION, Category.CIRCUIT), "${p.name}: ${b.type} ${b.label}")
            }
            // only the schema: the plan and the boards have their own tabs; in print the plan comes before the boards
            assertTrue(sheets.none { "SITUATIESCHEMA — " in text(it) || "BORDAANZICHT — " in text(it) })
        }
        val all = EplanLayout().layout(Examples.all[3].build()).map(::text)
        assertTrue(all.indexOfFirst { "SITUATIESCHEMA — " in it } in 1 until all.indexOfFirst { "BORDAANZICHT — " in it })
    }

    private fun text(d: com.simpleelektrocad.core.render.Drawing) = d.shapes.filterIsInstance<Shape.Text>().filter { it.size == 14f }.joinToString { it.text }
}
