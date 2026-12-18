package com.simpleelektrocad.core.ai

import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.Standards
import com.simpleelektrocad.core.model.insert
import com.simpleelektrocad.core.model.parentOf
import com.simpleelektrocad.core.model.remove
import com.simpleelektrocad.core.model.update
import com.simpleelektrocad.core.model.walk
import kotlinx.serialization.Serializable

/** Who wrote a [DescriptionEntry]: the user (offline parser), the AI engine, or a change made on the schema itself. */
@Serializable
enum class DescSource { TEXT, AI, SCHEMA }

/** OK = recognised and applied, UNKNOWN = not recognised, NOT_FOUND = recognised but absent in the schema, CHANGE = schema edit, NOTE = remark of the AI. */
@Serializable
enum class LineStatus { OK, UNKNOWN, NOT_FOUND, CHANGE, NOTE }

@Serializable
data class DescLine(val text: String, val status: LineStatus, val note: String = "")

/** One record of the description history kept in the project. */
@Serializable
data class DescriptionEntry(
    val source: DescSource,
    val text: String = "",
    val lines: List<DescLine> = emptyList(),
    val time: Long = 0,
)

/**
 * Two-way link between the textual description of an installation and its schema:
 *  - [summary]: the schema as a short text in the syntax that [TextParser] reads back;
 *  - [apply]: a description applied to the existing schema (counts are set, "+"/"-" add or remove) — the rest stays;
 *  - [changes]: what a schema edit changed, as description lines.
 */
object Description {

    /** Item types that are counted in the description (exactly those the parser understands). */
    val countedTypes: List<BlockType> = listOf(
        BlockType.STOPCONTACT, BlockType.LICHTPUNT, BlockType.SCHAKELAAR, BlockType.WISSELSCHAKELAAR, BlockType.KRUISSCHAKELAAR,
        BlockType.KOOKFORNUIS, BlockType.OVEN, BlockType.VAATWASSER, BlockType.WASMACHINE, BlockType.DROOGKAST,
        BlockType.BOILER, BlockType.VERWARMING, BlockType.WARMTEPOMP, BlockType.LAADPAAL, BlockType.VENTILATIE,
        BlockType.KOELKAST, BlockType.DIEPVRIES, BlockType.MICROGOLF,
        BlockType.KOFFIEMACHINE, BlockType.SAUNA, BlockType.POMP, BlockType.ZONNEPANELEN,
    )

    private val ruRooms = mapOf(
        "Badkamer" to "Ванная", "Keuken" to "Кухня", "Woonkamer" to "Гостиная", "Slaapkamer" to "Спальня",
        "Kinderkamer" to "Детская", "Bureau" to "Кабинет", "Hal" to "Коридор", "Toilet" to "Туалет",
        "Wasplaats" to "Прачечная", "Garage" to "Гараж", "Berging" to "Кладовая", "Zolder" to "Чердак",
        "Kelder" to "Подвал", "Buiten" to "Улица", "Algemeen" to "Общее",
    )

    /** Russian word forms: 1, 2–4, 5+ (every form contains a stem [TextParser] knows). */
    private val ruWords: Map<BlockType, Triple<String, String, String>> = mapOf(
        BlockType.STOPCONTACT to Triple("розетка", "розетки", "розеток"),
        BlockType.LICHTPUNT to Triple("светильник", "светильника", "светильников"),
        BlockType.SCHAKELAAR to Triple("выключатель", "выключателя", "выключателей"),
        BlockType.WISSELSCHAKELAAR to Triple("проходной выключатель", "проходных выключателя", "проходных выключателей"),
        BlockType.KRUISSCHAKELAAR to Triple("перекрёстный выключатель", "перекрёстных выключателя", "перекрёстных выключателей"),
        BlockType.KOOKFORNUIS to Triple("варочная панель", "варочные панели", "варочных панелей"),
        BlockType.OVEN to Triple("духовка", "духовки", "духовок"),
        BlockType.VAATWASSER to Triple("посудомоечная машина", "посудомоечные машины", "посудомоечных машин"),
        BlockType.WASMACHINE to Triple("стиральная машина", "стиральные машины", "стиральных машин"),
        BlockType.DROOGKAST to Triple("сушильная машина", "сушильные машины", "сушильных машин"),
        BlockType.BOILER to Triple("бойлер", "бойлера", "бойлеров"),
        BlockType.VERWARMING to Triple("обогреватель", "обогревателя", "обогревателей"),
        BlockType.WARMTEPOMP to Triple("тепловой насос", "тепловых насоса", "тепловых насосов"),
        BlockType.LAADPAAL to Triple("зарядная станция", "зарядные станции", "зарядных станций"),
        BlockType.VENTILATIE to Triple("вентиляция", "вентиляции", "вентиляций"),
        BlockType.KOELKAST to Triple("холодильник", "холодильника", "холодильников"),
        BlockType.DIEPVRIES to Triple("морозильник", "морозильника", "морозильников"),
        BlockType.MICROGOLF to Triple("микроволновка", "микроволновки", "микроволновок"),
        BlockType.KOFFIEMACHINE to Triple("кофемашина", "кофемашины", "кофемашин"),
        BlockType.SAUNA to Triple("сауна", "сауны", "саун"),
        BlockType.POMP to Triple("насос", "насоса", "насосов"),
        BlockType.ZONNEPANELEN to Triple("солнечная установка", "солнечные установки", "солнечных установок"),
    )

    fun word(type: BlockType, n: Int): String {
        val (one, few, many) = ruWords[type] ?: return type.ru.lowercase()
        val m10 = n % 10
        val m100 = n % 100
        return when {
            m10 == 1 && m100 != 11 -> one
            m10 in 2..4 && m100 !in 12..14 -> few
            else -> many
        }
    }

    /** "6 розеток", "розетка" (a single item without number). */
    fun quantity(type: BlockType, n: Int): String = if (n == 1) word(type, 1) else "$n ${word(type, n)}"

    /** Canonical room key: the parser's room name ("Keuken", "Slaapkamer 2"), or the name itself. */
    fun canon(room: String): String {
        val r = room.trim()
        if (r.isEmpty()) return "Algemeen"
        return TextParser.detectRoom(r) ?: r.replaceFirstChar { it.uppercase() }
    }

    /** Russian display name of a canonical room ("Slaapkamer 2" -> "Спальня 2"). */
    fun roomName(canonical: String): String {
        val base = canonical.substringBefore(' ')
        val rest = canonical.substringAfter(' ', "")
        val ru = ruRooms[base] ?: return canonical
        return if (rest.isBlank()) ru else "$ru $rest"
    }

    /** room (canonical) -> type -> number of points, over every supply tree of the project. */
    fun inventory(roots: List<Block>): Map<String, Map<BlockType, Int>> {
        val m = LinkedHashMap<String, LinkedHashMap<BlockType, Int>>()
        for (r in roots) for (b in r.walk()) {
            if (b.type !in countedTypes) continue
            m.getOrPut(canon(b.room)) { LinkedHashMap() }.merge(b.type, b.count, Int::plus)
        }
        return m
    }

    fun inventory(p: Project) = inventory(p.roots)

    /** The schema as description text, e.g. "Ввод 40A\nКухня: 6 розеток, варочная панель, 2 светильника, выключатель". */
    fun summary(p: Project): String {
        val inv = inventory(p)
        if (inv.isEmpty()) return ""
        val sb = StringBuilder()
        val three = p.root.poles >= 3
        sb.append("Ввод ${p.root.ampere ?: 40}A").append(if (three) ", трёхфазный" else "").append('\n')
        for ((room, items) in inv) {
            val list = countedTypes.filter { (items[it] ?: 0) > 0 }.joinToString(", ") { quantity(it, items.getValue(it)) }
            sb.append(roomName(room)).append(": ").append(list).append('\n')
        }
        return sb.toString().trimEnd()
    }

    /** Per room the differences between two inventories as lines "Кухня: +2 розетки, −1 светильник". */
    fun changes(before: Project, after: Project): List<DescLine> {
        val a = inventory(before)
        val b = inventory(after)
        val lines = mutableListOf<DescLine>()
        for (room in (a.keys + b.keys).distinct()) {
            val parts = countedTypes.mapNotNull { t ->
                val d = (b[room]?.get(t) ?: 0) - (a[room]?.get(t) ?: 0)
                when {
                    d > 0 -> "+$d ${word(t, d)}"
                    d < 0 -> "−${-d} ${word(t, -d)}"
                    else -> null
                }
            }
            if (parts.isNotEmpty()) lines += DescLine("${roomName(room)}: ${parts.joinToString(", ")}", LineStatus.CHANGE)
        }
        if ((before.root.ampere ?: 40) != (after.root.ampere ?: 40)) lines += DescLine("Ввод ${after.root.ampere}A", LineStatus.CHANGE)
        return lines
    }

    /** What applying a description did: the new main tree and one line per fragment of the text. */
    data class Applied(val root: Block, val lines: List<DescLine>, val changed: Boolean)

    /**
     * Applies parsed description [parts] to the main tree. A count without sign sets the number of that item in that
     * room ("Кухня: 8 розеток"), "+"/"ещё" adds and "-"/"убрать" removes. Rooms and items not mentioned are left alone.
     * An empty schema is generated from scratch.
     */
    fun apply(project: Project, parts: List<TextParser.Part>, mainAmpere: Int? = null, threePhase: Boolean = false): Applied {
        val root0 = project.root
        val current = inventory(project.roots)
        val known = parts.filter { it.recognized }
        // room -> type -> wanted count
        val target = LinkedHashMap<String, LinkedHashMap<BlockType, Int>>()
        val setSums = LinkedHashMap<Pair<String, BlockType>, Int>()
        val deltas = LinkedHashMap<Pair<String, BlockType>, Int>()
        for (pt in known) {
            val key = canon(pt.room) to pt.type!!
            when (pt.mode) {
                TextParser.Mode.SET -> setSums.merge(key, pt.count, Int::plus)
                TextParser.Mode.ADD -> deltas.merge(key, pt.count, Int::plus)
                TextParser.Mode.REMOVE -> deltas.merge(key, -pt.count, Int::plus)
            }
        }
        for (key in (setSums.keys + deltas.keys).distinct()) {
            val (room, type) = key
            val cur = current[room]?.get(type) ?: 0
            val want = ((setSums[key] ?: cur) + (deltas[key] ?: 0)).coerceAtLeast(0)
            target.getOrPut(room) { LinkedHashMap() }[type] = want
        }

        val notFound = mutableSetOf<Pair<String, BlockType>>()
        var root = root0
        if (current.isEmpty()) {
            val spec = HouseSpec(
                rooms = target.map { (r, items) -> RoomSpec(r, items.filter { it.value > 0 }.map { (t, c) -> ItemSpec(t, c) }) }.filter { it.items.isNotEmpty() },
                mainAmpere = mainAmpere ?: root0.ampere ?: 40,
                threePhase = threePhase,
            )
            if (spec.rooms.isNotEmpty()) root = SchemaGenerator.generate(spec)
            deltas.filter { it.value < 0 }.keys.forEach { notFound += it }
        } else {
            val add = LinkedHashMap<String, LinkedHashMap<BlockType, Int>>()
            for ((room, items) in target) for ((type, want) in items) {
                val cur = current[room]?.get(type) ?: 0
                when {
                    want > cur -> add.getOrPut(room) { LinkedHashMap() }[type] = want - cur
                    want < cur -> root = removePoints(root, room, type, cur - want)
                    deltas[room to type]?.let { it < 0 } == true && cur == 0 -> notFound += room to type
                }
            }
            if (add.isNotEmpty()) root = graft(root, add)
            if (mainAmpere != null && root.type == BlockType.AANSLUITING) root = root.copy(ampere = mainAmpere)
        }

        val lines = parts.map { pt ->
            if (!pt.recognized) return@map DescLine(pt.text, LineStatus.UNKNOWN, "не распознано")
            val room = canon(pt.room)
            val sign = when (pt.mode) { TextParser.Mode.SET -> ""; TextParser.Mode.ADD -> "+"; TextParser.Mode.REMOVE -> "−" }
            val note = "${roomName(room)} · $sign${quantity(pt.type!!, pt.count)}"
            if ((room to pt.type) in notFound) DescLine(pt.text, LineStatus.NOT_FOUND, "$note — нет в схеме")
            else DescLine(pt.text, LineStatus.OK, note)
        }
        return Applied(root, lines, root != root0)
    }

    /** Removes [n] points of [type] in [room], newest first; a removed switch keeps its lights; empty circuits go. */
    private fun removePoints(root0: Block, room: String, type: BlockType, n0: Int): Block {
        var root = root0
        var n = n0
        val candidates = root.walk().filter { it.type == type && canon(it.room) == room }.toList().reversed()
        val touched = mutableSetOf<String>()
        for (c in candidates) {
            if (n <= 0) break
            if (c.count > n) {
                root = root.update(c.id) { it.copy(count = it.count - n) }
                n = 0
            } else {
                val parent = root.parentOf(c.id) ?: continue
                touched += parent.id
                root = root.update(parent.id) { p -> p.copy(children = p.children.flatMap { if (it.id == c.id) it.children else listOf(it) }) }
                n -= c.count
            }
        }
        // circuits left without anything behind them disappear
        for (id in touched) {
            val b = root.walk().firstOrNull { it.id == id } ?: continue
            if (b.type == BlockType.AUTOMAAT && b.children.isEmpty()) root = root.remove(id)
        }
        return root
    }

    /** Adds points to an existing tree: fills existing socket and light points, the rest becomes new circuits. */
    private fun graft(root0: Block, add: Map<String, Map<BlockType, Int>>): Block {
        var root = root0
        val rest = LinkedHashMap<String, LinkedHashMap<BlockType, Int>>()
        for ((room, items) in add) for ((type, n0) in items) {
            var n = n0
            when (type) {
                BlockType.STOPCONTACT -> {
                    // top up socket points of this room in circuits that still have room (≤ 8 per circuit)
                    for (k in root.walk().filter { it.type == BlockType.AUTOMAAT }.toList()) {
                        if (n == 0) break
                        val sockets = k.walk().filter { it.type == BlockType.STOPCONTACT }.toList()
                        val free = Standards.MAX_SOCKETS_PER_CIRCUIT - sockets.sumOf { it.count }
                        val mine = sockets.lastOrNull { canon(it.room) == room } ?: continue
                        if (free <= 0) continue
                        val take = minOf(free, n)
                        root = root.update(mine.id) { it.copy(count = it.count + take) }
                        n -= take
                    }
                }
                BlockType.LICHTPUNT -> root.walk().lastOrNull { it.type == BlockType.LICHTPUNT && canon(it.room) == room }?.let { l ->
                    root = root.update(l.id) { it.copy(count = it.count + n) }
                    n = 0
                }
                BlockType.SCHAKELAAR -> root.walk().firstOrNull { it.type == BlockType.LICHTPUNT && canon(it.room) == room }?.let { l ->
                    // a new switch in the circuit that already lights this room
                    val k = root.walk().filter { it.type == BlockType.AUTOMAAT }.firstOrNull { c -> c.walk().any { it.id == l.id } }
                    if (k != null) {
                        repeat(n) { root = root.insert(k.id, Block.create(BlockType.SCHAKELAAR).copy(room = room)) }
                        n = 0
                    }
                }
                else -> Unit
            }
            if (n > 0) rest.getOrPut(room) { LinkedHashMap() }[type] = n
        }
        if (rest.isEmpty()) return root

        val spec = HouseSpec(
            rooms = rest.map { (r, items) -> RoomSpec(r, items.map { (t, c) -> ItemSpec(t, c) }) },
            mainAmpere = root.ampere ?: 40,
            threePhase = root.poles >= 3,
        )
        val gen = SchemaGenerator.generate(spec)
        val genMain = gen.walk().firstOrNull { it.type == BlockType.DIFFERENTIEEL && (it.sensitivityMa ?: 0) >= 100 }
        val newParts = genMain?.children ?: gen.children
        val mainRcd = root.walk().firstOrNull { it.type == BlockType.DIFFERENTIEEL && (it.sensitivityMa ?: 0) >= 100 }
            ?: root.walk().firstOrNull { it.type == BlockType.DIFFERENTIEEL }
            ?: root
        val wetRcd = root.walk().firstOrNull { d ->
            d.type == BlockType.DIFFERENTIEEL && (d.sensitivityMa ?: 300) <= 30 && d.walk().none { it.type == BlockType.LAADPAAL }
        }
        for (part in newParts) {
            val isWet = part.type == BlockType.DIFFERENTIEEL && (part.sensitivityMa ?: 300) <= 30 && part.walk().none { it.type == BlockType.LAADPAAL }
            if (isWet && wetRcd != null) part.children.forEach { root = root.insert(wetRcd.id, it) }
            else root = root.insert(mainRcd.id, part)
        }
        return root
    }
}
