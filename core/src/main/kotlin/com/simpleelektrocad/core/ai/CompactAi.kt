package com.simpleelektrocad.core.ai

import com.simpleelektrocad.core.calc.Calculations
import com.simpleelektrocad.core.model.Block
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Numbering
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.rules.Finding
import com.simpleelektrocad.core.rules.Severity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import com.simpleelektrocad.core.i18n.tr

/**
 * Prompts and answer parsing for a small on-device model (Gemini Nano): short prompts that fit a few
 * thousand tokens, a compact JSON answer format, and a parser that tolerates what small models produce
 * (text around the JSON, code fences, trailing commas, an answer cut off in the middle of a list).
 * The model only lists what it sees or reads; the schema itself is still built by the deterministic
 * generator and checked by the rule engine.
 */
object CompactAi {
    class ParseException(message: String) : Exception(message)

    /** Result of a description: the inventory and remarks of the model. */
    data class Design(val spec: HouseSpec, val notes: String)

    /** Result of a photo: the reconstructed tree. */
    data class PhotoResult(val root: Block, val boardName: String, val notes: String, val deviceCount: Int)

    private val itemCodes = (BlockType.consumers + listOf(BlockType.SCHAKELAAR, BlockType.WISSELSCHAKELAAR, BlockType.KRUISSCHAKELAAR, BlockType.DIMMER, BlockType.DRUKKNOP, BlockType.BEWEGINGSMELDER, BlockType.THERMOSTAAT))
        .joinToString(", ") { it.name }

    // ------------------------------------------------------------------ description -> inventory

    fun designPrompt(description: String): String = """
        You help an electrician in Belgium. Turn the description of a home into a list of electrical points per room.
        Answer with JSON only, no other text, in exactly this form:
        {"items":[{"room":"Keuken","type":"STOPCONTACT","count":6}],"mainAmpere":40,"threePhase":false,"notes":""}
        type is one of: $itemCodes.
        Room names in Dutch (Keuken, Badkamer, Woonkamer, Slaapkamer 1, Garage, Buiten).
        If something is not said, use typical Belgian practice and say so in notes (short, in Russian).

        Description:
        ${description.trim().take(1500)}
    """.trimIndent()

    fun parseDesign(answer: String): Design {
        val obj = parseObject(answer)
        val items = (obj?.get("items") as? JsonArray)?.mapNotNull { it as? JsonObject }
            ?: salvageObjects(answer).filter { it.containsKey("type") }
        if (items.isEmpty()) throw ParseException(tr("Модель не вернула список точек."))
        val rooms = LinkedHashMap<String, MutableList<ItemSpec>>()
        for (i in items) {
            val type = itemType(i.str("type")) ?: continue
            val room = i.str("room").ifBlank { "Algemeen" }
            val count = (i.int("count") ?: 1).coerceIn(1, 100)
            rooms.getOrPut(room) { mutableListOf() } += ItemSpec(type, count)
        }
        if (rooms.isEmpty()) throw ParseException(tr("Модель не назвала ни одного известного прибора."))
        val spec = HouseSpec(
            rooms = rooms.map { (name, list) -> RoomSpec(name, list) },
            mainAmpere = (obj?.int("mainAmpere") ?: 40).coerceIn(16, 100),
            threePhase = obj?.bool("threePhase") ?: false,
        )
        return Design(spec, obj?.str("notes").orEmpty())
    }

    private fun itemType(code: String): BlockType? {
        val t = runCatching { BlockType.valueOf(code.trim().uppercase()) }.getOrNull() ?: TextParser.detectItem(code)
        return t?.takeIf { it.isConsumer || it.isSwitch || it == BlockType.THERMOSTAAT }
    }

    // ------------------------------------------------------------------ photo -> device list

    fun photoPrompt(hint: String): String = """
        The photo shows a Belgian electrical distribution board or a single-line diagram (eendraadschema).
        List every device you can read, from the supply down, as JSON only, no other text:
        {"board":"","mainAmpere":40,"threePhase":false,"devices":[
        {"ref":"d1","parent":"","kind":"AANSLUITING","tag":"","label":"","A":40,"poles":2,"mA":0,"rcd":"","curve":"","cable":"","count":1,"room":""}
        ],"notes":""}
        kind: AANSLUITING (meter), HOOFDSCHAKELAAR, DIFFERENTIEEL (RCD), AUTOMAAT (circuit breaker), VERDEELBORD (feed to another board),
        or what a circuit feeds: $itemCodes.
        parent is the ref of the device it is fed from. A is the rated current, mA the RCD sensitivity, curve B/C/D,
        cable as printed (e.g. XVB 3G2,5). Use 0 or "" for what you cannot read; do not invent devices.
        Ignore names and addresses. notes: short, in Russian.
        ${if (hint.isNotBlank()) "Hint from the user: ${hint.take(200)}" else ""}
    """.trimIndent()

    fun parsePhoto(answer: String): PhotoResult {
        val obj = parseObject(answer)
        val raw = (obj?.get("devices") as? JsonArray)?.mapNotNull { it as? JsonObject }
            ?: salvageObjects(answer).filter { it.containsKey("kind") }
        if (raw.isEmpty()) throw ParseException(tr("Модель не нашла на фото ни одного аппарата."))
        val devices = raw.mapIndexed { i, d ->
            BoardImport.Device(
                ref = d.str("ref").ifBlank { "d${i + 1}" },
                parentRef = d.str("parent").ifBlank { d.str("parentRef") },
                kind = d.str("kind"),
                tag = d.str("tag"),
                label = d.str("label"),
                ampere = d.int("A") ?: d.int("ampere") ?: 0,
                poles = d.int("poles") ?: 0,
                sensitivityMa = d.int("mA") ?: d.int("sensitivityMa") ?: 0,
                rcdType = d.str("rcd").ifBlank { d.str("rcdType") },
                curve = d.str("curve"),
                cable = d.str("cable"),
                count = (d.int("count") ?: 1).coerceIn(1, 100),
                room = d.str("room"),
            )
        }
        val root = BoardImport.build(
            devices,
            mainAmpere = obj?.int("mainAmpere")?.takeIf { it > 0 } ?: 40,
            mainPoles = if (obj?.bool("threePhase") == true) 4 else 2,
        )
        val cut = if (obj == null) tr("Ответ модели был обрезан: распознана только часть аппаратов. ") else ""
        return PhotoResult(root, obj?.str("board").orEmpty(), (cut + obj?.str("notes").orEmpty()).trim(), devices.size)
    }

    // ------------------------------------------------------------------ review

    /**
     * Review prompt with a compact text summary of the schema (the full JSON would not fit the small model)
     * and the findings of the rule checker, most important first.
     */
    fun reviewPrompt(project: Project, findings: List<Finding>, question: String): String {
        val lines = mutableListOf<String>()
        for (root in project.roots) {
            val names = Numbering.compute(root)
            val calc = Calculations.analyze(project, root).associateBy { it.circuitId }
            for (board in Numbering.boards(root)) for (k in Numbering.circuitsOf(board)) {
                val loads = k.walkLoads().groupBy { it.type }.entries.joinToString(", ") { (t, l) -> "${l.sumOf { it.count }} ${t.nl.lowercase()}" }
                val c = calc[k.id]
                lines += buildString {
                    append(names[k.id] ?: "?").append(": ")
                    append("${k.polesText} ${k.effectiveCurve}${k.ampere ?: "?"} A, ")
                    append(k.cableDescription() ?: "kabel ?")
                    k.cableLengthM?.let { append(" ${it.toInt()} m") }
                    if (loads.isNotBlank()) append(" — ").append(loads)
                    c?.let { append(String.format(java.util.Locale.ROOT, " (Ib %.1f A", it.ib)); it.dropPct?.let { d -> append(String.format(java.util.Locale.ROOT, ", ΔU %.1f %%", d)) }; append(")") }
                }
                if (lines.size >= 30) break
            }
        }
        val important = findings.sortedBy { it.severity.ordinal }.filter { it.severity != Severity.INFO }.take(12)
        val findingsText = important.joinToString("\n") { "- ${it.severity}: ${it.message.take(160)}" }.ifBlank { "- нет замечаний" }
        return """
            Ты помогаешь электрику в Бельгии (правила AREI/RGIE). Ниже кратко описан щит и замечания автоматической проверки.
            Кратко объясни главные проблемы и что исправить, списком из 3–6 пунктов, по-русски.
            Не спорь с ошибками проверки. ${if (question.isNotBlank()) "Вопрос пользователя: ${question.take(300)}" else ""}

            ЛИНИИ:
            ${lines.joinToString("\n")}

            ЗАМЕЧАНИЯ:
            $findingsText
        """.trimIndent()
    }

    private fun Block.walkLoads(): List<Block> =
        children.flatMap { c -> if (c.type == BlockType.VERDEELBORD) emptyList() else listOfNotNull(c.takeIf { it.type.isConsumer }) + c.walkLoads() }

    // ------------------------------------------------------------------ lenient JSON

    private val json = Json { isLenient = true; ignoreUnknownKeys = true }

    /** The outermost JSON object of the answer, or null when there is none or it is cut off. */
    fun parseObject(answer: String): JsonObject? {
        val text = answer.replace("```json", "").replace("```", "")
        val start = text.indexOf('{')
        if (start < 0) return null
        val end = matchingBrace(text, start) ?: return null
        val body = text.substring(start, end + 1).replace(Regex(",\\s*([}\\]])"), "$1")
        return runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
    }

    /** Every complete innermost-level object of the answer: what is left of a list when the answer was cut off. */
    fun salvageObjects(answer: String): List<JsonObject> {
        val out = mutableListOf<JsonObject>()
        val text = answer.replace("```json", "").replace("```", "")
        var i = text.indexOf('{', 1)
        while (i in text.indices) {
            val end = matchingBrace(text, i)
            if (end != null) {
                val body = text.substring(i, end + 1).replace(Regex(",\\s*([}\\]])"), "$1")
                val o = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
                if (o != null && o.values.none { it is JsonArray }) { out += o; i = text.indexOf('{', end + 1); continue }
            }
            i = text.indexOf('{', i + 1)
        }
        return out
    }

    private fun matchingBrace(text: String, start: Int): Int? {
        var depth = 0; var inString = false; var escape = false
        for (i in start until text.length) {
            val ch = text[i]
            if (inString) {
                if (escape) escape = false else if (ch == '\\') escape = true else if (ch == '"') inString = false
                continue
            }
            when (ch) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> { depth--; if (depth == 0) return i }
            }
        }
        return null
    }

    private fun JsonObject.prim(key: String): JsonPrimitive? = (this[key] as? JsonElement)?.let { it as? JsonPrimitive }
    private fun JsonObject.str(key: String): String = prim(key)?.contentOrNull?.trim().orEmpty()
    private fun JsonObject.int(key: String): Int? = prim(key)?.let { p -> p.intOrNull ?: p.contentOrNull?.filter { it.isDigit() }?.toIntOrNull() }
    private fun JsonObject.bool(key: String): Boolean? = prim(key)?.let { p -> p.booleanOrNull ?: p.contentOrNull?.lowercase()?.let { it == "true" || it == "yes" } }
}
