package com.simpleelektrocad.core

import com.simpleelektrocad.core.i18n.Lang
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ManualTest {
    @Test
    fun everyLanguageHasAManual() {
        assertEquals("https://bestof-bv.github.io/Simple-ElektroCAD/manual/manual-fr.pdf", Manual.pdfUrl(Lang.FR))
        // the website publishes docs/manual-<code>.pdf under these links
        for (l in Lang.entries) assertTrue(File("../docs/manual-${l.code}.pdf").isFile, "docs/manual-${l.code}.pdf")
    }
}
