package com.simpleelektrocad.core.render

import java.util.Locale

/**
 * Writes sheets as an AutoCAD R12 ASCII DXF in millimetres (1 pt = 25.4 / 72 mm), the sheets side by side.
 * Only plain entities (LINE, POLYLINE, CIRCLE, TEXT) are used, so every CAD program can read it.
 * Layers follow the colours of the drawing: OEC_INK, OEC_MUTED, OEC_ACCENT, OEC_ERROR.
 * Printed lines of the architect's plan have a layer of their own, OEC_GRONDPLAN; a picture can't be in an R12 file.
 * Characters outside ASCII are written as \U+XXXX, which AutoCAD and most readers show as the character.
 */
object DxfExporter {
    const val MM_PER_PT = 25.4 / 72.0
    private const val GAP_MM = 20.0
    private const val UNDERLAY = "OEC_GRONDPLAN"

    private fun layer(c: Shape.Color) = "OEC_${c.name}"

    private fun n(v: Double) = String.format(Locale.ROOT, "%.3f", v)

    /** Escapes text for DXF R12: non-ASCII as \U+XXXX. */
    fun escape(s: String): String = buildString {
        for (ch in s) {
            when {
                ch.code in 32..126 -> append(ch)
                ch == '\t' -> append(' ')
                ch.code < 32 -> {}
                else -> append("\\U+").append(String.format(Locale.ROOT, "%04X", ch.code))
            }
        }
    }

    fun toDxf(sheets: List<Drawing>): String {
        val sb = StringBuilder()
        fun g(code: Int, value: String) { sb.append(code).append("\r\n").append(value).append("\r\n") }
        fun g(code: Int, value: Double) = g(code, n(value))
        fun g(code: Int, value: Int) = g(code, value.toString())

        val widthMm = sheets.sumOf { it.width * MM_PER_PT } + GAP_MM * maxOf(0, sheets.size - 1)
        val heightMm = sheets.maxOfOrNull { it.height * MM_PER_PT } ?: 0.0

        // header: units mm, extents
        g(0, "SECTION"); g(2, "HEADER")
        g(9, "\$ACADVER"); g(1, "AC1009")
        g(9, "\$INSUNITS"); g(70, 4)
        g(9, "\$EXTMIN"); g(10, 0.0); g(20, 0.0)
        g(9, "\$EXTMAX"); g(10, widthMm); g(20, heightMm)
        g(0, "ENDSEC")

        // tables: line type and layers
        g(0, "SECTION"); g(2, "TABLES")
        g(0, "TABLE"); g(2, "LTYPE"); g(70, 1)
        g(0, "LTYPE"); g(2, "CONTINUOUS"); g(70, 0); g(3, "Solid line"); g(72, 65); g(73, 0); g(40, 0.0)
        g(0, "ENDTAB")
        g(0, "TABLE"); g(2, "LAYER"); g(70, Shape.Color.entries.size + 1)
        for (c in Shape.Color.entries) {
            g(0, "LAYER"); g(2, layer(c)); g(70, 0); g(62, c.aci); g(6, "CONTINUOUS")
        }
        g(0, "LAYER"); g(2, UNDERLAY); g(70, 0); g(62, 9); g(6, "CONTINUOUS")
        g(0, "ENDTAB")
        g(0, "TABLE"); g(2, "STYLE"); g(70, 1)
        g(0, "STYLE"); g(2, "STANDARD"); g(70, 0); g(40, 0.0); g(41, 1.0); g(50, 0.0); g(71, 0); g(42, 2.5); g(3, "txt"); g(4, "")
        g(0, "ENDTAB")
        g(0, "ENDSEC")

        g(0, "SECTION"); g(2, "ENTITIES")
        var ox = 0.0
        for (d in sheets) {
            val h = d.height
            fun x(v: Float) = ox + v * MM_PER_PT
            fun y(v: Float) = (h - v) * MM_PER_PT
            fun polyline(points: List<Pair<Float, Float>>, closed: Boolean, col: Shape.Color, width: Float) {
                g(0, "POLYLINE"); g(8, layer(col)); g(66, 1); g(10, 0.0); g(20, 0.0); g(30, 0.0)
                g(70, if (closed) 1 else 0)
                g(40, width * MM_PER_PT); g(41, width * MM_PER_PT)
                for ((px, py) in points) { g(0, "VERTEX"); g(8, layer(col)); g(10, x(px)); g(20, y(py)); g(30, 0.0) }
                g(0, "SEQEND"); g(8, layer(col))
            }
            for (s in d.shapes) when (s) {
                is Shape.Underlay -> {
                    val a = Math.toRadians(s.plan.rotation); val c = kotlin.math.cos(a) * s.perMm; val sn = kotlin.math.sin(a) * s.perMm
                    val (l, t, r, b) = s.clip
                    for (layer in s.layers) {
                        val v = layer.segments()
                        for (i in v.indices step 4) {
                            val x1 = (s.cx + v[i] * c - v[i + 1] * sn).toFloat(); val y1 = (s.cy + v[i] * sn + v[i + 1] * c).toFloat()
                            val x2 = (s.cx + v[i + 2] * c - v[i + 3] * sn).toFloat(); val y2 = (s.cy + v[i + 2] * sn + v[i + 3] * c).toFloat()
                            if (minOf(x1, x2) < l || maxOf(x1, x2) > r || minOf(y1, y2) < t || maxOf(y1, y2) > b) continue
                            g(0, "LINE"); g(8, UNDERLAY); g(10, x(x1)); g(20, y(y1)); g(30, 0.0); g(11, x(x2)); g(21, y(y2)); g(31, 0.0)
                        }
                    }
                }
                is Shape.Line -> if (s.width >= 2.5f) {
                    // walls and buses keep their thickness
                    polyline(listOf(s.x1 to s.y1, s.x2 to s.y2), false, s.color, s.width)
                } else {
                    g(0, "LINE"); g(8, layer(s.color))
                    g(10, x(s.x1)); g(20, y(s.y1)); g(30, 0.0)
                    g(11, x(s.x2)); g(21, y(s.y2)); g(31, 0.0)
                }
                is Shape.Polyline -> if (s.points.size >= 2) polyline(s.points, false, s.color, 0f)
                is Shape.Rect -> polyline(listOf(s.x to s.y, s.x + s.w to s.y, s.x + s.w to s.y + s.h, s.x to s.y + s.h), true, s.color, 0f)
                is Shape.Circle -> {
                    if (s.filled) {
                        // a filled dot: a closed polyline as wide as the dot
                        val r = s.r / 2
                        polyline(listOf(s.cx - r to s.cy, s.cx + r to s.cy), true, s.color, s.r)
                    }
                    g(0, "CIRCLE"); g(8, layer(s.color)); g(10, x(s.cx)); g(20, y(s.cy)); g(30, 0.0); g(40, s.r * MM_PER_PT)
                }
                is Shape.Text -> {
                    if (s.text.isBlank()) continue
                    // cap height ≈ 0.7 of the font size
                    val height = s.size * 0.7 * MM_PER_PT
                    val align = when (s.anchor) { Shape.Anchor.START -> 0; Shape.Anchor.MIDDLE -> 1; Shape.Anchor.END -> 2 }
                    g(0, "TEXT"); g(8, layer(s.color))
                    g(10, x(s.x)); g(20, y(s.y)); g(30, 0.0)
                    g(40, height)
                    g(1, escape(s.text))
                    // the drawing rotates clockwise in screen coordinates; DXF angles are counter-clockwise
                    if (s.rotation != 0f) g(50, (-s.rotation).toDouble())
                    if (align != 0) {
                        g(72, align)
                        g(11, x(s.x)); g(21, y(s.y)); g(31, 0.0)
                    }
                }
            }
            ox += d.width * MM_PER_PT + GAP_MM
        }
        g(0, "ENDSEC")
        g(0, "EOF")
        return sb.toString()
    }
}
