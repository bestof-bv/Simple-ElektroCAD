package com.simpleelektrocad.core.model

import com.simpleelektrocad.core.i18n.tr
import kotlinx.serialization.Serializable
import java.util.Base64
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * The architect's plan under a level (grondplan), to draw the rooms over: a picture ([image]) or the lines of a DXF
 * file ([layers]). It is no part of the installation and is printed only when [print] is on.
 *
 * @param x middle of the plan on the level, in metres, like [y]
 * @param w width in metres before [scale] and [rotation], like [h]
 * @param scale set by the user from a known distance; 1 = as loaded
 * @param rotation in degrees, clockwise, around the middle
 * @param opacity in percent
 * @param image JPEG or PNG, base64
 */
@Serializable
data class PlanUnderlay(
    val name: String,
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double,
    val scale: Double = 1.0,
    val rotation: Double = 0.0,
    val opacity: Int = 35,
    val visible: Boolean = true,
    val print: Boolean = false,
    val image: String? = null,
    val layers: List<UnderlayLayer> = emptyList(),
) {
    /** Left, top, right, bottom of the turned plan on the level. */
    fun bounds(): List<Double> {
        val a = Math.toRadians(rotation); val c = abs(cos(a)); val s = abs(sin(a))
        val hw = (w * c + h * s) * scale / 2; val hh = (w * s + h * c) * scale / 2
        return listOf(x - hw, y - hh, x + hw, y + hh)
    }

    fun turned(degrees: Double): PlanUnderlay = copy(rotation = ((rotation + degrees + 180) % 360 + 360) % 360 - 180)

    /**
     * The scale at which the points ([ax], [ay]) and ([bx], [by]) of the level lie [metres] apart; the first one stays
     * where it is. Unchanged when the points are too close together to measure.
     */
    fun calibrated(ax: Double, ay: Double, bx: Double, by: Double, metres: Double): PlanUnderlay {
        val now = hypot(bx - ax, by - ay)
        if (now < 1e-3 || metres <= 0) return this
        val k = metres / now
        if (scale * k !in 1e-4..1e4) return this
        return copy(scale = scale * k, x = ax + (x - ax) * k, y = ay + (y - ay) * k)
    }
}

/**
 * The lines of one layer of a DXF plan, in whole millimetres from the middle of the plan: "x y dx dy dx dy;x y …",
 * a start and the steps from there for each line.
 */
@Serializable
data class UnderlayLayer(val name: String, val lines: String, val hidden: Boolean = false) {
    /** x1, y1, x2, y2 of every piece of line, in millimetres. */
    fun segments(): FloatArray {
        var out = FloatArray(1024); var n = 0
        for (path in lines.splitToSequence(';')) {
            var x = 0; var y = 0; var first = true
            val v = path.split(' ')
            for (i in 0 until v.size - 1 step 2) {
                val nx = x + (v[i].toIntOrNull() ?: break); val ny = y + (v[i + 1].toIntOrNull() ?: break)
                if (!first) {
                    if (n + 4 > out.size) out = out.copyOf(out.size * 2)
                    out[n++] = x.toFloat(); out[n++] = y.toFloat(); out[n++] = nx.toFloat(); out[n++] = ny.toFloat()
                }
                x = nx; y = ny; first = false
            }
        }
        return out.copyOf(n)
    }
}

/** Making the underlay of a level from a file. */
object Underlays {
    enum class Kind { IMAGE, DXF, DWG, PDF, BINARY_DXF }

    /** What a file is, from its first bytes; names and types of picked files are not reliable. */
    fun kindOf(bytes: ByteArray): Kind {
        val head = String(bytes, 0, minOf(bytes.size, 4096), Charsets.ISO_8859_1)
        return when {
            Regex("^AC1\\d\\d\\d").containsMatchIn(head) -> Kind.DWG
            head.startsWith("%PDF") -> Kind.PDF
            head.startsWith("AutoCAD Binary DXF") -> Kind.BINARY_DXF
            Regex("(^|\\n)\\s*0\\s*\\r?\\n\\s*SECTION").containsMatchIn(head) -> Kind.DXF
            else -> Kind.IMAGE
        }
    }

    /** Why a file of this kind can't be used; null when it can. */
    fun refusal(kind: Kind): String? = when (kind) {
        Kind.DWG -> tr("DWG программа не читает. Сохраните чертёж в CAD как DXF и загрузите его.")
        Kind.PDF -> tr("PDF программа пока не читает. Сохраните страницу как картинку (JPG или PNG).")
        Kind.BINARY_DXF -> tr("Это двоичный DXF. Сохраните чертёж как текстовый DXF (ASCII).")
        else -> null
    }

    /** Longest side of a picture before its scale is set, in metres: a usual house. */
    private const val PICTURE_M = 15.0

    /** Underlay from a JPEG; its scale is a guess until the user gives a known distance. */
    fun fromJpeg(name: String, base64: String, level: PlanLevel): PlanUnderlay {
        val (pw, ph) = jpegSize(Base64.getDecoder().decode(base64)) ?: error(tr("Не удалось открыть изображение"))
        val k = PICTURE_M / maxOf(pw, ph)
        return placed(PlanUnderlay(name, 0.0, 0.0, pw * k, ph * k, image = base64), level)
    }

    /** In the middle of the rooms, or with its corner at the corner of an empty level. */
    fun placed(u: PlanUnderlay, level: PlanLevel): PlanUnderlay =
        if (level.rooms.isEmpty()) u.copy(x = u.w / 2, y = u.h / 2)
        else u.copy(
            x = (level.rooms.minOf { it.x } + level.rooms.maxOf { it.x + it.w }) / 2,
            y = (level.rooms.minOf { it.y } + level.rooms.maxOf { it.y + it.h }) / 2,
        )

    /** Width and height from the frame header of a JPEG. */
    fun jpegSize(b: ByteArray): Pair<Int, Int>? {
        fun u(i: Int) = b[i].toInt() and 0xFF
        if (b.size < 4 || u(0) != 0xFF || u(1) != 0xD8) return null
        var i = 2
        while (i + 9 < b.size) {
            if (u(i) != 0xFF) return null
            val m = u(i + 1)
            if (m == 0xFF) { i++; continue }
            if (m in 0xC0..0xCF && m != 0xC4 && m != 0xC8 && m != 0xCC)
                return ((u(i + 7) shl 8) or u(i + 8)) to ((u(i + 5) shl 8) or u(i + 6))
            i += 2 + ((u(i + 2) shl 8) or u(i + 3))
        }
        return null
    }

    fun set(p: Project, levelId: String, u: PlanUnderlay?): Project =
        p.copy(plan = p.plan.copy(levels = p.plan.levels.map { if (it.id == levelId) it.copy(underlay = u) else it }))

    /** The project without its underlays: for the AI, which has no use for a megabyte of picture. */
    fun strip(p: Project): Project = p.copy(plan = p.plan.copy(levels = p.plan.levels.map { it.copy(underlay = null) }))
}
