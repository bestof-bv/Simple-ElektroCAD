package com.simpleelektrocad.core

import com.simpleelektrocad.core.i18n.I18n
import com.simpleelektrocad.core.i18n.Lang
import com.simpleelektrocad.core.i18n.tr
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.ObjectPreset
import com.simpleelektrocad.core.model.OpeningKind
import com.simpleelektrocad.core.model.Standards
import com.simpleelektrocad.core.model.WallSide
import com.simpleelektrocad.core.model.WetKind
import com.simpleelektrocad.core.report.Bom
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class I18nTest {

    /** Every tr("…") literal of core, app and desktop, unescaped. */
    private fun sourceKeys(): Set<String> {
        val root = File("..").canonicalFile
        val lit = Regex("""\btr\(\s*"((?:[^"\\]|\\.)*)"""")
        val keys = LinkedHashSet<String>()
        for (d in listOf("core/src/main", "app/src/main", "desktop/src/main")) {
            File(root, d).walkTopDown().filter { it.extension == "kt" }.sortedBy { it.path }.forEach { f ->
                lit.findAll(f.readText()).forEach { m ->
                    keys += m.groupValues[1].replace(Regex("""\\(.)""")) { when (it.groupValues[1]) { "n" -> "\n"; "t" -> "\t"; else -> it.groupValues[1] } }
                }
            }
        }
        return keys
    }

    private fun enumKeys(): List<String> =
        BlockType.entries.map { it.ru } + com.simpleelektrocad.core.model.SmartControl.entries.map { it.ru } + Standards.InstallMethod.entries.map { it.ru } + WetKind.entries.map { it.ru } +
            ObjectPreset.entries.map { it.ru } + WallSide.entries.map { it.ru } + OpeningKind.entries.map { it.ru } + Bom.Group.entries.map { it.ru }

    private val placeholder = Regex("""\{\d+}""")

    @Test
    fun everyTextIsTranslated() {
        val keys = (sourceKeys() + enumKeys()).distinct()
        assertTrue(keys.size > 300, "only ${keys.size} keys found")
        val table = I18n.entries()
        val missing = keys.filter { k -> table[k]?.all { it.isNotBlank() } != true }
        if (missing.isNotEmpty()) {
            File("build").mkdirs()
            File("build/i18n-missing.tsv").writeText(missing.joinToString("\n") { it.replace("\n", "\\n") } + "\n")
        }
        assertTrue(missing.isEmpty(), "${missing.size} texts without NL/FR/EN translation (see core/build/i18n-missing.tsv), e.g. ${missing.take(5)}")
        for ((k, row) in table) {
            val want = placeholder.findAll(k).map { it.value }.toSet()
            row.forEachIndexed { i, t ->
                assertEquals(want, placeholder.findAll(t).map { it.value }.toSet(), "placeholders of ${Lang.entries[i + 1]} '$t' for '$k'")
            }
        }
    }

    @Test
    fun noUnusedTranslations() {
        val keys = (sourceKeys() + enumKeys()).toSet()
        val unused = I18n.entries().keys.filter { it !in keys }
        assertTrue(unused.isEmpty(), "translations nobody uses: $unused")
    }

    @Test
    fun formatsInEveryLanguage() {
        try {
            I18n.lang = Lang.EN
            assertEquals("Socket", BlockType.STOPCONTACT.let { tr(it.ru) })
            I18n.lang = Lang.RU
            assertEquals("Розетка", tr(BlockType.STOPCONTACT.ru))
            assertEquals("x 5", tr("x {0}", 5))
        } finally {
            I18n.lang = Lang.RU
        }
    }
}
