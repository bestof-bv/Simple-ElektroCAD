package com.simpleelektrocad.core

import com.simpleelektrocad.core.io.DxfReader
import com.simpleelektrocad.core.io.ProjectJson
import com.simpleelektrocad.core.model.CircuitLines
import com.simpleelektrocad.core.model.CircuitLinks
import com.simpleelektrocad.core.model.Examples
import com.simpleelektrocad.core.model.PlanUnderlay
import com.simpleelektrocad.core.model.Plans
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.Underlays
import com.simpleelektrocad.core.render.DxfExporter
import com.simpleelektrocad.core.render.EplanLayout
import com.simpleelektrocad.core.render.PlanLayout
import com.simpleelektrocad.core.render.Shape
import com.simpleelektrocad.core.render.SvgExporter
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The architect's plan under a level (JPG, PNG, DXF) and the lines between the points of a circuit. */
class UnderlayTest {
    private fun dxf(vararg codes: Any) = codes.toList().chunked(2).joinToString("\r\n", postfix = "\r\n") { "${it[0]}\r\n${it[1]}" }
    private fun line(layer: String, x1: Any, y1: Any, x2: Any, y2: Any) = arrayOf<Any>(0, "LINE", 8, layer, 10, x1, 20, y1, 11, x2, 21, y2)
    private fun read(text: String) = DxfReader.read("plan.dxf", text.byteInputStream())
    private fun length(u: PlanUnderlay) = u.layers.sumOf { l -> l.segments().toList().chunked(4).sumOf { (a, b, c, d) -> hypot(c - a, d - b).toDouble() } } / 1000

    /** A house of 10 × 8 m in millimetres, a door leaf in a turned block, a hidden layer. */
    private val house = dxf(
        0, "SECTION", 2, "HEADER", 9, "\$INSUNITS", 70, 4, 0, "ENDSEC",
        0, "SECTION", 2, "TABLES", 0, "TABLE", 2, "LAYER", 0, "LAYER", 2, "HIDDEN", 70, 0, 62, -7, 0, "ENDTAB", 0, "ENDSEC",
        0, "SECTION", 2, "BLOCKS", 0, "BLOCK", 2, "DOOR", 10, 0, 20, 0, *line("0", 0, 0, 900, 0), 0, "ENDBLK", 0, "ENDSEC",
        0, "SECTION", 2, "ENTITIES",
        0, "LWPOLYLINE", 8, "WALLS", 90, 4, 70, 1, 10, 0, 20, 0, 10, 10000, 20, 0, 10, 10000, 20, 8000, 10, 0, 20, 8000,
        0, "INSERT", 8, "DOORS", 2, "DOOR", 10, 2000, 20, 0, 50, 90,
        *line("HIDDEN", 0, 0, 50000, 0),
        0, "TEXT", 8, "WALLS", 10, 5, 20, 5, 40, 200, 1, "Keuken",
        0, "ENDSEC", 0, "EOF",
    )

    @Test
    fun readsWallsAndBlocksInMetres() {
        val r = read(house)
        val u = r.underlay
        assertEquals(10.0, u.w, 1e-6); assertEquals(8.0, u.h, 1e-6)
        assertEquals(listOf("DOORS", "WALLS"), u.layers.map { it.name })
        assertEquals(36.0 + 0.9, length(u), 1e-3)
        assertEquals(false, r.guessed)
        // the door stands on the lower wall and points up: y goes down on the plan
        val door = u.layers.first { it.name == "DOORS" }.segments()
        assertEquals(listOf(-3000f, 4000f, -3000f, 3100f), door.toList())
    }

    @Test
    fun curvesFollowTheirCircle() {
        // half a circle as a bulge of 1, and as an arc
        val bulge = read(dxf(0, "SECTION", 2, "ENTITIES", 0, "LWPOLYLINE", 8, "A", 70, 0, 10, 0, 20, 0, 42, 1, 10, 10, 20, 0, 0, "ENDSEC", 0, "EOF")).underlay
        val arc = read(dxf(0, "SECTION", 2, "ENTITIES", 0, "ARC", 8, "A", 10, 5, 20, 0, 40, 5, 50, 180, 51, 360, 0, "ENDSEC", 0, "EOF")).underlay
        for (u in listOf(bulge, arc)) { assertEquals(Math.PI * 5, length(u), 0.05); assertEquals(5.0, u.h, 0.01) }
        // a positive bulge turns left: from (0,0) to (10,0) it passes below the chord, on the plan at a larger y
        assertTrue(bulge.layers[0].segments().toList().chunked(4).any { it[1] > 2400 })
        assertEquals(bulge.layers[0].segments().size, arc.layers[0].segments().size)
    }

    @Test
    fun guessesTheUnitWhenTheFileIsWrong() {
        // a drawing in centimetres that says inches
        val r = read(dxf(0, "SECTION", 2, "HEADER", 9, "\$INSUNITS", 70, 1, 0, "ENDSEC", 0, "SECTION", 2, "ENTITIES", *line("0", 0, 0, 1200, 0), *line("0", 0, 0, 0, 50000), 0, "ENDSEC", 0, "EOF"))
        assertTrue(r.guessed); assertEquals(50.0, r.underlay.h, 1e-6)
    }

    @Test
    fun saysWhyAFileCantBeUsed() {
        assertEquals(Underlays.Kind.DWG, Underlays.kindOf("AC1032....".toByteArray()))
        assertEquals(Underlays.Kind.PDF, Underlays.kindOf("%PDF-1.7".toByteArray()))
        assertEquals(Underlays.Kind.DXF, Underlays.kindOf(house.toByteArray()))
        assertEquals(Underlays.Kind.DXF, Underlays.kindOf("999\nmade by x\n  0\nSECTION\n".toByteArray()))
        assertEquals(Underlays.Kind.IMAGE, Underlays.kindOf(byteArrayOf(-1, -40, -1)))
        assertNotNull(Underlays.refusal(Underlays.Kind.DWG)); assertNull(Underlays.refusal(Underlays.Kind.DXF))
        assertFailsWith<IllegalStateException> { read("hello\nworld\n") }
        assertFailsWith<IllegalStateException> { read(dxf(0, "SECTION", 2, "ENTITIES", 0, "ENDSEC", 0, "EOF")) }
    }

    @Test
    fun scaleFromAKnownDistance() {
        val u = PlanUnderlay("p", 5.0, 4.0, 10.0, 8.0)
        // two points 2 m apart that are 3 m in reality
        val c = u.calibrated(1.0, 1.0, 3.0, 1.0, 3.0)
        assertEquals(1.5, c.scale, 1e-9)
        // the first point still shows the same spot of the picture
        assertEquals((1.0 - u.x) / u.scale, (1.0 - c.x) / c.scale, 1e-9)
        assertEquals(u, u.calibrated(1.0, 1.0, 1.0, 1.0, 3.0))
        assertEquals(listOf(1.0, -1.0, 9.0, 9.0), u.turned(90.0).bounds().map { Math.round(it * 1e6) / 1e6 })
        assertEquals(-90.0, u.turned(270.0).rotation, 1e-9)
    }

    private fun example(): Project = Examples.all[3].build()

    @Test
    fun printedOnlyWhenAsked() {
        val p = example(); val lvl = p.plan.levels.first()
        val u = Underlays.placed(read(house).underlay, lvl)
        fun sheets(u: PlanUnderlay) = EplanLayout().layout(Underlays.set(p, lvl.id, u), emptySet())
        fun shown(d: List<com.simpleelektrocad.core.render.Drawing>) = d.sumOf { s -> s.shapes.count { it is Shape.Underlay } }
        assertEquals(0, shown(sheets(u)))
        val printed = sheets(u.copy(print = true))
        assertTrue(shown(printed) > 0)
        assertTrue(DxfExporter.toDxf(printed).contains("8\r\nOEC_GRONDPLAN"))
        val svg = SvgExporter.toSvg(printed.first { s -> s.shapes.any { it is Shape.Underlay } })
        assertTrue(svg.contains("grondplan"))
        javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(svg.byteInputStream())
        // on the screen it shows without being printed, and it is under everything else
        val screen = PlanLayout().sheet(Underlays.set(p, lvl.id, u), lvl.copy(underlay = u), null)
        assertTrue(screen.first.shapes.any { it is Shape.Underlay })
        assertTrue(PlanLayout().sheet(p, lvl.copy(underlay = u.copy(visible = false)), null).first.shapes.none { it is Shape.Underlay })
    }

    @Test
    fun isSavedWithTheProjectButNotSentToTheAi() {
        val p = example(); val lvl = p.plan.levels.first()
        val n = Underlays.set(p, lvl.id, read(house).underlay)
        assertEquals(n, ProjectJson.decode(ProjectJson.encode(n)))
        assertEquals(p, Underlays.strip(n))
    }

    @Test
    fun roomDrawnOverThePlan() {
        val p = example(); val lvl = p.plan.levels.first(); val r = lvl.rooms.first()
        val (n, room) = Plans.addRoomAt(p, lvl.id, "", r.x - 3.0, r.y + 0.04, r.x + 0.1, r.y + 2.0)
        assertNotNull(room)
        // the corner near the wall of the other room sticks to it
        assertEquals(r.x, room.x + room.w, 1e-9); assertEquals(r.y, room.y, 1e-9)
        assertEquals(lvl.rooms.size + 1, n.plan.levels.first().rooms.size)
        assertNull(Plans.addRoomAt(p, lvl.id, "", 1.0, 1.0, 1.2, 4.0).second)
    }

    @Test
    fun circuitLinesJoinEveryPointOnce() {
        val p = example(); val lvl = p.plan.levels.first()
        val links = CircuitLinks.of(p, lvl)
        assertTrue(links.isNotEmpty())
        // both ends on the same circuit, and no more lines than points
        for (k in links) for (i in listOf(k.from, k.to)) assertEquals(k.circuitId, CircuitLinks.circuitOf(p, i.blockId))
        assertTrue(links.size < lvl.items.size)
        fun drawing(lines: CircuitLines, active: String? = null) =
            p.copy(plan = p.plan.copy(circuitLines = lines)).let { PlanLayout().sheet(it, it.plan.levels.first(), null, active = active).first }
        val none = drawing(CircuitLines.NONE); val all = drawing(CircuitLines.ALL)
        assertEquals(PlanLayout().sheet(p, lvl, null).first, none)
        assertTrue(all.shapes.size > none.shapes.size)
        assertTrue(all.shapes.none { faint(it) })
        val id = links.first().circuitId
        val one = drawing(CircuitLines.ACTIVE, id)
        assertTrue(one.shapes.size < all.shapes.size && one.shapes.any { faint(it) })
        // in print every circuit is alike
        val printed = p.copy(plan = p.plan.copy(circuitLines = CircuitLines.ACTIVE))
        assertTrue(EplanLayout().layout(printed, emptySet()).all { d -> d.shapes.none(::faint) })
    }

    private fun faint(s: Shape) = (s is Shape.Line && s.color == Shape.Color.FAINT) || (s is Shape.Text && s.color == Shape.Color.FAINT)

    @Test
    fun largeDrawingKeepsTheLongLines() {
        val codes = ArrayList<Any>()
        codes.addAll(listOf(0, "SECTION", 2, "ENTITIES"))
        for (i in 0 until 60_000) codes.addAll(line("HATCH", 1 + i % 9, 1, 1.1 + i % 9, 1.1))
        for (i in 0..9) codes.addAll(line("WALL", i, 0, i, 8))
        codes.addAll(listOf(0, "ENDSEC", 0, "EOF"))
        val r = read(dxf(*codes.toTypedArray()))
        assertTrue(r.skipped > 0)
        assertTrue(r.underlay.layers.sumOf { it.segments().size / 4 } <= DxfReader.MAX_POINTS)
        assertTrue(abs(r.underlay.layers.first { it.name == "WALL" }.segments().size / 4 - 10) == 0)
    }
}
