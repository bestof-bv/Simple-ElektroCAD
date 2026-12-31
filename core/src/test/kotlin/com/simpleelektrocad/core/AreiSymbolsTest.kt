package com.simpleelektrocad.core

import com.simpleelektrocad.core.ai.TextParser
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Examples
import com.simpleelektrocad.core.render.EplanLayout
import com.simpleelektrocad.core.render.PlanLayout
import com.simpleelektrocad.core.render.Shape
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What AREI 2026 (tabel 2.23, afdeling 3.1.2) asks of the sheets. */
class AreiSymbolsTest {
    private val pages = EplanLayout().layout(Examples.all[3].build().copy(version = "2", installerCapacity = "Eigenaar"))
    private fun texts(i: Int) = pages[i].shapes.filterIsInstance<Shape.Text>().map { it.text }

    @Test fun lightPointIsACrossNotACircle() {
        val out = mutableListOf<Shape>()
        PlanLayout.symbol(BlockType.LICHTPUNT, 0f, 0f, out)
        assertTrue(out.none { it is Shape.Circle } && out.count { it is Shape.Line } == 2)
    }

    @Test fun everySheetHasVersionCapacityAndSignatureBoxes() {
        for (i in pages.indices) {
            val t = texts(i)
            assertTrue(t.any { it.startsWith("Versie 2 van ") }, "version on sheet ${i + 1}")
            assertTrue(t.any { it.startsWith("Eigenaar") }, "hoedanigheid on sheet ${i + 1}")
            assertEquals(2, t.count { it == "handtekening en datum" }, "signature boxes on sheet ${i + 1}")
        }
    }

    @Test fun schemaShowsVoltageKindOfCurrentAndCableClass() {
        val schema = texts(1)
        assertTrue("1N~230V" in schema)
        assertTrue(schema.any { it.startsWith("XVB Cca 3G") })
        assertTrue(texts(0).any { it == "Legende (AREI tabel 2.23)" })
        assertEquals("XVB 3G2,5", Block.create(BlockType.AUTOMAAT).copy(cableSection = 2.5, cableClass = "").cableDescription())
    }

    @Test fun descriptionKnowsTheNewSymbols() {
        assertEquals(BlockType.DIMMER, TextParser.detectItem("dimmer"))
        assertEquals(BlockType.NOODVERLICHTING, TextParser.detectItem("noodverlichting"))
        assertEquals(BlockType.WANDLICHTPUNT, TextParser.detectItem("applique"))
        assertEquals(BlockType.ACCUVERWARMING, TextParser.detectItem("storage heater"))
        assertEquals(BlockType.LICHTPUNT, TextParser.detectItem("lichtpunt"))
    }
}
