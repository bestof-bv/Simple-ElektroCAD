package com.simpleelektrocad.core.render

object SvgExporter {
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun f(v: Float) = if (v % 1f == 0f) v.toInt().toString() else String.format(java.util.Locale.ROOT, "%.2f", v)

    private fun color(c: Shape.Color) = when (c) {
        Shape.Color.INK -> "#111111"
        Shape.Color.MUTED -> "#555555"
        Shape.Color.ACCENT -> "#1565c0"
        Shape.Color.ERROR -> "#c62828"
    }

    fun toSvg(d: Drawing): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        append("""<svg xmlns="http://www.w3.org/2000/svg" width="${f(d.width)}" height="${f(d.height)}" viewBox="0 0 ${f(d.width)} ${f(d.height)}" font-family="sans-serif">""").append('\n')
        append("""<rect width="100%" height="100%" fill="white"/>""").append('\n')
        append("""<g stroke="#111111" fill="none" stroke-linecap="round">""").append('\n')
        for (s in d.shapes) {
            when (s) {
                is Shape.Line -> append("""<line x1="${f(s.x1)}" y1="${f(s.y1)}" x2="${f(s.x2)}" y2="${f(s.y2)}" stroke-width="${f(s.width)}"${if (s.color == Shape.Color.INK) "" else " stroke=\"${color(s.color)}\""}/>""")
                is Shape.Polyline -> append("""<polyline points="${s.points.joinToString(" ") { "${f(it.first)},${f(it.second)}" }}" stroke-width="${f(s.width)}"/>""")
                is Shape.Circle -> append("""<circle cx="${f(s.cx)}" cy="${f(s.cy)}" r="${f(s.r)}" stroke-width="${f(s.width)}"${if (s.filled) " fill=\"#111111\"" else ""}/>""")
                is Shape.Rect -> append("""<rect x="${f(s.x)}" y="${f(s.y)}" width="${f(s.w)}" height="${f(s.h)}" stroke-width="${f(s.width)}" stroke="${color(s.color)}"/>""")
                is Shape.Text -> {
                    val anchor = when (s.anchor) { Shape.Anchor.START -> "start"; Shape.Anchor.MIDDLE -> "middle"; Shape.Anchor.END -> "end" }
                    append("""<text x="${f(s.x)}" y="${f(s.y)}" font-size="${f(s.size)}" text-anchor="$anchor" stroke="none" fill="${color(s.color)}"${if (s.bold) " font-weight=\"bold\"" else ""}${if (s.underline) " text-decoration=\"underline\"" else ""}${if (s.rotation != 0f) " transform=\"rotate(${f(s.rotation)} ${f(s.x)} ${f(s.y)})\"" else ""}>${esc(s.text)}</text>""")
                }
            }
            append('\n')
        }
        append("</g>\n</svg>\n")
    }
}
