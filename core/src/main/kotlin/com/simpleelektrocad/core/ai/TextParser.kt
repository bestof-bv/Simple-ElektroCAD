package com.simpleelektrocad.core.ai

import com.simpleelektrocad.core.model.BlockType

/**
 * Offline natural-language understanding for short installation descriptions in
 * Russian, Dutch, French or English, e.g.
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
    data class Part(val text: String, val room: String, val type: BlockType? = null, val count: Int = 0, val mode: Mode = Mode.SET,
        /** Sockets in each point: "2 двойные розетки" = 2 points of 2 outlets (AREI: a multiple socket is one point). */
        val outlets: Int = 1) {
        val recognized: Boolean get() = type != null
    }

    /** SET: "6 розеток" = there are 6; ADD: "+2 / ещё 2 розетки"; REMOVE: "-1 / убрать розетку". */
    enum class Mode { SET, ADD, REMOVE }

    private val addWords = listOf("добав", "ещё", "еще", "дополнит", "extra", "bijkomend", "add", "more", "another", "ajout", "en plus", "supplément")

    private fun modeOf(p: String): Mode {
        val t = p.lowercase().trim()
        if (isRemoval(t)) return Mode.REMOVE
        if (t.startsWith("+") || addWords.any { " $t".contains(" $it") } || Regex("(^|\\s)bij(\\s|$)").containsMatchIn(t)) return Mode.ADD
        return Mode.SET
    }

    private val removeWords = listOf("убра", "убер", "удал", "минус", "без ", "verwijder", "zonder", "remove", "delete", "without", "supprim", "retir", "enlev", "sans ")

    private fun isRemoval(p: String): Boolean {
        val t = " ${p.lowercase().trim()}"
        return t.trimStart().startsWith("-") || t.trimStart().startsWith("−") || removeWords.any { t.contains(" $it") }
    }

    private val itemKeywords: List<Pair<BlockType, List<String>>> = listOf(
        // order matters: more specific first
        BlockType.WARMTEPOMP to listOf("warmtepomp", "heat pump", "heatpump", "тепловой насос", "теплонасос", "тепловых насос", "pompe à chaleur", "pompes à chaleur", "pac "),
        BlockType.LAADPAAL to listOf("laadpaal", "laadstation", "wallbox", "charger", "ev ", "зарядк", "зарядн", "электромобил", "borne", "recharge", "laadpal"),
        BlockType.VAATWASSER to listOf("vaatwas", "dishwasher", "посудомо", "vaisselle"),
        BlockType.WASMACHINE to listOf("wasmachine", "washing", "washer", "стиральн", "стиралк", "lave-linge", "machine à laver", "machines à laver"),
        BlockType.DROOGKAST to listOf("droogkast", "droger", "dryer", "сушильн", "сушилк", "sèche-linge", "seche-linge", "séchoir", "sechoir"),
        BlockType.KOOKFORNUIS to listOf("kookplaat", "kookfornuis", "fornuis", "inductie", "kookvuur", "hob", "stove", "cooktop", "плит", "варочн", "индукц", "kookplat", "cuisson", "taque", "cuisinière", "cuisiniere"),
        BlockType.THUISBATTERIJ to listOf("batterij", "battery", "batteries", "батаре", "аккумулятор", "batterie"),
        BlockType.ZONNEPANELEN to listOf("zonnepane", "zonnepaneel", "solar", " pv ", "pv-", "солнечн", "solaire"),
        BlockType.OMVORMER to listOf("omvormer", "inverter", "инвертор", "onduleur"),
        BlockType.KOFFIEMACHINE to listOf("koffie", "coffee", "espresso", "кофе", "café", "cafetière"),
        BlockType.SAUNA to listOf("sauna", "саун"),
        BlockType.POMP to listOf("pomp", "pump", "насос"),
        BlockType.MICROGOLF to listOf("microgolf", "magnetron", "microwave", "микроволн", "свч", "micro-onde", "micro onde", "microgolv"),
        BlockType.OVEN to listOf("oven", "духов", "печь", "печк"),
        // a fridge with a freezer compartment is a fridge
        BlockType.KOELKAST to listOf("koelkast", "frigo", "fridge", "refrigerator", "холодильн", "réfrigérateur", "refrigerateur"),
        BlockType.DIEPVRIES to listOf("diepvries", "vriezer", "freezer", "морозил", "congélateur", "congelateur", "diepvri"),
        BlockType.BOILER to listOf("boiler", "бойлер", "водонагрев", "chauffe-eau", "chauffe eau"),
        BlockType.VENTILATIE to listOf("ventilat", "dampkap", "afzuig", "hood", "fan", "вентиля", "вытяжк", "hotte", "vmc"),
        BlockType.ACCUVERWARMING to listOf("accumulatie", "accukachel", "storage heater", "аккумуляц", "accumulation"),
        BlockType.VERWARMING to listOf("kachel", "verwarming", "convector", "radiator", "heater", "vloerverwarming", "обогрев", "отоплен", "радиатор", "конвектор", "тёплый пол", "теплый пол", "chauffage", "convecteur", "radiateur"),
        BlockType.THERMOSTAAT to listOf("thermostaat", "thermostat", "термостат"),
        BlockType.TIJDSCHAKELAAR to listOf("minuterie", "tijdschakelaar", "trappenhuisautomaat", "staircase timer", "минутер", "таймер освещ"),
        BlockType.SCHAKELKLOK to listOf("schakelklok", "time switch", "timer", "таймер", "programmateur", "horloge programm"),
        BlockType.DIMMER to listOf("dimmer", "диммер", "variateur"),
        BlockType.BEWEGINGSMELDER to listOf("bewegingsmelder", "bewegingssensor", "bewegingsdetector", "motion", " pir", "движени", "détecteur", "detecteur", "mouvement"),
        BlockType.BEL to listOf("deurbel", "doorbell", " bel ", " bell", "звонок", "звонк", "sonnette", "carillon"),
        BlockType.DRUKKNOP to listOf("drukknop", "push button", "pushbutton", "кноп", "bouton-poussoir", "bouton poussoir", "poussoir"),
        BlockType.NOODVERLICHTING to listOf("noodverlichting", "noodlicht", "emergency", "аварийн", "secours", "bloc autonome"),
        BlockType.WANDLICHTPUNT to listOf("wandlicht", "wandlamp", "wall light", "wall lamp", " бра", "настенн", "applique"),
        BlockType.TL_ARMATUUR to listOf("tl-", " tl ", "tl armatuur", "fluorescent", "ledstrip", "led strip", "ledbalk", "люминесц", "led-лент", "светодиодная лент", "réglette", "reglette", "néon", " neon"),
        BlockType.PROJECTOR to listOf("projector", "schijnwerper", "floodlight", "прожектор", "projecteur"),
        BlockType.WISSELSCHAKELAAR to listOf("wisselschakelaar", "wissel", "two-way", "two way", "2-way", "проходн", "va-et-vient", "va et vient"),
        BlockType.KRUISSCHAKELAAR to listOf("kruisschakelaar", "intermediate", "перекрёстн", "перекрестн", "permutateur"),
        BlockType.SCHAKELAAR to listOf("drukschakelaar", "schakelaar", "switch", "выключател", "interrupteur"),
        BlockType.STOPCONTACT to listOf("stopcontact", "contactdoos", "socket", "outlet", "розет", "prise"),
        BlockType.LICHTPUNT to listOf("lichtpunt", "verlichting", "licht", "lamp", "spot", "light", "свет", "ламп", "люстр", "освещ", "lumin", "éclairage", "eclairage", "lumière", "lumiere"),
    )

    private val roomKeywords: List<Pair<String, List<String>>> = listOf(
        "Badkamer" to listOf("badkamer", "bathroom", "ванн", "санузел", "douche", "душ", "salle de bain", "sdb"),
        "Keuken" to listOf("keuken", "kitchen", "кухн", "cuisine"),
        "Woonkamer" to listOf("woonkamer", "living", "salon", "гостин", "зал", "séjour", "sejour"),
        // before "Slaapkamer": "chambre d'enfant" also contains "chambre"
        "Kinderkamer" to listOf("kinderkamer", "детск", "kids", "children", "nursery", "enfant"),
        "Slaapkamer" to listOf("slaapkamer", "bedroom", "спальн", "chambre"),
        "Bureau" to listOf("bureau", "office", "кабинет"),
        "Hal" to listOf("hal", "gang", "inkom", "hallway", "corridor", "коридор", "прихож", "hall", "entrée", "couloir"),
        "Toilet" to listOf("toilet", "wc", "туалет"),
        "Wasplaats" to listOf("wasplaats", "washok", "laundry", "прачечн", "buanderie"),
        "Garage" to listOf("garage", "гараж"),
        "Berging" to listOf("berging", "storage", "кладов", "débarras", "debarras", "remise"),
        "Zolder" to listOf("zolder", "attic", "чердак", "мансард", "grenier", "combles"),
        "Kelder" to listOf("kelder", "basement", "подвал", "cave"),
        "Algemeen" to listOf("algemeen", "общее", "общие", "general", "général"),
        "Buiten" to listOf("buiten", "tuin", "terras", "outside", "garden", "улиц", "сад", "террас", "двор", "extérieur", "exterieur", "jardin"),
    )

    private val numberWords: Map<String, Int> = mapOf(
        "een" to 1, "één" to 1, "twee" to 2, "drie" to 3, "vier" to 4, "vijf" to 5, "zes" to 6, "zeven" to 7, "acht" to 8, "negen" to 9, "tien" to 10,
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "один" to 1, "одна" to 1, "одну" to 1, "два" to 2, "две" to 2, "три" to 3, "четыре" to 4, "пять" to 5, "шесть" to 6,
        "семь" to 7, "восемь" to 8, "девять" to 9, "десять" to 10,
        "un" to 1, "une" to 1, "deux" to 2, "trois" to 3, "quatre" to 4, "cinq" to 5, "sept" to 7, "huit" to 8, "neuf" to 9, "dix" to 10,
        "dubbel" to 2, "dubbele" to 2, "double" to 2, "двойн" to 2,
    )

    /**
     * Short words that are also a part of other words ("volledig", "kWp"): only whole, and only when nothing else in the
     * text says what it is ("zonnepanelen 440 Wp" are panels, "led-strip" is a linear light).
     */
    private val shortWords: List<Pair<BlockType, Regex>> = listOf(BlockType.WARMTEPOMP to "wp", BlockType.VERWARMING to "cv", BlockType.LICHTPUNT to "leds?")
        .map { (type, word) -> type to Regex("(^|[^\\p{L}])$word([^\\p{L}]|$)") }

    fun detectItem(text: String): BlockType? {
        val t = " ${text.lowercase()} "
        return itemKeywords.firstOrNull { (_, kws) -> kws.any { t.contains(it) } }?.first
            // French "four" (oven) is also the English number: only as a whole word and only when nothing else matched
            ?: if (Regex("(^|[^\\p{L}])fours?([^\\p{L}]|$)").containsMatchIn(t)) BlockType.OVEN
            else shortWords.firstOrNull { (_, word) -> word.containsMatchIn(t) }?.first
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

    private val stems = setOf("dubbel", "double", "двойн")

    /** Words for a multiple socket; the longer ones first ("driedubbel" holds "dubbel"). */
    private val outletWords = listOf(
        "driedubbel" to 3, "drievoudig" to 3, "triple" to 3, "тройн" to 3, "viervoudig" to 4, "quadruple" to 4, "четверн" to 4,
        "dubbel" to 2, "tweevoudig" to 2, "double" to 2, "двойн" to 2,
    )

    private fun detectOutlets(text: String): Int = text.lowercase().let { t -> outletWords.firstOrNull { t.contains(it.first) }?.second ?: 1 }

    private fun detectCount(text0: String, multiple: Boolean = false): Int {
        // for a socket "double" is its kind, not a number of points
        val t = text0.lowercase().let { if (multiple) outletWords.fold(it) { s, (w, _) -> s.replace(w, "") } else it }
        Regex("(\\d+)\\s*[x×]?").find(t)?.let { return it.groupValues[1].toInt().coerceIn(1, 100) }
        for ((w, n) in numberWords) {
            // whole words ("un" must not match "une"/"unit"); "dubbel"/"double"/"двойн" are stems ("dubbelstopcontact")
            val end = if (w in stems) "" else "([^\\p{L}]|$)"
            if (Regex("(^|[^\\p{L}])${Regex.escape(w)}$end").containsMatchIn(t)) return n
        }
        return 1
    }

    fun parse(text: String): Result {
        var mainAmpere = 40
        var mainAmpereGiven = false
        var threePhase = false
        Regex("(\\d{2,3})\\s*a\\b", RegexOption.IGNORE_CASE).findAll(text).forEach { m ->
            val ctx = text.substring(maxOf(0, m.range.first - 25), m.range.first).lowercase()
            if (listOf("aansluit", "ввод", "main", "hoofd", "connection", "teller", "счётчик", "счетчик", "raccord", "compteur", "branchement").any { ctx.contains(it) }) {
                mainAmpere = m.groupValues[1].toInt()
                mainAmpereGiven = true
            }
        }
        val lower = text.lowercase()
        if (listOf("3-fas", "3 fas", "driefas", "three-phase", "3-phase", "трёхфаз", "трехфаз", "3 фаз", "3x400", "3n400", "triphas").any { lower.contains(it) }) {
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
            val parts = body.split(',', '/').flatMap { it.trim().split(Regex("(?<=\\S)\\s+\\+\\s+|(?<=[^\\s+])\\+(?=\\S)")) }.flatMap { it.split(Regex("\\s+(en|и|and|met|with|с|et|avec)\\s+", RegexOption.IGNORE_CASE)) }
            for (p in parts.map { it.trim() }.filter { it.isNotEmpty() }) {
                val type = detectItem(p)
                if (type == null) {
                    if (detectRoom(p) == null && !Regex("\\d{2,3}\\s*a\\b", RegexOption.IGNORE_CASE).containsMatchIn(p) && !isPhaseOnly(p)) {
                        unrecognized += p
                        allParts += Part(p, currentRoom)
                    }
                    continue
                }
                val outlets = if (type == BlockType.STOPCONTACT) detectOutlets(p) else 1
                val n = detectCount(p, multiple = outlets > 1)
                val mode = modeOf(p)
                (if (mode == Mode.REMOVE) removedRooms else rooms).getOrPut(currentRoom) { LinkedHashMap() }.merge(type, n, Int::plus)
                allParts += Part(p, currentRoom, type, n, mode, outlets)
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
        return listOf("фаз", "fas", "phase", "3x400", "3n400", "230", "ввод", "aansluit", "phas", "raccord").any { t.contains(it) }
    }
}
