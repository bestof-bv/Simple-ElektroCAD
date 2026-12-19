package com.simpleelektrocad.core.ai

import com.simpleelektrocad.core.model.BlockType

/**
 * Offline natural-language understanding for short installation descriptions in
 * Russian, Dutch or English, e.g.
 *
 *   "Кухня: 6 розеток, варочная панель, духовка, посудомойка; ванная: 2 розетки, 2 светильника"
 *   "keuken 6 stopcontacten en kookplaat. badkamer: 3 lichtpunten. aansluiting 40A"
 *
 * It is keyword/stem based, so it works without network and is fully predictable.
 */
object TextParser {

    /**
     * @param removed items to take away ("убрать 2 розетки", "-1 светильник", "verwijder oven")
     * @param parts every fragment of the text in order, with what it was understood as
     * @param mainAmpereGiven the text names the connection current explicitly
     */
    data class Result(
        val spec: HouseSpec,
        val unrecognized: List<String>,
        val removed: List<RoomSpec> = emptyList(),
        val parts: List<Part> = emptyList(),
        val mainAmpereGiven: Boolean = false,
    )

    /** One fragment of the description: [type] is null when it was not recognised. */
    data class Part(val text: String, val room: String, val type: BlockType? = null, val count: Int = 0, val mode: Mode = Mode.SET) {
        val recognized: Boolean get() = type != null
    }

    /** SET: "6 розеток" = there are 6; ADD: "+2 / ещё 2 розетки"; REMOVE: "-1 / убрать розетку". */
    enum class Mode { SET, ADD, REMOVE }

    private val addWords = listOf("добав", "ещё", "еще", "дополнит", "extra", "bijkomend", "add", "more", "another")

    private fun modeOf(p: String): Mode {
        val t = p.lowercase().trim()
        if (isRemoval(t)) return Mode.REMOVE
        if (t.startsWith("+") || addWords.any { " $t".contains(" $it") } || Regex("(^|\\s)bij(\\s|$)").containsMatchIn(t)) return Mode.ADD
        return Mode.SET
    }

    private val removeWords = listOf("убра", "убер", "удал", "минус", "без ", "verwijder", "zonder", "remove", "delete", "without")

    private fun isRemoval(p: String): Boolean {
        val t = " ${p.lowercase().trim()}"
        return t.trimStart().startsWith("-") || t.trimStart().startsWith("−") || removeWords.any { t.contains(" $it") }
    }

    private val itemKeywords: List<Pair<BlockType, List<String>>> = listOf(
        // order matters: more specific first
        BlockType.WARMTEPOMP to listOf("warmtepomp", "heat pump", "heatpump", "тепловой насос", "теплонасос", "тепловых насос"),
        BlockType.LAADPAAL to listOf("laadpaal", "laadstation", "wallbox", "charger", "ev ", "зарядк", "зарядн", "электромобил"),
        BlockType.VAATWASSER to listOf("vaatwas", "dishwasher", "посудомо"),
        BlockType.WASMACHINE to listOf("wasmachine", "washing", "washer", "стиральн", "стиралк"),
        BlockType.DROOGKAST to listOf("droogkast", "droger", "dryer", "сушильн", "сушилк"),
        BlockType.KOOKFORNUIS to listOf("kookplaat", "kookfornuis", "fornuis", "inductie", "kookvuur", "hob", "stove", "cooktop", "плит", "варочн", "индукц"),
        BlockType.ZONNEPANELEN to listOf("zonnepane", "zonnepaneel", "omvormer", "solar", "inverter", " pv ", "pv-", "солнечн", "инвертор"),
        BlockType.KOFFIEMACHINE to listOf("koffie", "coffee", "espresso", "кофе"),
        BlockType.SAUNA to listOf("sauna", "саун"),
        BlockType.POMP to listOf("pomp", "pump", "насос"),
        BlockType.MICROGOLF to listOf("microgolf", "magnetron", "microwave", "микроволн", "свч"),
        BlockType.OVEN to listOf("oven", "духов", "печь", "печк"),
        // a fridge with a freezer compartment is a fridge
        BlockType.KOELKAST to listOf("koelkast", "frigo", "fridge", "refrigerator", "холодильн"),
        BlockType.DIEPVRIES to listOf("diepvries", "vriezer", "freezer", "морозил"),
        BlockType.BOILER to listOf("boiler", "бойлер", "водонагрев"),
        BlockType.VENTILATIE to listOf("ventilat", "dampkap", "afzuig", "hood", "fan", "вентиля", "вытяжк"),
        BlockType.VERWARMING to listOf("verwarming", "convector", "radiator", "heater", "vloerverwarming", "обогрев", "отоплен", "радиатор", "конвектор", "тёплый пол", "теплый пол"),
        BlockType.WISSELSCHAKELAAR to listOf("wisselschakelaar", "wissel", "two-way", "two way", "2-way", "проходн"),
        BlockType.KRUISSCHAKELAAR to listOf("kruisschakelaar", "intermediate", "перекрёстн", "перекрестн"),
        BlockType.SCHAKELAAR to listOf("schakelaar", "switch", "выключател"),
        BlockType.STOPCONTACT to listOf("stopcontact", "contactdoos", "socket", "outlet", "розет"),
        BlockType.LICHTPUNT to listOf("lichtpunt", "verlichting", "licht", "lamp", "spot", "light", "свет", "ламп", "люстр", "освещ"),
    )

    private val roomKeywords: List<Pair<String, List<String>>> = listOf(
        "Badkamer" to listOf("badkamer", "bathroom", "ванн", "санузел", "douche", "душ"),
        "Keuken" to listOf("keuken", "kitchen", "кухн"),
        "Woonkamer" to listOf("woonkamer", "living", "salon", "гостин", "зал"),
        "Slaapkamer" to listOf("slaapkamer", "bedroom", "спальн"),
        "Kinderkamer" to listOf("kinderkamer", "детск"),
        "Bureau" to listOf("bureau", "office", "кабинет"),
        "Hal" to listOf("hal", "gang", "inkom", "hallway", "corridor", "коридор", "прихож"),
        "Toilet" to listOf("toilet", "wc", "туалет"),
        "Wasplaats" to listOf("wasplaats", "washok", "laundry", "прачечн"),
        "Garage" to listOf("garage", "гараж"),
        "Berging" to listOf("berging", "storage", "кладов"),
        "Zolder" to listOf("zolder", "attic", "чердак", "мансард"),
        "Kelder" to listOf("kelder", "basement", "подвал"),
        "Algemeen" to listOf("algemeen", "общее", "общие", "general"),
        "Buiten" to listOf("buiten", "tuin", "terras", "outside", "garden", "улиц", "сад", "террас", "двор"),
    )

    private val numberWords: Map<String, Int> = mapOf(
        "een" to 1, "één" to 1, "twee" to 2, "drie" to 3, "vier" to 4, "vijf" to 5, "zes" to 6, "zeven" to 7, "acht" to 8, "negen" to 9, "tien" to 10,
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "один" to 1, "одна" to 1, "одну" to 1, "два" to 2, "две" to 2, "три" to 3, "четыре" to 4, "пять" to 5, "шесть" to 6,
        "семь" to 7, "восемь" to 8, "девять" to 9, "десять" to 10,
        "dubbel" to 2, "dubbele" to 2, "double" to 2, "двойн" to 2,
    )

    fun detectItem(text: String): BlockType? {
        val t = " ${text.lowercase()} "
        return itemKeywords.firstOrNull { (_, kws) -> kws.any { t.contains(it) } }?.first
    }

    fun detectRoom(text: String): String? {
        val t = text.lowercase()
        // whole-word match for very short keywords to avoid false hits ("hal" in "halogeen")
        return roomKeywords.firstOrNull { (_, kws) ->
            kws.any { kw -> if (kw.length <= 3) Regex("(^|[^\\p{L}])${Regex.escape(kw)}([^\\p{L}]|$)").containsMatchIn(t) else t.contains(kw) }
        }?.let { (name, _) ->
            // keep a trailing number: "slaapkamer 2"
            val num = Regex("(\\d+)").find(t)?.value
            if (num != null && detectItem(t) == null) "$name $num" else name
        }
    }

    private fun detectCount(text: String): Int {
        val t = text.lowercase()
        Regex("(\\d+)\\s*[x×]?").find(t)?.let { return it.groupValues[1].toInt().coerceIn(1, 100) }
        for ((w, n) in numberWords) {
            if (Regex("(^|[^\\p{L}])${Regex.escape(w)}").containsMatchIn(t)) return n
        }
        return 1
    }

    fun parse(text: String): Result {
        var mainAmpere = 40
        var mainAmpereGiven = false
        var threePhase = false
        Regex("(\\d{2,3})\\s*a\\b", RegexOption.IGNORE_CASE).findAll(text).forEach { m ->
            val ctx = text.substring(maxOf(0, m.range.first - 25), m.range.first).lowercase()
            if (listOf("aansluit", "ввод", "main", "hoofd", "connection", "teller", "счётчик", "счетчик").any { ctx.contains(it) }) {
                mainAmpere = m.groupValues[1].toInt()
                mainAmpereGiven = true
            }
        }
        val lower = text.lowercase()
        if (listOf("3-fas", "3 fas", "driefas", "three-phase", "3-phase", "трёхфаз", "трехфаз", "3 фаз", "3x400", "3n400").any { lower.contains(it) }) {
            threePhase = true
        }

        val rooms = LinkedHashMap<String, MutableMap<BlockType, Int>>()
        val removedRooms = LinkedHashMap<String, MutableMap<BlockType, Int>>()
        val unrecognized = mutableListOf<String>()
        val allParts = mutableListOf<Part>()
        var currentRoom = "Algemeen"

        val segments = text.split('\n', ';', '.').map { it.trim() }.filter { it.isNotEmpty() }
        for (seg in segments) {
            var body = seg
            if (seg.contains(':')) {
                val head = seg.substringBefore(':').trim()
                currentRoom = detectRoom(head) ?: head.replaceFirstChar { it.uppercase() }
                body = seg.substringAfter(':')
            } else {
                // room mentioned at the start of the segment without colon
                val firstWords = seg.split(Regex("\\s+")).take(3).joinToString(" ")
                val r = detectRoom(firstWords)
                if (r != null && detectItem(firstWords.split(Regex("\\s+")).first()) == null) currentRoom = r
            }
            // "+" joins items ("розетки + плита") but a leading "+" means "add" ("+2 розетки")
            val parts = body.split(',', '/').flatMap { it.trim().split(Regex("(?<=\\S)\\s+\\+\\s+|(?<=[^\\s+])\\+(?=\\S)")) }.flatMap { it.split(Regex("\\s+(en|и|and|met|with|с)\\s+", RegexOption.IGNORE_CASE)) }
            for (p in parts.map { it.trim() }.filter { it.isNotEmpty() }) {
                val type = detectItem(p)
                if (type == null) {
                    if (detectRoom(p) == null && !Regex("\\d{2,3}\\s*a\\b", RegexOption.IGNORE_CASE).containsMatchIn(p) && !isPhaseOnly(p)) {
                        unrecognized += p
                        allParts += Part(p, currentRoom)
                    }
                    continue
                }
                val n = detectCount(p)
                val mode = modeOf(p)
                (if (mode == Mode.REMOVE) removedRooms else rooms).getOrPut(currentRoom) { LinkedHashMap() }.merge(type, n, Int::plus)
                allParts += Part(p, currentRoom, type, n, mode)
            }
        }
        val spec = HouseSpec(
            rooms = rooms.map { (name, items) -> RoomSpec(name, items.map { (t, c) -> ItemSpec(t, c) }) },
            mainAmpere = mainAmpere,
            threePhase = threePhase,
        )
        return Result(
            spec, unrecognized,
            removed = removedRooms.map { (name, items) -> RoomSpec(name, items.map { (t, c) -> ItemSpec(t, c) }) },
            parts = allParts,
            mainAmpereGiven = mainAmpereGiven,
        )
    }

    private fun isPhaseOnly(p: String): Boolean {
        val t = p.lowercase()
        return listOf("фаз", "fas", "phase", "3x400", "3n400", "230", "ввод", "aansluit").any { t.contains(it) }
    }
}
