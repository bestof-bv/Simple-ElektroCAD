package com.simpleelektrocad.core

import com.simpleelektrocad.core.io.ProjectJson
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.BoardViews
import com.simpleelektrocad.core.model.Boards
import com.simpleelektrocad.core.model.Examples
import com.simpleelektrocad.core.model.insert
import com.simpleelektrocad.core.model.walk
import com.simpleelektrocad.core.render.BoardViewLayout
import com.simpleelektrocad.core.render.SvgExporter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BoardViewTest {

    @Test
    fun everyDeviceOnARailOnce() {
        val dir = java.io.File("build/visual").apply { mkdirs() }
        for ((e, ex) in Examples.all.withIndex()) {
            val p = ex.build()
            for ((i, rb) in Boards.all(p).withIndex()) {
                val (r, b) = rb
                val a = BoardViews.arrangement(p, b)
                val placed = a.rows.flatten().mapNotNull { it.block?.id }
                assertEquals(BoardViews.devices(b).map { it.id }.sorted(), placed.sorted())
                a.rows.forEach { row -> assertTrue(row.sumOf { it.modules } <= a.rowWidth) }
                val (d, _) = BoardViewLayout.sheet(p, r, b, Boards.title(p, r, b), null)
                dir.resolve("board_ex${e}_b$i.svg").writeText(SvgExporter.toSvg(d))
            }
        }
    }

    @Test
    fun editsSurviveSchemaChanges() {
        var p = Examples.all[1].build()
        val (_, b) = Boards.all(p).first()
        val first = BoardViews.arrangement(p, b).rows[0]
        val second = first[1].block!!.id
        // move the second device to the left, put a spare module in front of it
        p = BoardViews.move(p, b, 0, 1, -1, 0)
        assertEquals(second, BoardViews.arrangement(p, b).rows[0][0].block?.id)
        p = BoardViews.insertSpare(p, b, 0, 0)
        assertTrue(BoardViews.arrangement(p, b).rows[0][0].isSpare)
        p = BoardViews.move(p, b, 0, 1, 0, 1)
        assertEquals(second, BoardViews.arrangement(p, b).rows[1][1].block?.id)

        // a circuit added later appears on a rail, the manual order stays
        val rcd = p.root.walk().first { it.type == BlockType.DIFFERENTIEEL }
        val k = Block.create(BlockType.AUTOMAAT)
        p = p.copy(root = p.root.insert(rcd.id, k))
        val b2 = Boards.all(p).first().second
        val a = BoardViews.arrangement(p, b2)
        assertTrue(a.manual)
        assertTrue(a.rows.flatten().any { it.block?.id == k.id })
        assertEquals(second, a.rows[1][1].block?.id)

        // saved with the project; reset gives the automatic arrangement again
        assertEquals(p.boardViews, ProjectJson.decode(ProjectJson.encode(p)).boardViews)
        assertTrue(!BoardViews.arrangement(BoardViews.reset(p, b2.id), b2).manual)
        val w = BoardViews.setWidth(p, b2, 18)
        assertEquals(18, BoardViews.arrangement(w, b2).rowWidth)
    }
}

class ApplianceSymbolsTest {
    @Test
    fun everyKnownApplianceHasAPictogram() {
        val shapes = mutableListOf<com.simpleelektrocad.core.render.Shape>()
        val types = com.simpleelektrocad.core.render.ApplianceSymbols.types.toList()
        for ((i, t) in types.withIndex()) {
            val before = shapes.size
            com.simpleelektrocad.core.render.ApplianceSymbols.draw(t, 60f + (i % 7) * 150f, 80f + (i / 7) * 150f, 80f, shapes)
            assertTrue(shapes.size - before >= 2, "no pictogram for $t")
            shapes += com.simpleelektrocad.core.render.Shape.Text(60f + (i % 7) * 150f, 140f + (i / 7) * 150f, t.nl, 10f, anchor = com.simpleelektrocad.core.render.Shape.Anchor.MIDDLE)
        }
        val d = com.simpleelektrocad.core.render.Drawing(1100f, 400f, shapes, emptyList())
        java.io.File("build/visual").apply { mkdirs() }.resolve("appliances.svg").writeText(SvgExporter.toSvg(d))
        // the words are understood and land in the description again
        val r = com.simpleelektrocad.core.ai.TextParser.parse(
            "Кухня: холодильник, микроволновка, кофемашина; Гараж: морозильник, насос, тепловой насос; Сауна: сауна; Улица: солнечные панели"
        )
        assertEquals(
            listOf(BlockType.KOELKAST, BlockType.MICROGOLF, BlockType.KOFFIEMACHINE, BlockType.DIEPVRIES, BlockType.POMP,
                BlockType.WARMTEPOMP, BlockType.SAUNA, BlockType.ZONNEPANELEN),
            r.parts.filter { it.recognized }.map { it.type },
        )
    }
}

class EnclosureTest {
    private fun demo(): com.simpleelektrocad.core.model.Project {
        fun k(a: Int, poles: Int = 2, modules: Int? = null, vararg c: Block) =
            Block.create(BlockType.AUTOMAAT).copy(ampere = a, poles = poles, modules = modules, children = c.toList())
        val rcd30 = Block.create(BlockType.DIFFERENTIEEL).copy(label = "Differentieel 30mA", ampere = 40, sensitivityMa = 30, children = listOf(
            k(20, 2, 1, Block.create(BlockType.STOPCONTACT).copy(count = 4, room = "Keuken")),
            k(20, 2, 1, Block.create(BlockType.WASMACHINE).copy(room = "Berging")),
            k(16, 1, null, Block.create(BlockType.LICHTPUNT).copy(count = 3, room = "Hal")),
        ))
        val main = Block.create(BlockType.DIFFERENTIEEL).copy(label = "Hoofddifferentieel", ampere = 40, sensitivityMa = 300, children = listOf(
            rcd30,
            k(16, 2, null, Block.create(BlockType.TELERUPTOR).copy(label = "Teleruptor hal", children = listOf(Block.create(BlockType.LICHTPUNT).copy(count = 2)))),
            k(16, 2, null, Block.create(BlockType.MODULAIR).copy(label = "Contactor boiler", children = listOf(Block.create(BlockType.BOILER)))),
            k(10, 2, null, Block.create(BlockType.TRANSFORMATOR).copy(label = "Bel")),
            k(20, 4, null, Block.create(BlockType.KOOKFORNUIS).copy(poles = 4)),
        ))
        val root = Block.create(BlockType.AANSLUITING).copy(label = "TELLER", children = listOf(
            Block.create(BlockType.HOOFDSCHAKELAAR).copy(ampere = 40, children = listOf(main)),
        ))
        return com.simpleelektrocad.core.model.Project(name = "Demo bord", root = root)
    }

    @Test
    fun widthsEnclosuresAndBusbars() {
        var p = demo()
        val board = p.root
        val compact = p.root.walk().first { it.isCompact1PN }
        assertEquals(1, com.simpleelektrocad.core.calc.BoardSize.modules(compact))
        assertEquals("1P+N", compact.polesText)
        // the contactor has no width yet: shown and counted as one module, flagged
        val a0 = BoardViews.arrangement(p, board)
        assertEquals(1, a0.unknownSize.size)
        assertTrue(a0.suggested && a0.enclosure != null)
        // busbars: the three breakers of the 30 mA RCD, the four of the main RCD on their rail(s)
        val bars = BoardViews.busbars(a0, p.root)
        assertTrue(bars.isNotEmpty())
        assertTrue(bars.all { it.to > it.from })

        // a Hager Volta 1×12 is too small: the arrangement says how many rails are missing
        p = BoardViews.setEnclosure(p, board, "volta-1")
        val a1 = BoardViews.arrangement(p, board)
        assertEquals(12, a1.rowWidth)
        assertTrue(a1.overflowRows > 0)
        assertTrue(!a1.suggested)
        // free size
        p = BoardViews.setCustom(p, board, 20, 3)
        val a2 = BoardViews.arrangement(p, board)
        assertTrue(a2.custom && a2.rowWidth == 20 && a2.rows.size >= 3)
        // the bill of materials names the enclosure and the busbars
        val bom = com.simpleelektrocad.core.report.Bom.of(p).map { it.description }
        assertTrue(bom.any { it.startsWith("Verdeelkast") && it.contains("vrije maat") }, bom.toString())
        assertTrue(bom.any { it.startsWith("Kamrail") }, bom.toString())
        assertTrue(bom.any { it.contains("Automaat 1P+N") }, bom.toString())

        p = BoardViews.setEnclosure(p, board, "gamma-3")
        val (d, _) = com.simpleelektrocad.core.render.BoardViewLayout.sheet(p, p.root, board, "Demo bord", null)
        java.io.File("build/visual").apply { mkdirs() }.resolve("board_demo.svg").writeText(SvgExporter.toSvg(d))
    }
}
