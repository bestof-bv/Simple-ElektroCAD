package com.simpleelektrocad.core

import com.simpleelektrocad.core.ai.Description
import com.simpleelektrocad.core.ai.LineStatus
import com.simpleelektrocad.core.ai.TextParser
import com.simpleelektrocad.core.i18n.I18n
import com.simpleelektrocad.core.i18n.Lang
import com.simpleelektrocad.core.io.ProjectJson
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Examples
import com.simpleelektrocad.core.model.Project
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DescriptionTest {

    private fun apply(p: Project, text: String): Project {
        val r = TextParser.parse(text)
        val a = Description.apply(p, r.parts, if (r.mainAmpereGiven) r.spec.mainAmpere else null, r.spec.threePhase)
        return p.copy(root = a.root)
    }

    @Test
    fun summaryRoundTripsThroughParser() {
        for (p in Examples.all.map { it.build() }) {
            val text = Description.summary(p)
            val back = TextParser.parse(text)
            assertTrue(back.unrecognized.isEmpty(), "unrecognised in:\n$text\n-> ${back.unrecognized}")
            // applying the summary of a schema to itself changes nothing
            val a = Description.apply(p, back.parts, null)
            assertEquals(false, a.changed, "summary changed the schema:\n$text")
        }
    }

    @Test
    fun summaryRoundTripsInEveryLanguage() {
        try {
            for (lang in Lang.entries) {
                I18n.lang = lang
                for (t in Description.countedTypes) for (n in listOf(1, 2, 5)) {
                    val q = Description.quantity(t, n)
                    val part = TextParser.parse("${Description.roomName("Keuken")}: $q").parts.single()
                    assertEquals(t, part.type, "$lang: '$q'")
                    assertEquals(n, part.count, "$lang: '$q'")
                    assertEquals("Keuken", part.room, "$lang: '$q'")
                }
                for (room in listOf("Badkamer", "Keuken", "Woonkamer", "Slaapkamer", "Kinderkamer", "Bureau", "Hal", "Toilet",
                    "Wasplaats", "Garage", "Berging", "Zolder", "Kelder", "Buiten", "Algemeen")) {
                    assertEquals(room, Description.canon(Description.roomName(room)), "$lang room $room")
                }
                for (p in Examples.all.map { it.build() }) {
                    val text = Description.summary(p)
                    val back = TextParser.parse(text)
                    assertTrue(back.unrecognized.isEmpty(), "$lang unrecognised in:\n$text\n-> ${back.unrecognized}")
                    assertEquals(p.root.poles >= 3, back.spec.threePhase, "$lang phase:\n$text")
                    assertEquals(false, Description.apply(p, back.parts, null).changed, "$lang summary changed the schema:\n$text")
                }
            }
        } finally {
            I18n.lang = Lang.RU
        }
    }

    @Test
    fun freshThenIncremental() {
        var p = Project()
        p = apply(p, "Кухня: 6 розеток, варочная панель; Ванная: 2 светильника, тостер")
        val inv = Description.inventory(p)
        assertEquals(6, inv["Keuken"]?.get(BlockType.STOPCONTACT))
        assertEquals(1, inv["Keuken"]?.get(BlockType.KOOKFORNUIS))
        val ovenBefore = p.root

        // set count, add, remove; other rooms untouched
        p = apply(p, "Кухня: 9 розеток. Ванная: +1 светильник. Гараж: розетка")
        val inv2 = Description.inventory(p)
        assertEquals(9, inv2["Keuken"]?.get(BlockType.STOPCONTACT))
        assertEquals(3, inv2["Badkamer"]?.get(BlockType.LICHTPUNT))
        assertEquals(1, inv2["Garage"]?.get(BlockType.STOPCONTACT))
        assertEquals(1, inv2["Keuken"]?.get(BlockType.KOOKFORNUIS))
        assertTrue(ovenBefore != p.root)

        p = apply(p, "Кухня: убрать варочную панель, -3 розетки")
        val inv3 = Description.inventory(p)
        assertEquals(6, inv3["Keuken"]?.get(BlockType.STOPCONTACT))
        assertEquals(null, inv3["Keuken"]?.get(BlockType.KOOKFORNUIS))
    }

    @Test
    fun linesAreMarked() {
        val r = TextParser.parse("Кухня: 2 розетки, тостер; Гараж: убрать духовку")
        val a = Description.apply(Examples.all[1].build(), r.parts, null)
        val st = a.lines.map { it.status }
        assertEquals(listOf(LineStatus.OK, LineStatus.UNKNOWN, LineStatus.NOT_FOUND), st)
    }

    @Test
    fun schemaChangesBecomeLines() {
        val p = Examples.all[1].build()
        val q = apply(p, "Кладовая: 2 розетки")
        val lines = Description.changes(p, q)
        assertTrue(lines.any { it.text == "Кладовая: +2 розетки" }, lines.toString())
        // the log is kept in the saved project
        val withLog = q.copy(descriptionLog = listOf(com.simpleelektrocad.core.ai.DescriptionEntry(com.simpleelektrocad.core.ai.DescSource.SCHEMA, lines = lines)))
        assertEquals(withLog.descriptionLog, ProjectJson.decode(ProjectJson.encode(withLog)).descriptionLog)
    }

    @Test
    fun shortDutchWords() {
        fun item(t: String) = com.simpleelektrocad.core.ai.TextParser.detectItem(t)
        kotlin.test.assertEquals(
            listOf(com.simpleelektrocad.core.model.BlockType.WARMTEPOMP, com.simpleelektrocad.core.model.BlockType.VERWARMING, com.simpleelektrocad.core.model.BlockType.VERWARMING, com.simpleelektrocad.core.model.BlockType.LICHTPUNT, com.simpleelektrocad.core.model.BlockType.LICHTPUNT, com.simpleelektrocad.core.model.BlockType.SCHAKELAAR, com.simpleelektrocad.core.model.BlockType.KRUISSCHAKELAAR),
            listOf("1 WP", "cv", "kachel", "3 led", "4 leds", "drukschakelaar", "kruisschakelaar").map(::item),
        )
        // a part of another word, or a unit, does not count
        kotlin.test.assertEquals(listOf(com.simpleelektrocad.core.model.BlockType.ZONNEPANELEN, com.simpleelektrocad.core.model.BlockType.TL_ARMATUUR, com.simpleelektrocad.core.model.BlockType.ACCUVERWARMING, null), listOf("12 zonnepanelen 440 Wp", "ledstrip", "accukachel", "volledig").map(::item))
    }
}
