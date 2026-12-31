package com.simpleelektrocad.core.ai

import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.model.Standards
import com.simpleelektrocad.core.model.find
import com.simpleelektrocad.core.model.insert
import com.simpleelektrocad.core.model.isKitRcd
import com.simpleelektrocad.core.model.newId
import com.simpleelektrocad.core.model.parentOf
import com.simpleelektrocad.core.model.remove
import com.simpleelektrocad.core.model.update
import com.simpleelektrocad.core.model.walk
import com.simpleelektrocad.core.i18n.I18n
import com.simpleelektrocad.core.i18n.Lang
import com.simpleelektrocad.core.i18n.label
import com.simpleelektrocad.core.i18n.tr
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
        BlockType.STOPCONTACT, BlockType.LICHTPUNT, BlockType.WANDLICHTPUNT, BlockType.TL_ARMATUUR, BlockType.PROJECTOR,
        BlockType.NOODVERLICHTING, BlockType.SCHAKELAAR, BlockType.DIMMER, BlockType.DRUKKNOP, BlockType.BEWEGINGSMELDER,
        BlockType.WISSELSCHAKELAAR, BlockType.KRUISSCHAKELAAR, BlockType.KOOKFORNUIS, BlockType.OVEN, BlockType.VAATWASSER, BlockType.WASMACHINE, BlockType.DROOGKAST,
        BlockType.BOILER, BlockType.VERWARMING, BlockType.ACCUVERWARMING, BlockType.WARMTEPOMP, BlockType.LAADPAAL, BlockType.VENTILATIE,
        BlockType.KOELKAST, BlockType.DIEPVRIES, BlockType.MICROGOLF,
        BlockType.KOFFIEMACHINE, BlockType.SAUNA, BlockType.POMP, BlockType.ZONNEPANELEN, BlockType.THUISBATTERIJ, BlockType.BEL, BlockType.THERMOSTAAT,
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
        BlockType.THUISBATTERIJ to Triple("домашняя батарея", "домашние батареи", "домашних батарей"),
        BlockType.WANDLICHTPUNT to Triple("настенный светильник", "настенных светильника", "настенных светильников"),
        BlockType.TL_ARMATUUR to Triple("люминесцентный светильник", "люминесцентных светильника", "люминесцентных светильников"),
        BlockType.PROJECTOR to Triple("прожектор", "прожектора", "прожекторов"),
        BlockType.NOODVERLICHTING to Triple("аварийный светильник", "аварийных светильника", "аварийных светильников"),
        BlockType.DIMMER to Triple("диммер", "диммера", "диммеров"),
        BlockType.DRUKKNOP to Triple("кнопка", "кнопки", "кнопок"),
        BlockType.BEWEGINGSMELDER to Triple("датчик движения", "датчика движения", "датчиков движения"),
        BlockType.ACCUVERWARMING to Triple("аккумуляционный обогреватель", "аккумуляционных обогревателя", "аккумуляционных обогревателей"),
        BlockType.BEL to Triple("звонок", "звонка", "звонков"),
        BlockType.THERMOSTAAT to Triple("термостат", "термостата", "термостатов"),
    )

    /** Singular / plural words for NL, FR and EN; every form contains a keyword [TextParser] knows. */
    private val otherWords: Map<Lang, Map<BlockType, Pair<String, String>>> = mapOf(
        Lang.NL to mapOf(
            BlockType.STOPCONTACT to ("stopcontact" to "stopcontacten"), BlockType.LICHTPUNT to ("lichtpunt" to "lichtpunten"),
            BlockType.SCHAKELAAR to ("schakelaar" to "schakelaars"), BlockType.WISSELSCHAKELAAR to ("wisselschakelaar" to "wisselschakelaars"),
            BlockType.KRUISSCHAKELAAR to ("kruisschakelaar" to "kruisschakelaars"), BlockType.KOOKFORNUIS to ("kookplaat" to "kookplaten"),
            BlockType.OVEN to ("oven" to "ovens"), BlockType.VAATWASSER to ("vaatwasser" to "vaatwassers"),
            BlockType.WASMACHINE to ("wasmachine" to "wasmachines"), BlockType.DROOGKAST to ("droogkast" to "droogkasten"),
            BlockType.BOILER to ("boiler" to "boilers"), BlockType.VERWARMING to ("verwarming" to "verwarmingen"),
            BlockType.WARMTEPOMP to ("warmtepomp" to "warmtepompen"), BlockType.LAADPAAL to ("laadpaal" to "laadpalen"),
            BlockType.VENTILATIE to ("ventilatie" to "ventilaties"), BlockType.KOELKAST to ("koelkast" to "koelkasten"),
            BlockType.DIEPVRIES to ("diepvriezer" to "diepvriezers"), BlockType.MICROGOLF to ("microgolf" to "microgolven"),
            BlockType.KOFFIEMACHINE to ("koffiemachine" to "koffiemachines"), BlockType.SAUNA to ("sauna" to "sauna's"),
            BlockType.POMP to ("pomp" to "pompen"), BlockType.ZONNEPANELEN to ("zonnepanelen" to "zonnepanelen"),
            BlockType.THUISBATTERIJ to ("thuisbatterij" to "thuisbatterijen"),
            BlockType.WANDLICHTPUNT to ("wandlichtpunt" to "wandlichtpunten"), BlockType.TL_ARMATUUR to ("ledstrip" to "ledstrips"),
            BlockType.PROJECTOR to ("projector" to "projectors"), BlockType.NOODVERLICHTING to ("noodverlichting" to "noodverlichtingen"),
            BlockType.DIMMER to ("dimmer" to "dimmers"), BlockType.DRUKKNOP to ("drukknop" to "drukknoppen"),
            BlockType.BEWEGINGSMELDER to ("bewegingsmelder" to "bewegingsmelders"), BlockType.ACCUVERWARMING to ("accumulatiekachel" to "accumulatiekachels"),
            BlockType.BEL to ("deurbel" to "deurbellen"), BlockType.THERMOSTAAT to ("thermostaat" to "thermostaten"),
        ),
        Lang.FR to mapOf(
            BlockType.STOPCONTACT to ("prise" to "prises"), BlockType.LICHTPUNT to ("point lumineux" to "points lumineux"),
            BlockType.SCHAKELAAR to ("interrupteur" to "interrupteurs"), BlockType.WISSELSCHAKELAAR to ("va-et-vient" to "va-et-vient"),
            BlockType.KRUISSCHAKELAAR to ("permutateur" to "permutateurs"), BlockType.KOOKFORNUIS to ("plaque de cuisson" to "plaques de cuisson"),
            BlockType.OVEN to ("four" to "fours"), BlockType.VAATWASSER to ("lave-vaisselle" to "lave-vaisselle"),
            BlockType.WASMACHINE to ("lave-linge" to "lave-linge"), BlockType.DROOGKAST to ("sèche-linge" to "sèche-linge"),
            BlockType.BOILER to ("chauffe-eau" to "chauffe-eau"), BlockType.VERWARMING to ("chauffage" to "chauffages"),
            BlockType.WARMTEPOMP to ("pompe à chaleur" to "pompes à chaleur"), BlockType.LAADPAAL to ("borne de recharge" to "bornes de recharge"),
            BlockType.VENTILATIE to ("ventilation" to "ventilations"), BlockType.KOELKAST to ("réfrigérateur" to "réfrigérateurs"),
            BlockType.DIEPVRIES to ("congélateur" to "congélateurs"), BlockType.MICROGOLF to ("micro-ondes" to "micro-ondes"),
            BlockType.KOFFIEMACHINE to ("machine à café" to "machines à café"), BlockType.SAUNA to ("sauna" to "saunas"),
            BlockType.POMP to ("pompe" to "pompes"), BlockType.ZONNEPANELEN to ("installation solaire" to "installations solaires"),
            BlockType.THUISBATTERIJ to ("batterie domestique" to "batteries domestiques"),
            BlockType.WANDLICHTPUNT to ("applique" to "appliques"), BlockType.TL_ARMATUUR to ("réglette" to "réglettes"),
            BlockType.PROJECTOR to ("projecteur" to "projecteurs"), BlockType.NOODVERLICHTING to ("éclairage de secours" to "éclairages de secours"),
            BlockType.DIMMER to ("variateur" to "variateurs"), BlockType.DRUKKNOP to ("bouton-poussoir" to "boutons-poussoirs"),
            BlockType.BEWEGINGSMELDER to ("détecteur de mouvement" to "détecteurs de mouvement"), BlockType.ACCUVERWARMING to ("radiateur à accumulation" to "radiateurs à accumulation"),
            BlockType.BEL to ("sonnette" to "sonnettes"), BlockType.THERMOSTAAT to ("thermostat" to "thermostats"),
        ),
        Lang.EN to mapOf(
            BlockType.STOPCONTACT to ("socket" to "sockets"), BlockType.LICHTPUNT to ("light" to "lights"),
            BlockType.SCHAKELAAR to ("switch" to "switches"), BlockType.WISSELSCHAKELAAR to ("two-way switch" to "two-way switches"),
            BlockType.KRUISSCHAKELAAR to ("intermediate switch" to "intermediate switches"), BlockType.KOOKFORNUIS to ("hob" to "hobs"),
            BlockType.OVEN to ("oven" to "ovens"), BlockType.VAATWASSER to ("dishwasher" to "dishwashers"),
            BlockType.WASMACHINE to ("washing machine" to "washing machines"), BlockType.DROOGKAST to ("dryer" to "dryers"),
            BlockType.BOILER to ("boiler" to "boilers"), BlockType.VERWARMING to ("heater" to "heaters"),
            BlockType.WARMTEPOMP to ("heat pump" to "heat pumps"), BlockType.LAADPAAL to ("EV charger" to "EV chargers"),
            BlockType.VENTILATIE to ("ventilation" to "ventilations"), BlockType.KOELKAST to ("fridge" to "fridges"),
            BlockType.DIEPVRIES to ("freezer" to "freezers"), BlockType.MICROGOLF to ("microwave" to "microwaves"),
            BlockType.KOFFIEMACHINE to ("coffee machine" to "coffee machines"), BlockType.SAUNA to ("sauna" to "saunas"),
            BlockType.POMP to ("pump" to "pumps"), BlockType.ZONNEPANELEN to ("solar installation" to "solar installations"),
            BlockType.THUISBATTERIJ to ("home battery" to "home batteries"),
            BlockType.WANDLICHTPUNT to ("wall light" to "wall lights"), BlockType.TL_ARMATUUR to ("LED strip" to "LED strips"),
            BlockType.PROJECTOR to ("floodlight" to "floodlights"), BlockType.NOODVERLICHTING to ("emergency light" to "emergency lights"),
            BlockType.DIMMER to ("dimmer" to "dimmers"), BlockType.DRUKKNOP to ("push button" to "push buttons"),
            BlockType.BEWEGINGSMELDER to ("motion sensor" to "motion sensors"), BlockType.ACCUVERWARMING to ("storage heater" to "storage heaters"),
            BlockType.BEL to ("doorbell" to "doorbells"), BlockType.THERMOSTAAT to ("thermostat" to "thermostats"),
        ),
    )

    private val otherRooms: Map<Lang, Map<String, String>> = mapOf(
        Lang.EN to mapOf(
            "Badkamer" to "Bathroom", "Keuken" to "Kitchen", "Woonkamer" to "Living room", "Slaapkamer" to "Bedroom",
            "Kinderkamer" to "Kids room", "Bureau" to "Office", "Hal" to "Hallway", "Toilet" to "Toilet",
            "Wasplaats" to "Laundry", "Garage" to "Garage", "Berging" to "Storage", "Zolder" to "Attic",
            "Kelder" to "Basement", "Buiten" to "Outside", "Algemeen" to "General",
        ),
        Lang.FR to mapOf(
            "Badkamer" to "Salle de bain", "Keuken" to "Cuisine", "Woonkamer" to "Séjour", "Slaapkamer" to "Chambre",
            "Kinderkamer" to "Chambre d'enfant", "Bureau" to "Bureau", "Hal" to "Hall", "Toilet" to "Toilette",
            "Wasplaats" to "Buanderie", "Garage" to "Garage", "Berging" to "Débarras", "Zolder" to "Grenier",
            "Kelder" to "Cave", "Buiten" to "Extérieur", "Algemeen" to "Général",
        ),
    )

    fun word(type: BlockType, n: Int, lang: Lang = I18n.lang): String {
        if (lang != Lang.RU) {
            val (one, many) = otherWords[lang]?.get(type) ?: return type.label.lowercase()
            return if (n == 1) one else many
        }
        val (one, few, many) = ruWords[type] ?: return type.label.lowercase()
        val m10 = n % 10
        val m100 = n % 100
        return when {
            m10 == 1 && m100 != 11 -> one
            m10 in 2..4 && m100 !in 12..14 -> few
            else -> many
        }
    }

    /** "6 розеток", "розетка" (a single item without number); other languages always carry the number ("1 oven"). */
    fun quantity(type: BlockType, n: Int, lang: Lang = I18n.lang): String =
        if (n == 1 && lang == Lang.RU) word(type, 1, lang) else "$n ${word(type, n, lang)}"

    /** "Ввод 40A, трёхфазный" in the current language. */
    fun mainLine(ampere: Int, three: Boolean, lang: Lang = I18n.lang): String = when (lang) {
        Lang.RU -> "Ввод ${ampere}A" + if (three) ", трёхфазный" else ""
        Lang.NL -> "Aansluiting ${ampere}A" + if (three) ", driefasig" else ""
        Lang.FR -> "Raccordement ${ampere}A" + if (three) ", triphasé" else ""
        Lang.EN -> "Main ${ampere}A" + if (three) ", three-phase" else ""
    }

    /** Canonical room key: the parser's room name ("Keuken", "Slaapkamer 2"), or the name itself. */
    fun canon(room: String): String {
        val r = room.trim()
        if (r.isEmpty()) return "Algemeen"
        return TextParser.detectRoom(r) ?: r.replaceFirstChar { it.uppercase() }
    }

    /** Display name of a canonical room in the current language ("Slaapkamer 2" -> "Спальня 2"); NL keeps the key. */
    fun roomName(canonical: String, lang: Lang = I18n.lang): String {
        val base = canonical.substringBefore(' ')
        val rest = canonical.substringAfter(' ', "")
        val map = if (lang == Lang.RU) ruRooms else otherRooms[lang] ?: return canonical
        val ru = map[base] ?: return canonical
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
        sb.append(mainLine(p.root.ampere ?: 40, three)).append('\n')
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
        if ((before.root.ampere ?: 40) != (after.root.ampere ?: 40)) lines += DescLine(mainLine(after.root.ampere ?: 40, after.root.poles >= 3), LineStatus.CHANGE)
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

        for (pt in known) if (pt.outlets > 1 && pt.mode != TextParser.Mode.REMOVE)
            root = withOutlets(root, canon(pt.room), pt.count, pt.outlets, total = pt.mode == TextParser.Mode.SET)

        val lines = parts.map { pt ->
            if (!pt.recognized) return@map DescLine(pt.text, LineStatus.UNKNOWN, tr("не распознано"))
            val room = canon(pt.room)
            val sign = when (pt.mode) { TextParser.Mode.SET -> ""; TextParser.Mode.ADD -> "+"; TextParser.Mode.REMOVE -> "−" }
            val note = "${roomName(room)} · $sign${quantity(pt.type!!, pt.count)}" + if (pt.outlets > 1) " ×${pt.outlets}" else ""
            if ((room to pt.type) in notFound) DescLine(pt.text, LineStatus.NOT_FOUND, tr("{0} — нет в схеме", note))
            else DescLine(pt.text, LineStatus.OK, note)
        }
        return Applied(root, lines, root != root0)
    }

    /**
     * Makes [n0] socket points of [room] multiple sockets of [outlets]; with [total] the ones that are so already count.
     * The number of points does not change: a multiple socket is one point.
     */
    private fun withOutlets(root0: Block, room: String, n0: Int, outlets: Int, total: Boolean): Block {
        var root = root0
        val mine = root.walk().filter { it.type == BlockType.STOPCONTACT && canon(it.room) == room }.toList()
        var n = n0 - if (total) mine.filter { it.outlets == outlets }.sumOf { it.count } else 0
        for (b in mine.filter { it.outlets == 1 }.reversed()) {
            if (n <= 0) break
            if (b.count <= n) root = root.update(b.id) { it.copy(outlets = outlets) }
            else {
                val parent = root.parentOf(b.id) ?: continue
                root = root.update(b.id) { it.copy(count = it.count - n) }
                root = root.insert(parent.id, b.copy(id = newId(), count = n, outlets = outlets))
            }
            n -= b.count
        }
        return root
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
        // circuits left without anything behind them disappear, with the inverter and DC devices of a removed source
        for (id in touched) {
            var b = root.find(id)
            while (b != null && b.children.isEmpty() && (b.type == BlockType.AUTOMAAT || b.type == BlockType.OMVORMER || b.type.isDcDevice)) {
                val up = root.parentOf(b.id) ?: break
                root = root.remove(b.id)
                b = root.find(up.id)
            }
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
        val genMain = gen.walk().firstOrNull { it.type == BlockType.DIFFERENTIEEL && (it.sensitivityMa ?: 0) >= 100 && !it.isKitRcd() }
        val newParts = genMain?.children ?: gen.children.filter { !it.isKitRcd() }
        // charging points and solar panels come with their own RCD beside the main one
        val beside = gen.children.filter { it.isKitRcd() }
        val mainRcd = root.walk().firstOrNull { it.type == BlockType.DIFFERENTIEEL && (it.sensitivityMa ?: 0) >= 100 && !it.isKitRcd() }
            ?: root.walk().firstOrNull { it.type == BlockType.DIFFERENTIEEL && !it.isKitRcd() }
            ?: root
        val wetRcd = root.walk().firstOrNull { d ->
            d.type == BlockType.DIFFERENTIEEL && (d.sensitivityMa ?: 300) <= 30 && !d.isKitRcd()
        }
        for (part in newParts) {
            val isWet = part.type == BlockType.DIFFERENTIEEL && (part.sensitivityMa ?: 300) <= 30 && part.walk().none { it.type == BlockType.LAADPAAL }
            if (isWet && wetRcd != null) part.children.forEach { root = root.insert(wetRcd.id, it) }
            else root = root.insert(mainRcd.id, part)
        }
        for (part in beside) root = root.insert(com.simpleelektrocad.core.model.Macros.kitHost(root, mainRcd.id).id, part)
        return root
    }
}
