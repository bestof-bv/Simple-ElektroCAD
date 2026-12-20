package com.simpleelektrocad.core

import com.simpleelektrocad.core.model.Examples
import com.simpleelektrocad.core.render.EplanLayout
import com.simpleelektrocad.core.render.SvgExporter
import com.simpleelektrocad.core.rules.RuleEngine
import com.simpleelektrocad.core.rules.Severity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EplanTest {
    @Test
    fun examplesRenderToSheets() {
        val dir = java.io.File("build/eplan").apply { mkdirs() }
        for ((i, ex) in Examples.all.withIndex()) {
            val p = ex.build()
            val errs = RuleEngine.check(p).filter { it.severity == Severity.ERROR }.mapNotNull { it.blockId }.toSet()
            val pages = EplanLayout().layout(p, errs)
            assertTrue(pages.isNotEmpty())
            pages.forEachIndexed { n, d ->
                assertTrue(d.hitBoxes.isNotEmpty() || n > 1 || d.title.startsWith("Titelblad"))
                java.io.File(dir, "ex${i}_p${n + 1}.svg").writeText(SvgExporter.toSvg(d))
            }
        }
    }

    @Test
    fun everySupplyStartsWithATitleSheetWithTheInstaller() {
        val p = Examples.all.first().build().copy(
            installer = "Elektro Peeters", installerAddress = "Kerkstraat 5, 2000 Antwerpen", installerVat = "BE 0123.456.789",
            installerPhone = "+32 470 12 34 56", installerEmail = "info@peeters.be",
        ).let { it.copy(extraBoards = listOf(com.simpleelektrocad.core.model.NamedBoard("APP 1"))) }
        val pages = EplanLayout().layout(p)
        val covers = pages.withIndex().filter { it.value.title.startsWith("Titelblad") }
        assertEquals(2, covers.size)
        assertEquals(0, covers[0].index)
        val texts = { i: Int -> pages[i].shapes.filterIsInstance<com.simpleelektrocad.core.render.Shape.Text>().map { it.text } }
        val first = texts(0)
        assertTrue("EENDRAADSCHEMA" in first)
        assertTrue("BTW: BE 0123.456.789" in first && "Tel: +32 470 12 34 56" in first && "E-mail: info@peeters.be" in first)
        assertTrue(first.any { it.startsWith("Eendraadschema — ") }, "contents list the schema sheets")
        assertTrue("Titelblad · APP 1" == pages[covers[1].index].title)
        // the second cover lists APP 1's schema, not the main board's
        val second = texts(covers[1].index)
        assertTrue(second.any { it == "Eendraadschema — APP 1" } && second.none { it == "Eendraadschema — ${p.titleOf(p.root).let { t -> t }}" })
        // every title block shows the installer's BTW and contact
        assertTrue(texts(1).contains("BTW BE 0123.456.789") && texts(1).contains("+32 470 12 34 56 · info@peeters.be"))
        // the schema after a title sheet is not a "vervolg"
        assertTrue(texts(1).none { it.contains("vervolg") })
        // the screen draws no title sheets
        assertTrue(EplanLayout().layout(p, covers = false).none { it.title.startsWith("Titelblad") })
    }
}
