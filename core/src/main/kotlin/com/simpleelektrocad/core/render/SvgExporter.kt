package com.simpleelektrocad.core.render

object SvgExporter {
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun f(v: Float) = if (v % 1f == 0f) v.toInt().toString() else String.format(java.util.Locale.ROOT, "%.2f", v)

    private fun color(c: Shape.Color) = String.format(java.util.Locale.ROOT, "#%06x", c.rgb)

    private fun stroke(c: Shape.Color) = if (c == Shape.Color.INK) "" else " stroke=\"${color(c)}\""

    private fun underlay(s: Shape.Underlay): String = buildString {
        val (l, t, r, b) = s.clip
        append("""<clipPath id="grondplan"><rect x="${f(l)}" y="${f(t)}" width="${f(r - l)}" height="${f(b - t)}"/></clipPath>""")
        append("""<g clip-path="url(#grondplan)" opacity="${f(s.alpha)}"><g transform="translate(${f(s.cx)} ${f(s.cy)}) rotate(${f(s.plan.rotation.toFloat())})">""")
        s.plan.image?.let {
            val type = if (it.startsWith("iVBOR")) "png" else "jpeg"
            append("""<image x="${f(-s.width / 2)}" y="${f(-s.height / 2)}" width="${f(s.width)}" height="${f(s.height)}" preserveAspectRatio="none" href="data:image/$type;base64,$it"/>""")
        }
        for (layer in s.layers) {
            // "x y dx dy …" is a relative path as it stands
            append("""<path transform="scale(${String.format(java.util.Locale.ROOT, "%.6f", s.perMm)})" stroke-width="${f(Shape.Underlay.LINE / s.perMm)}" d="""")
            layer.lines.splitToSequence(';').forEach { append('m').append(it) ; append("m").append(back(it)) }
            append(""""/>""")
        }
        append("</g></g>")
    }

    /** The step from the end of a relative line back to the middle of the plan, where the next one counts from. */
    private fun back(line: String): String {
        val v = line.split(' ').map { it.toLong() }
        return "${-v.filterIndexed { i, _ -> i % 2 == 0 }.sum()} ${-v.filterIndexed { i, _ -> i % 2 == 1 }.sum()}"
    }

    fun toSvg(d: Drawing): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        append("""<svg xmlns="http://www.w3.org/2000/svg" width="${f(d.width)}" height="${f(d.height)}" viewBox="0 0 ${f(d.width)} ${f(d.height)}" font-family="sans-serif">""").append('\n')
        append("""<rect width="100%" height="100%" fill="white"/>""").append('\n')
        append("""<g stroke="#111111" fill="none" stroke-linecap="round">""").append('\n')
        for (s in d.shapes) {
            when (s) {
                is Shape.Underlay -> append(underlay(s))
                is Shape.Line -> append("""<line x1="${f(s.x1)}" y1="${f(s.y1)}" x2="${f(s.x2)}" y2="${f(s.y2)}" stroke-width="${f(s.width)}"${stroke(s.color)}/>""")
                is Shape.Polyline -> append("""<polyline points="${s.points.joinToString(" ") { "${f(it.first)},${f(it.second)}" }}" stroke-width="${f(s.width)}"${stroke(s.color)}/>""")
                is Shape.Circle -> append("""<circle cx="${f(s.cx)}" cy="${f(s.cy)}" r="${f(s.r)}" stroke-width="${f(s.width)}"${stroke(s.color)}${if (s.filled) " fill=\"${color(s.color)}\"" else ""}/>""")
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
