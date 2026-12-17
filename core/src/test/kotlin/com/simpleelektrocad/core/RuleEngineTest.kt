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
