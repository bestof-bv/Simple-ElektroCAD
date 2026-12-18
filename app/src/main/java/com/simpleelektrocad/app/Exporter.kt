package com.simpleelektrocad.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.render.Drawing
import com.simpleelektrocad.core.render.EplanLayout
import com.simpleelektrocad.core.render.SvgExporter
import com.simpleelektrocad.core.render.DxfExporter
import com.simpleelektrocad.core.report.Bom
import com.simpleelektrocad.core.rules.RuleEngine
import com.simpleelektrocad.core.rules.Severity
import java.io.File

object Exporter {
    private fun dir(ctx: Context) = File(ctx.cacheDir, "exports").apply { mkdirs() }

    private fun safeName(p: Project) = p.name.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").ifBlank { "eendraadschema" }

    /** EPLAN-style sheets, errors highlighted. */
    fun sheets(p: Project): List<Drawing> {
        val errors = RuleEngine.check(p).filter { it.severity == Severity.ERROR }.mapNotNull { it.blockId }.toSet()
        return EplanLayout().layout(p, errors)
    }

    fun svg(ctx: Context, p: Project, page: Int = 0): File {
        val pages = sheets(p)
        val d = pages[page.coerceIn(0, pages.lastIndex)]
        return File(dir(ctx), "${safeName(p)}_blad${page + 1}.svg").apply { writeText(SvgExporter.toSvg(d)) }
    }

    /** All sheets side by side in one DXF (AutoCAD R12, millimetres). */
    fun dxf(ctx: Context, p: Project): File =
        File(dir(ctx), "${safeName(p)}.dxf").apply { writeText(DxfExporter.toDxf(sheets(p)), Charsets.US_ASCII) }

    /** Bill of materials as CSV (semicolons, UTF-8 with BOM). */
    fun bomCsv(ctx: Context, p: Project): File =
        File(dir(ctx), "${safeName(p)}_stuklijst.csv").apply { writeText(Bom.toCsv(Bom.of(p))) }

    fun profileJson(ctx: Context, text: String): File = File(dir(ctx), "profiel.json").apply { writeText(text) }

    fun json(ctx: Context, p: Project, text: String): File =
        File(dir(ctx), "${safeName(p)}.json").apply { writeText(text) }

    /** All sheets as an A3-landscape PDF (sheet units are PostScript points). */
    fun pdf(ctx: Context, p: Project): File {
        val doc = PdfDocument()
        for ((i, d) in sheets(p).withIndex()) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(d.width.toInt(), d.height.toInt(), i + 1).create())
            page.canvas.drawColor(Color.WHITE)
            ShapeRenderer.draw(page.canvas, d)
            doc.finishPage(page)
        }
        val f = File(dir(ctx), "${safeName(p)}.pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        return f
    }

    fun share(ctx: Context, f: File, mime: String) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, f.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
