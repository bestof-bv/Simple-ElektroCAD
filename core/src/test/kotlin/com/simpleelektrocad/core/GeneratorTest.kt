package com.simpleelektrocad.core

import com.simpleelektrocad.core.ai.SchemaGenerator
import com.simpleelektrocad.core.ai.TextParser
import com.simpleelektrocad.core.io.ProjectJson
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.circuits
import com.simpleelektrocad.core.model.descendants
import com.simpleelektrocad.core.model.socketCount
import com.simpleelektrocad.core.model.lightCount
import com.simpleelektrocad.core.render.SchemaLayout
import com.simpleelektrocad.core.render.SvgExporter
import com.simpleelektrocad.core.rules.RuleEngine
import com.simpleelektrocad.core.rules.Severity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeneratorTest {
    private val ru = """
        Ввод 40A.
        Кухня: 10 розеток, варочная панель, духовка, посудомойка, 3 светильника
        Ванная: 2 розетки, 2 светильника, выключатель
        Гостиная: 7 розеток, 4 светильника, 2 выключателя
        Спальня: 4 розетки, светильник
        Гараж: стиральная машина, сушилка, зарядка электромобиля
    """.trimIndent()

    @Test
    fun parsesRussian() {
        val r = TextParser.parse(ru)
        val rooms = r.spec.rooms.associateBy { it.name }
        assertEquals(setOf("Keuken", "Badkamer", "Woonkamer", "Slaapkamer", "Garage"), rooms.keys)
        assertEquals(10, rooms["Keuken"]!!.items.first { it.type == BlockType.STOPCONTACT }.count)
        assertTrue(rooms["Keuken"]!!.items.any { it.type == BlockType.KOOKFORNUIS })
        assertTrue(rooms["Garage"]!!.items.any { it.type == BlockType.LAADPAAL })
        assertEquals(40, r.spec.mainAmpere)
    }

    @Test
    fun parsesDutch() {
        val r = TextParser.parse("keuken: 6 stopcontacten en kookplaat; badkamer: drie lichtpunten; aansluiting 63A driefasig")
        assertEquals(63, r.spec.mainAmpere)
        assertTrue(r.spec.threePhase)
        val bad = r.spec.rooms.first { it.name == "Badkamer" }
        assertEquals(3, bad.items.single().count)
    }

    @Test
    fun generatedSchemaIsCleanAndComplete() {
        val spec = TextParser.parse(ru).spec
        val root = SchemaGenerator.generate(spec)
        val findings = RuleEngine.check(root)
        // LOAD may legitimately warn (EV charger on 40 A single phase); everything else must be clean
        assertTrue(findings.none { it.severity != Severity.INFO && it.ruleId != "LOAD" }, findings.joinToString("\n") { it.message })
        assertEquals(10 + 2 + 7 + 4, root.socketCount())
        assertEquals(3 + 2 + 4 + 1, root.lightCount())
        assertTrue(root.circuits().all { it.socketCount() <= 8 })
        val types = root.descendants().map { it.type }.toSet()
        assertTrue(BlockType.LAADPAAL in types && BlockType.DROOGKAST in types)

        val drawing = SchemaLayout().layout(root, "Test")
        assertTrue(drawing.hitBoxes.size >= root.descendants().count())
        val svg = SvgExporter.toSvg(drawing)
        assertTrue(svg.startsWith("<?xml") && svg.contains("</svg>"))
        java.io.File("build/test-sample.svg").writeText(svg)

        // JSON round trip
        val p = Project(name = "Test", root = root)
        assertEquals(p, ProjectJson.decode(ProjectJson.encode(p)))
    }
}
