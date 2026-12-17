package com.simpleelektrocad.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.render.Drawing
import com.simpleelektrocad.core.render.SchemaLayout
import com.simpleelektrocad.core.render.SvgExporter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Exporter {
    private fun dir(ctx: Context) = File(ctx.cacheDir, "exports").apply { mkdirs() }

    private fun safeName(p: Project) = p.name.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").ifBlank { "eendraadschema" }

    fun drawingFor(p: Project): Drawing = SchemaLayout().layout(p.root, title(p))

    fun title(p: Project): String = buildString {
        append("Eendraadschema — ").append(p.name)
        if (p.address.isNotBlank()) append(" — ").append(p.address)
        if (p.installer.isNotBlank()) append(" — ").append(p.installer)
        append(" — ").append(SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).format(Date()))
    }

    fun svg(ctx: Context, p: Project): File =
        File(dir(ctx), "${safeName(p)}.svg").apply { writeText(SvgExporter.toSvg(drawingFor(p))) }

    fun json(ctx: Context, p: Project, text: String): File =
        File(dir(ctx), "${safeName(p)}.json").apply { writeText(text) }

    /** One A3-landscape-proportioned page, scaled so the whole schema fits. */
    fun pdf(ctx: Context, p: Project): File {
        val d = drawingFor(p)
        val pageW = 1191; val pageH = 842 // A3 landscape in PostScript points
        val scale = minOf(pageW / d.width, pageH / d.height, 1.5f)
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        page.canvas.drawColor(Color.WHITE)
        page.canvas.scale(scale, scale)
        ShapeRenderer.draw(page.canvas, d)
        doc.finishPage(page)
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
