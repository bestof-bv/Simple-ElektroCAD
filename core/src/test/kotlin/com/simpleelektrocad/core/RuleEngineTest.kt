package com.simpleelektrocad.core

import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.circuits
import com.simpleelektrocad.core.model.ancestorsOf
import com.simpleelektrocad.core.model.socketCount
import com.simpleelektrocad.core.rules.RuleEngine
import com.simpleelektrocad.core.rules.Severity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RuleEngineTest {
    private fun kring(vararg c: Block, a: Int = 16, s: Double = 2.5) =
        Block.create(BlockType.AUTOMAAT).copy(ampere = a, cableSection = s, children = c.toList())

    private fun root(vararg c: Block) = Block.create(BlockType.AANSLUITING).copy(children = c.toList())

    private fun ids(r: Block) = RuleEngine.check(r).filter { it.severity != Severity.INFO }.map { it.ruleId }.toSet()

    @Test
    fun missingRcdIsDetectedAndFixed() {
        val r = root(kring(Block.create(BlockType.STOPCONTACT).copy(count = 2)))
        assertTrue("NO_RCD" in ids(r))
        val fixed = RuleEngine.autoFix(r)
        assertTrue("NO_RCD" !in ids(fixed))
        val k = fixed.circuits().single()
        assertTrue(fixed.ancestorsOf(k.id).any { it.type == BlockType.DIFFERENTIEEL && it.sensitivityMa == 300 })
    }

    @Test
    fun tooManySocketsAreSplit() {
        val main = Block.create(BlockType.DIFFERENTIEEL).copy(
            children = listOf(kring(Block.create(BlockType.STOPCONTACT).copy(count = 7), Block.create(BlockType.STOPCONTACT).copy(count = 6), a = 20)),
        )
        val r = root(main)
        assertTrue("MAX_8_SOCKETS" in ids(r))
        val fixed = RuleEngine.autoFix(r)
        assertTrue("MAX_8_SOCKETS" !in ids(fixed))
        val ks = fixed.circuits()
        assertEquals(2, ks.size)
        assertEquals(13, ks.sumOf { it.socketCount() })
        assertTrue(ks.all { it.socketCount() <= 8 })
    }

    @Test
    fun cableTooThinForBreaker() {
        val r = root(Block.create(BlockType.DIFFERENTIEEL).copy(children = listOf(kring(Block.create(BlockType.LICHTPUNT), a = 20, s = 1.5))))
        assertTrue("CABLE_OVERLOAD" in ids(r))
        val fixed = RuleEngine.autoFix(r)
        assertEquals(2.5, fixed.circuits().single().cableSection)
    }

    @Test
    fun washingMachineNeeds30mA() {
        val r = root(Block.create(BlockType.DIFFERENTIEEL).copy(children = listOf(kring(Block.create(BlockType.WASMACHINE), a = 20))))
        assertTrue("WET_30MA" in ids(r))
        val fixed = RuleEngine.autoFix(r)
        val k = fixed.circuits().single()
        assertTrue(fixed.ancestorsOf(k.id).any { it.type == BlockType.DIFFERENTIEEL && it.sensitivityMa == 30 })
        assertTrue(RuleEngine.check(fixed).none { it.severity == Severity.ERROR }, RuleEngine.check(fixed).toString())
    }

    @Test
    fun consumerDirectlyUnderRcdGetsWrapped() {
        val r = root(Block.create(BlockType.DIFFERENTIEEL).copy(children = listOf(Block.create(BlockType.KOOKFORNUIS))))
        assertTrue("STRUCT_CHILD" in ids(r))
        val fixed = RuleEngine.autoFix(r)
        val k = fixed.circuits().single()
        assertEquals(32, k.ampere)
        assertEquals(6.0, k.cableSection)
    }

    @Test
    fun dedicatedApplianceIsMovedOut() {
        val r = root(Block.create(BlockType.DIFFERENTIEEL).copy(
            children = listOf(kring(Block.create(BlockType.STOPCONTACT).copy(count = 3), Block.create(BlockType.OVEN), a = 20)),
        ))
        assertTrue("DEDICATED" in ids(r))
        val fixed = RuleEngine.autoFix(r)
        assertEquals(2, fixed.circuits().size)
        assertTrue(RuleEngine.check(fixed).none { it.severity != Severity.INFO }, RuleEngine.check(fixed).toString())
    }
}

class CalcAndImportTest {
    @Test
    fun voltageDropAndShortCircuitAreDetectedAndFixed() {
        val p = com.simpleelektrocad.core.model.Examples.withErrors()
        val ids = RuleEngine.check(p).map { it.ruleId }.toSet()
        assertTrue("VOLTAGE_DROP" in ids || "SHORT_CIRCUIT" in ids, ids.toString())
        assertTrue("MAX_8_SOCKETS" in ids && "CABLE_OVERLOAD" in ids && "WET_30MA" in ids, ids.toString())
        val fixed = RuleEngine.autoFix(p.root)
        val left = RuleEngine.check(fixed).filter { it.severity == Severity.ERROR }
        assertTrue(left.isEmpty(), left.joinToString("\n") { it.message })
    }

    @Test
    fun apartmentExampleHasSubBoardsAndIsClean() {
        val p = com.simpleelektrocad.core.model.Examples.apartmentBuilding()
        val boards = com.simpleelektrocad.core.model.Numbering.boards(p.root)
        assertTrue(boards.size >= 6)
        val errs = RuleEngine.check(p).filter { it.severity == Severity.ERROR }
        assertTrue(errs.isEmpty(), errs.joinToString("\n") { it.message })
        val calcs = com.simpleelektrocad.core.calc.Calculations.analyze(p)
        assertTrue(calcs.all { it.cumulativeDropPct != null })
        val tags = com.simpleelektrocad.core.model.Numbering.tags(p.root)
        assertTrue("-F1" in tags.values && "-Q0" in tags.values && "-FD1" in tags.values, tags.values.toString())
    }

    @Test
    fun cableStringsAreParsed() {
        val c = com.simpleelektrocad.core.ai.BoardImport::parseCable
        assertEquals(2.5, c("XVB 3G2,5")!!.section); assertEquals(3, c("XVB 3G2,5")!!.cores)
        assertEquals(10.0, c("XVB 5xG10")!!.section); assertEquals(5, c("XVB 5xG10")!!.cores)
        assertEquals("EXVB", c("EXVB 3xG2.5")!!.type)
        assertEquals(4, c("XVB 4x10")!!.cores)
    }

    @Test
    fun flatDeviceListBecomesTree() {
        val D = com.simpleelektrocad.core.ai.BoardImport::Device
        val devices = listOf(
            D("t", "", "AANSLUITING", "", "TELLER", 32, 4, 0, "", "", "XVB 4x10", 1, ""),
            D("q", "t", "HOOFDSCHAKELAAR", "-F0", "", 32, 4, 0, "", "", "", 1, ""),
            D("fd", "q", "DIFFERENTIEEL", "-FD1", "", 40, 4, 300, "", "", "", 1, ""),
            D("f1", "fd", "AUTOMAAT", "-F1", "", 25, 3, 0, "", "", "EXVB 5xG6", 1, ""),
            D("b1", "f1", "VERDEELBORD", "", "GARAGE", 0, 0, 0, "", "", "", 1, ""),
            D("f6", "fd", "AUTOMAAT", "-F6", "", 16, 3, 0, "", "", "XVB 5xG2.5", 1, ""),
            D("s", "f6", "STOPCONTACT", "", "", 0, 0, 0, "", "", "", 3, ""),
        )
        val root = com.simpleelektrocad.core.ai.BoardImport.build(devices)
        assertEquals(BlockType.AANSLUITING, root.type)
        assertEquals(2, root.circuits().size)
        assertEquals(3, root.socketCount())
        assertEquals(6.0, root.circuits().first().cableSection)
    }
}

class BoardsTest {
    @kotlin.test.Test
    fun severalBoardsInOneProject() {
        var p = com.simpleelektrocad.core.model.Project(name = "ALGEMEEN BORD")
        p = p.copy(root = com.simpleelektrocad.core.model.Boards.addSubBoard(p.root, p.root.id, "GARAGE", poles = 4, ampere = 25))
        p = p.copy(extraBoards = listOf(com.simpleelektrocad.core.model.Boards.newSupply("APP 1", poles = 3)))
        val boards = com.simpleelektrocad.core.model.Boards.all(p)
        kotlin.test.assertEquals(3, boards.size)
        val sheets = com.simpleelektrocad.core.render.EplanLayout().layout(p, extras = false)
        kotlin.test.assertEquals(listOf("ALGEMEEN BORD", "GARAGE", "APP 1"), sheets.map { it.title })
        // with extras the bill of materials and the calculation report follow the boards
        val all = com.simpleelektrocad.core.render.EplanLayout().layout(p)
        kotlin.test.assertEquals(listOf(
            "Titelblad · ALGEMEEN BORD", "ALGEMEEN BORD", "Titelblad · GARAGE", "GARAGE", "Titelblad · APP 1", "APP 1",
            "ALGEMEEN BORD", "GARAGE", "APP 1", "Stuklijst", "Berekeningen",
        ), all.map { it.title })
        // findings carry the supply they belong to and are prefixed with its name
        val f = com.simpleelektrocad.core.rules.RuleEngine.check(p)
        kotlin.test.assertTrue(f.all { it.rootId != null })
        kotlin.test.assertTrue(f.any { it.message.startsWith("[APP 1]") })
        // 3P supply = 3x230 V: 4 cores
        kotlin.test.assertEquals(4, p.extraBoards[0].root.effectiveCores)
    }
}
