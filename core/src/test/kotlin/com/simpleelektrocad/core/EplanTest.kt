package com.simpleelektrocad.core

import com.simpleelektrocad.core.model.Examples
import com.simpleelektrocad.core.render.EplanLayout
import com.simpleelektrocad.core.render.SvgExporter
import com.simpleelektrocad.core.rules.RuleEngine
import com.simpleelektrocad.core.rules.Severity
import kotlin.test.Test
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
                assertTrue(d.hitBoxes.isNotEmpty() || n > 0)
                java.io.File(dir, "ex${i}_p${n + 1}.svg").writeText(SvgExporter.toSvg(d))
            }
        }
    }
}
