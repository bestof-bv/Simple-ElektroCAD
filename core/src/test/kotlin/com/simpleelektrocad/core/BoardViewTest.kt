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
