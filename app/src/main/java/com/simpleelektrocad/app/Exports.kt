package com.simpleelektrocad.app

import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.render.Drawing
import com.simpleelektrocad.core.render.DxfExporter
import com.simpleelektrocad.core.render.EplanLayout
import com.simpleelektrocad.core.render.SvgExporter
import com.simpleelektrocad.core.report.Bom
import com.simpleelektrocad.core.rules.RuleEngine
import com.simpleelektrocad.core.rules.Severity

/** Project exports; the platform saves or shares them ([PlatformUi.save]) and writes PDF ([Pdf]). */
object Exports {
    fun safeName(p: Project) = p.name.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").ifBlank { "eendraadschema" }

    /** EPLAN-style sheets, errors highlighted. */
    fun sheets(p: Project): List<Drawing> {
        val errors = RuleEngine.check(p).filter { it.severity == Severity.ERROR }.mapNotNull { it.blockId }.toSet()
        return EplanLayout().layout(p, errors)
    }

    fun PlatformUi.pdf(p: Project) = save("${safeName(p)}.pdf", "application/pdf") { Pdf.write(sheets(p), it) }

    /** All sheets side by side in one DXF (AutoCAD R12, millimetres). */
    fun PlatformUi.dxf(p: Project) = save("${safeName(p)}.dxf", "image/vnd.dxf") { it.write(DxfExporter.toDxf(sheets(p)).toByteArray(Charsets.US_ASCII)) }

    /** Bill of materials as CSV (semicolons, UTF-8 with BOM). */
    fun PlatformUi.bomCsv(p: Project) = save("${safeName(p)}_stuklijst.csv", "text/csv") { it.write(Bom.toCsv(Bom.of(p)).toByteArray()) }

    /** The sheet on the screen; its title ("Situatieschema · Gelijkvloers") names the file. */
    fun PlatformUi.svg(p: Project, sheet: Drawing) {
        val name = sheet.title.replace(Regex("[^\\p{L}\\p{N}]+"), "_").trim('_').ifBlank { "blad" }
        save("${safeName(p)}_$name.svg", "image/svg+xml") { it.write(SvgExporter.toSvg(sheet).toByteArray()) }
    }

    fun PlatformUi.json(name: String, text: String) = save(name, "application/json") { it.write(text.toByteArray()) }
}
