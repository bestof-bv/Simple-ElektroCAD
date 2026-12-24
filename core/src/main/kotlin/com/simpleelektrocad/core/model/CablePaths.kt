package com.simpleelektrocad.core.model

import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot

/**
 * Finds the way of a cable through the house: from room to room through the doorways, along the walls and by
 * preference through the corridor. A wall is only pierced where no doorway leads to the room.
 *
 * The rooms are covered with lines: just inside every wall, through every doorway and through every device in [points].
 * The cheapest way over these lines is found with Dijkstra; every metre costs its length times a factor for the place.
 */
internal class CablePaths(private val level: PlanLevel, points: List<Pair<Double, Double>>) {
    private class Door(val vertical: Boolean, val at: Double, val from: Double, val to: Double)

    private val rooms = level.rooms
    private val doors = rooms.flatMap { r ->
        r.openings.filter { it.kind == OpeningKind.DOOR }.map { it.fitted(r) }.map { o ->
            when (o.side) {
                WallSide.N -> Door(false, r.y, r.x + o.offset, r.x + o.offset + o.width)
                WallSide.S -> Door(false, r.y + r.h, r.x + o.offset, r.x + o.offset + o.width)
                WallSide.W -> Door(true, r.x, r.y + o.offset, r.y + o.offset + o.width)
                WallSide.E -> Door(true, r.x + r.w, r.y + o.offset, r.y + o.offset + o.width)
            }
        }
    }
    private val used = points.map { (x, y) -> roomIndex(x, y) }.toSet()
    private val outdoors = OUTSIDE in used
    private val xs: List<Double>
    private val ys: List<Double>
    private val room: Array<IntArray>
    /** Price of a metre in each room: least in a corridor, more in a room the circuit has nothing to do in. */
    private val price: List<Double>
    private val wetRooms: Set<Int>

    init {
        val x = sortedSetOf<Double>(); val y = sortedSetOf<Double>()
        for ((px, py) in points) { x += px; y += py }
        for (r in rooms) {
            x += r.x + INSET; x += r.x + r.w - INSET
            y += r.y + INSET; y += r.y + r.h - INSET
        }
        for (d in doors) if (d.vertical) y += (d.from + d.to) / 2 else x += (d.from + d.to) / 2
        if (outdoors) {
            x += x.first() - 0.6; x += x.last() + 0.6
            y += y.first() - 0.6; y += y.last() + 0.6
        }
        xs = x.toList(); ys = y.toList()
        room = Array(xs.size) { i -> IntArray(ys.size) { j -> roomIndex(xs[i], ys[j]) } }
        wetRooms = rooms.indices.filter { Standards.isWetRoom(rooms[it].name) || rooms[it] in WetZones.wetRooms(level) }.toSet()
        price = rooms.mapIndexed { i, r ->
            when {
                isCorridor(r) -> 0.7
                i in used -> 1.0
                i in wetRooms -> 3.0
                else -> 1.6
            }
        }
    }

    private fun roomIndex(x: Double, y: Double) = rooms.indexOfLast { it.contains(x, y) }

    /** A hall or landing by its name, or a narrow room with three doorways or more. */
    private fun isCorridor(r: PlanRoom): Boolean {
        val words = r.name.lowercase().split(Regex("[^\\p{L}]+"))
        if (words.any { w -> corridorWords.any { w.startsWith(it) } || w.endsWith("hal") || w.endsWith("gang") }) return true
        return minOf(r.w, r.h) <= 1.6 && doors.count { d ->
            if (d.vertical) (abs(d.at - r.x) < 0.05 || abs(d.at - r.x - r.w) < 0.05) && d.from < r.y + r.h && d.to > r.y
            else (abs(d.at - r.y) < 0.05 || abs(d.at - r.y - r.h) < 0.05) && d.from < r.x + r.w && d.to > r.x
        } >= 3
    }

    fun node(x: Double, y: Double): Int = nearest(xs, x) * ys.size + nearest(ys, y)
    private fun nearest(l: List<Double>, v: Double) = l.indices.minBy { abs(l[it] - v) }
    fun x(node: Int) = xs[node / ys.size]
    fun y(node: Int) = ys[node % ys.size]

    /** The cheapest way from one of [from] (node to its starting cost) to the first of [to], as all nodes passed; null without one. */
    fun way(from: Map<Int, Double>, to: Set<Int>): List<Int>? {
        // a state is a node with the direction of arrival: 0 = start, 1 = along x, 2 = along y
        val n = xs.size * ys.size * 3
        val cost = DoubleArray(n) { Double.MAX_VALUE }
        val prev = IntArray(n) { -1 }
        val queue = PriorityQueue<Pair<Double, Int>>(compareBy({ it.first }, { it.second }))
        for ((k, c) in from) { cost[k * 3] = c; queue += c to k * 3 }
        while (queue.isNotEmpty()) {
            val (c, s) = queue.poll()
            if (c > cost[s]) continue
            val k = s / 3
            if (k in to) return generateSequence(s) { prev[it].takeIf { p -> p >= 0 } }.map { it / 3 }.toList().reversed()
            val i = k / ys.size; val j = k % ys.size
            for ((di, dj) in steps) {
                var a = i + di; var b = j + dj
                // without devices outdoors the cable stays inside: over a gap between two rooms to the next one
                while (a in xs.indices && b in ys.indices && room[a][b] == OUTSIDE && !outdoors) { a += di; b += dj }
                if (a !in xs.indices || b !in ys.indices) continue
                val dir = if (di != 0) 1 else 2
                val next = (a * ys.size + b) * 3 + dir
                val d = c + piece(i, j, a, b) + if (s % 3 != 0 && s % 3 != dir) TURN else 0.0
                if (d < cost[next] - 1e-9) { cost[next] = d; prev[next] = s; queue += d to next }
            }
        }
        return null
    }

    private fun piece(i: Int, j: Int, a: Int, b: Int): Double {
        val x1 = minOf(xs[i], xs[a]); val x2 = maxOf(xs[i], xs[a]); val y1 = minOf(ys[j], ys[b]); val y2 = maxOf(ys[j], ys[b])
        val len = (x2 - x1) + (y2 - y1)
        val r1 = room[i][j]; val r2 = room[a][b]
        if (r1 == r2) {
            if (r1 == OUTSIDE) return len * 3
            val r = rooms[r1]
            val wall = if (b == j) minOf(y1 - r.y, r.y + r.h - y1) else minOf(x1 - r.x, r.x + r.w - x1)
            val wet = r1 in wetRooms && WetZones.volumeAt(level, (x1 + x2) / 2, (y1 + y2) / 2)?.let { it.first <= 2 } == true
            return len * price[r1] * (if (wall > 0.35) 1.2 else 1.0) * (if (wet) 2.0 else 1.0)
        }
        val door = len < 1.0 + 2 * INSET && doors.any { d ->
            if (b == j) d.vertical && d.at in x1 - 0.01..x2 + 0.01 && y1 > d.from + 0.05 && y1 < d.to - 0.05
            else !d.vertical && d.at in y1 - 0.01..y2 + 0.01 && x1 > d.from + 0.05 && x1 < d.to - 0.05
        }
        return len + when { door -> 0.0; r1 == OUTSIDE || r2 == OUTSIDE -> 6.0; else -> 1000.0 }
    }

    /** Places where the straight pieces of cable go from room to room, or outdoors, beside a doorway: holes to drill. */
    fun holes(pieces: List<Pair<Pair<Double, Double>, Pair<Double, Double>>>): Int {
        val found = mutableListOf<Pair<Double, Double>>()
        for ((p, q) in pieces) {
            val steps = maxOf(1, ceil(hypot(q.first - p.first, q.second - p.second) / 0.05).toInt())
            var last = roomIndex(p.first, p.second)
            for (s in 1..steps) {
                val x = p.first + (q.first - p.first) * s / steps; val y = p.second + (q.second - p.second) * s / steps
                val r = roomIndex(x, y)
                if (r == last) continue
                last = r
                val door = doors.any { d ->
                    if (d.vertical) abs(x - d.at) < 0.3 && y in d.from - 0.1..d.to + 0.1 else abs(y - d.at) < 0.3 && x in d.from - 0.1..d.to + 0.1
                }
                if (!door && found.none { (fx, fy) -> hypot(fx - x, fy - y) < 0.3 }) found += x to y
            }
        }
        return found.size
    }

    private companion object {
        const val OUTSIDE = -1
        /** Distance of the cable from the wall it follows (m). */
        const val INSET = 0.1
        const val TURN = 0.25
        val steps = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        val corridorWords = listOf("inkom", "overloop", "couloir", "hall", "entrée", "entree", "dégagement", "palier", "corridor", "landing",
            "коридор", "холл", "прихож", "тамбур")
    }
}
