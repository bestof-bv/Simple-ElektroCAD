package com.simpleelektrocad.core.render

import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.render.Shape.Anchor
import com.simpleelektrocad.core.render.Shape.Color
import com.simpleelektrocad.core.render.Shape.Line
import com.simpleelektrocad.core.render.Shape.Rect
import com.simpleelektrocad.core.render.Shape.Text
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** A3 landscape sheet (1 unit = 1 pt) with column / row references and the title block, shared by all sheet kinds. */
object SheetFrame {
    const val PAGE_W = 1191f
    const val PAGE_H = 842f
    const val FRAME = 12f
    const val STRIP = 16f
    const val TB_H = 86f
    private const val COLS = 10
    private val ROWS = listOf("A", "B", "C", "D", "E", "F")

    /** Drawing area inside the frame strips and above the title block. */
    const val AREA_L = FRAME + STRIP + 14f
    const val AREA_R = PAGE_W - FRAME - STRIP - 14f
    const val AREA_T = FRAME + STRIP + 40f
    const val AREA_B = PAGE_H - FRAME - STRIP - TB_H - 10f

    /**
     * Frame and title block.
     * @param title board or sheet title shown in the "Bordnummer" cell
     * @param kind sheet kind ("Eendraadschema", "Situatieschema", "Stuklijst", …)
     * @param sheet "Blad n / N"
     * @param info an extra line for the title block (e.g. the modules of the board)
     */
    fun shapes(project: Project, title: String, kind: String, sheet: String, info: String = ""): List<Shape> {
        val s = mutableListOf<Shape>()
        val l = FRAME; val t = FRAME; val r = PAGE_W - FRAME; val b = PAGE_H - FRAME
        s += Rect(l, t, r - l, b - t, 1.2f)
        s += Rect(l + STRIP, t + STRIP, r - l - 2 * STRIP, b - t - 2 * STRIP, 1.2f)
        val colW = (r - l - 2 * STRIP) / COLS
        for (i in 0 until COLS) {
            val x = l + STRIP + i * colW
            if (i > 0) { s += Line(x, t, x, t + STRIP, 0.8f); s += Line(x, b - STRIP, x, b, 0.8f) }
            s += Text(x + colW / 2, t + 11.5f, "${i + 1}", 8f, anchor = Anchor.MIDDLE, color = Color.MUTED)
            s += Text(x + colW / 2, b - 4.5f, "${i + 1}", 8f, anchor = Anchor.MIDDLE, color = Color.MUTED)
        }
        val rowH = (b - t - 2 * STRIP) / ROWS.size
        for ((i, name) in ROWS.withIndex()) {
            val y = t + STRIP + i * rowH
            if (i > 0) { s += Line(l, y, l + STRIP, y, 0.8f); s += Line(r - STRIP, y, r, y, 0.8f) }
            s += Text(l + STRIP / 2, y + rowH / 2 + 3, name, 8f, anchor = Anchor.MIDDLE, color = Color.MUTED)
            s += Text(r - STRIP / 2, y + rowH / 2 + 3, name, 8f, anchor = Anchor.MIDDLE, color = Color.MUTED)
        }
        // title block
        val tbT = b - STRIP - TB_H; val tbL = l + STRIP; val tbR = r - STRIP; val tbB = b - STRIP
        s += Line(tbL, tbT, tbR, tbT, 1.2f)
        // AREI 3.1.2: number, version and date; name, hoedanigheid and BTW of the one responsible; the address;
        // and room for the signatures (the one responsible and the erkend organisme sign the conform drawings)
        val cols = listOf(0f, 225f, 390f, 555f, 735f, 865f, 995f).map { tbL + it }
        cols.drop(1).forEach { s += Line(it, tbT, it, tbB, 0.8f) }
        fun cell(x: Float, cellTitle: String, vararg lines: String, big: Boolean = false) {
            s += Text(x + 6, tbT + 12, cellTitle, 7f, color = Color.MUTED)
            lines.filter { it.isNotBlank() }.forEachIndexed { i, txt ->
                s += Text(x + 6, tbT + (if (big) 34f else 26f) + i * 11.5f, txt, if (big && i == 0) 14f else 9f, bold = big && i == 0)
            }
        }
        cell(
            cols[0], "Verantwoordelijke uitvoering", project.installer.ifBlank { "Simple ElektroCAD" },
            project.capacityText + project.installerVat.let { if (it.isBlank()) "" else " · BTW $it" }, project.installerAddress, project.installerContact, big = true,
        )
        cell(cols[1], "Bedrijf / Klant", project.client, project.clientAddress)
        cell(cols[2], "Installatie-adres", project.address)
        cell(cols[3], "Bordnummer", project.boardNumber.ifBlank { "—" }, title, "Type: $kind", info)
        fun signature(x: Float, who: String) {
            s += Text(x + 6, tbT + 12, who, 7f, color = Color.MUTED)
            s += Text(x + 6, tbT + 21, "handtekening en datum", 7f, color = Color.MUTED)
        }
        signature(cols[4], "Verantwoordelijke uitvoering")
        signature(cols[5], "Erkend organisme")
        val today = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        cell(cols[6], "Nummer / versie / datum", "Versie ${project.version.ifBlank { "1" }} van $today", "Gemaakt: ${project.createdOn.ifBlank { today }}",
            project.drawnBy.let { if (it.isBlank()) "" else "Getekend: $it" }, sheet)
        s += Text(tbR - 6, tbB - 6, "AREI / RGIE", 7f, anchor = Anchor.END, color = Color.MUTED)
        return s
    }
}
