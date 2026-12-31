package com.simpleelektrocad.core.ai

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonSchemaLocalValidation
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaBase64ImageSource
import com.anthropic.models.beta.messages.BetaContentBlockParam
import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.MessageCreateParams
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonPropertyDescription
import com.simpleelektrocad.core.io.ProjectJson
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.rules.Finding
import com.simpleelektrocad.core.i18n.tr

/**
 * Optional online assistant on top of the offline rule engine, using the official Anthropic SDK.
 *
 * - [designFromDescription]: free text in any language -> structured [HouseSpec] (structured outputs),
 *   which is then turned into a conform schema by [SchemaGenerator] + [com.simpleelektrocad.core.rules.RuleEngine].
 *   The model only decides *what is in the house*; the deterministic engine decides the wiring.
 * - [review]: explains the current schema and the rule findings in plain language.
 *
 * Blocking calls: run them off the main thread.
 */
/**
 * @param textModel for text work ([designFromDescription], [review]): Sonnet is enough and costs half
 * @param photoModel for reading a board photo ([readBoardPhoto]), where Opus reads the devices better
 * @param baseUrl another API address (tests against a local server); null: the Anthropic API
 */
class ClaudeAssistant(
    apiKey: String,
    private val textModel: String = TEXT_MODEL,
    private val photoModel: String = PHOTO_MODEL,
    baseUrl: String? = null,
) : AutoCloseable {

    companion object {
        const val TEXT_MODEL = "claude-sonnet-5-5"
        const val PHOTO_MODEL = "claude-opus-5-5"

        private val SYSTEM = """
            You are an assistant for Belgian residential electrical installations (AREI/RGIE) that helps build an
            "eendraadschema" (single-line diagram). Answer in the language of the user.
        """.trimIndent()

        private val ALLOWED_TYPES = BlockType.consumers.joinToString(", ") { "${it.name} (${it.nl})" } +
            ", SCHAKELAAR (light switch), WISSELSCHAKELAAR (two-way switch), KRUISSCHAKELAAR (intermediate switch), " +
            "DIMMER (dimmer), DRUKKNOP (push button), BEWEGINGSMELDER (motion sensor), THERMOSTAAT (thermostat)"
    }

    private val client: AnthropicClient = AnthropicOkHttpClient.builder().apiKey(apiKey).apply { if (baseUrl != null) baseUrl(baseUrl) }.build()

    class AssistantException(message: String) : Exception(message)

    // ---- structured output DTOs (Jackson bean style so the SDK can derive a JSON schema)

    class AiItem {
        @JsonProperty(required = true)
        @JsonPropertyDescription("Item type code, one of the allowed codes")
        var type: String = ""

        @JsonProperty(required = true)
        @JsonPropertyDescription("Number of items of this type in the room (a double socket counts as 2)")
        var count: Int = 1
    }

    class AiRoom {
        @JsonProperty(required = true)
        @JsonPropertyDescription("Room name in Dutch, e.g. Keuken, Badkamer, Woonkamer, Slaapkamer 1, Garage, Buiten")
        var name: String = ""

        @JsonProperty(required = true)
        var items: List<AiItem> = emptyList()
    }

    class AiHouse {
        @JsonProperty(required = true)
        var rooms: List<AiRoom> = emptyList()

        @JsonProperty(required = true)
        @JsonPropertyDescription("Main connection rating in ampere (typical 40, 50 or 63)")
        var mainAmpere: Int = 40

        @JsonProperty(required = true)
        @JsonPropertyDescription("True for a three-phase connection (3N400V)")
        var threePhase: Boolean = false

        @JsonProperty(required = true)
        @JsonPropertyDescription("Short remarks for the user about assumptions you made, in the user's language")
        var notes: String = ""
    }

    data class Design(val spec: HouseSpec, val notes: String)

    class AiDevice {
        @JsonProperty(required = true)
        @JsonPropertyDescription("Unique short reference you invent for this device, e.g. d1, d2")
        var ref: String = ""

        @JsonProperty(required = true)
        @JsonPropertyDescription("ref of the device this one is fed from (upstream); empty string for the top-level supply")
        var parentRef: String = ""

        @JsonProperty(required = true)
        @JsonPropertyDescription("Device kind code: AANSLUITING (meter/teller), HOOFDSCHAKELAAR, DIFFERENTIEEL (RCD), AUTOMAAT (circuit breaker = one kring), VERDEELBORD (feed to a sub-board), or a consumer/control code")
        var kind: String = ""

        @JsonProperty(required = true)
        @JsonPropertyDescription("Device tag or circuit letter as written, e.g. -F3, -FI1, B; empty if none")
        var tag: String = ""

        @JsonProperty(required = true)
        @JsonPropertyDescription("Text label as written (destination, room, board name); empty if none")
        var label: String = ""

        @JsonProperty(required = true)
        @JsonPropertyDescription("Rated current In in A; 0 if unreadable")
        var ampere: Int = 0

        @JsonProperty(required = true)
        @JsonPropertyDescription("Number of poles 1-4; 0 if unknown")
        var poles: Int = 0

        @JsonProperty(required = true)
        @JsonPropertyDescription("RCD sensitivity in mA (30, 100, 300); 0 if not an RCD or unreadable")
        var sensitivityMa: Int = 0

        @JsonProperty(required = true)
        @JsonPropertyDescription("RCD type AC, A or B; empty if unknown")
        var rcdType: String = ""

        @JsonProperty(required = true)
        @JsonPropertyDescription("Breaker curve B, C or D; empty if unknown")
        var curve: String = ""

        @JsonProperty(required = true)
        @JsonPropertyDescription("Outgoing cable as written, e.g. 'XVB 3G2,5', 'EXVB 5xG6'; empty if none")
        var cable: String = ""

        @JsonProperty(required = true)
        @JsonPropertyDescription("Number of identical items (e.g. 3 sockets on one tap); 1 by default")
        var count: Int = 1

        @JsonProperty(required = true)
        var room: String = ""
    }

    class AiBoard {
        @JsonProperty(required = true)
        @JsonPropertyDescription("What the photo shows: 'schema' (drawing) or 'board' (physical distribution board)")
        var source: String = ""

        @JsonProperty(required = true)
        @JsonPropertyDescription("Board title, e.g. ALGEMEEN BORD")
        var boardName: String = ""

        @JsonProperty(required = true)
        var devices: List<AiDevice> = emptyList()

        @JsonProperty(required = true)
        @JsonPropertyDescription("Main connection rating in A; 0 if unknown")
        var mainAmpere: Int = 0

        @JsonProperty(required = true)
        @JsonPropertyDescription("True for a three-phase supply (3x230V or 3N400V)")
        var threePhase: Boolean = false

        @JsonProperty(required = true)
        @JsonPropertyDescription("What was hard to read or uncertain, and anything visibly wrong, in the user's language")
        var notes: String = ""
    }

    data class PhotoResult(val root: com.simpleelektrocad.core.model.Block, val boardName: String, val notes: String, val deviceCount: Int)

    /**
     * Reads a photo of a distribution board or of a paper eendraadschema and reconstructs the block tree.
     * @param imageBase64 base64 JPEG/PNG data (downscale to ~1600 px on the long side before sending).
     */
    fun readBoardPhoto(imageBase64: String, mediaType: String = "image/jpeg", hint: String = ""): PhotoResult {
        val params = MessageCreateParams.builder()
            .model(photoModel)
            .maxTokens(32000L)
            .system(SYSTEM)
            .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
            .fallbacksDefault()
            .addUserMessageOfContentBlockParams(
                listOf(
                    BetaContentBlockParam.ofImage(
                        BetaBase64ImageSource.builder()
                            .data(imageBase64)
                            .mediaType(BetaBase64ImageSource.MediaType.of(mediaType))
                            .build()
                    ),
                    BetaContentBlockParam.ofText(
                        """
                        This photo shows either a Belgian electrical distribution board (physical breakers and RCDs with
                        their labels) or a printed eendraadschema / EPLAN single-line drawing (possibly rotated or at an angle).
                        Reconstruct the installation as a flat list of devices with parent references:
                        supply (AANSLUITING / TELLER) -> main switch -> RCDs (DIFFERENTIEEL) -> circuit breakers (AUTOMAAT,
                        one per kring) -> what each circuit feeds (consumers, switches, or VERDEELBORD for a feed to another board).
                        Consumer/control codes: $ALLOWED_TYPES, TELERUPTOR, TRANSFORMATOR.
                        Read ratings exactly as printed (In, poles, mA, curve, cable such as "XVB 3G2,5").
                        Do not invent devices that are not visible; use 0 / empty for unreadable values and explain in notes.
                        Ignore names, addresses, phone numbers and other personal data in title blocks.
                        ${if (hint.isNotBlank()) "User hint: $hint" else ""}
                        """.trimIndent()
                    ),
                )
            )
            .outputConfig(AiBoard::class.java, BetaOutputConfig.Effort.HIGH, JsonSchemaLocalValidation.YES)
            .build()

        val response = client.beta().messages().create(params)
        if (response.stopReason().orElse(null) == BetaStopReason.REFUSAL) {
            throw AssistantException(tr("Запрос отклонён моделью."))
        }
        val board = response.content().firstNotNullOfOrNull { it.text().orElse(null)?.text() }
            ?: throw AssistantException(tr("Пустой ответ модели."))
        val devices = board.devices.map {
            BoardImport.Device(
                ref = it.ref, parentRef = it.parentRef, kind = it.kind, tag = it.tag, label = it.label,
                ampere = it.ampere, poles = it.poles, sensitivityMa = it.sensitivityMa, rcdType = it.rcdType,
                curve = it.curve, cable = it.cable, count = it.count, room = it.room,
            )
        }
        val root = BoardImport.build(
            devices,
            mainAmpere = board.mainAmpere.takeIf { it > 0 } ?: 40,
            mainPoles = if (board.threePhase) 4 else 2,
        )
        return PhotoResult(root, board.boardName, board.notes, devices.size)
    }

    /** Free-text description -> room/item inventory. */
    fun designFromDescription(description: String): Design {
        val params = MessageCreateParams.builder()
            .model(textModel)
            .maxTokens(16000L)
            .system(SYSTEM)
            // Server-side fallback if a request is declined by a safety classifier.
            .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
            .fallbacksDefault()
            .addUserMessage(
                """
                Turn this description of a dwelling into an inventory of electrical points per room.
                Allowed item type codes: $ALLOWED_TYPES.
                When the description is vague, use typical Belgian practice (e.g. a bedroom has ~4 sockets,
                1 light and 1 switch; a kitchen ~6 sockets plus its appliances) and mention it in notes.

                Description:
                $description
                """.trimIndent()
            )
            .outputConfig(AiHouse::class.java, BetaOutputConfig.Effort.MEDIUM, JsonSchemaLocalValidation.YES)
            .build()

        val response = client.beta().messages().create(params)
        if (response.stopReason().orElse(null) == BetaStopReason.REFUSAL) {
            throw AssistantException(tr("Запрос отклонён моделью. Переформулируйте описание."))
        }
        val house = response.content().firstNotNullOfOrNull { it.text().orElse(null)?.text() }
            ?: throw AssistantException(tr("Пустой ответ модели."))

        val rooms = house.rooms.map { r ->
            RoomSpec(
                name = r.name.ifBlank { "Algemeen" },
                items = r.items.mapNotNull { i ->
                    val t = runCatching { BlockType.valueOf(i.type.trim().uppercase()) }.getOrNull()
                        ?: TextParser.detectItem(i.type)
                    t?.takeIf { it.isConsumer || it.isSwitch || it == BlockType.THERMOSTAAT }?.let { ItemSpec(it, i.count.coerceIn(1, 100)) }
                },
            )
        }
        return Design(HouseSpec(rooms, house.mainAmpere.coerceIn(16, 100), house.threePhase), house.notes)
    }

    /** Plain-language review of the schema, grounded in the rule engine's findings. */
    fun review(project: Project, findings: List<Finding>, question: String = ""): String {
        val findingsText = findings.joinToString("\n") { "- [${it.severity}] ${it.ruleId}: ${it.message}" }
            .ifBlank { "(no findings)" }
        val params = MessageCreateParams.builder()
            .model(textModel)
            .maxTokens(16000L)
            .system(SYSTEM)
            .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
            .fallbacksDefault()
            .outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.MEDIUM).build())
            .addUserMessage(
                """
                Here is an eendraadschema as JSON (tree: Aansluiting -> differentieel -> automaat (kring) -> consumers)
                and the findings of a deterministic AREI rule checker.

                Explain briefly what is wrong and why, suggest practical improvements, and point out anything the
                checker may have missed. Do not contradict the checker's hard errors. Keep it concise, use a short
                list. ${if (question.isNotBlank()) "The user also asks: $question" else ""}

                SCHEMA:
                ${ProjectJson.encode(com.simpleelektrocad.core.model.Underlays.strip(project))}

                FINDINGS:
                $findingsText
                """.trimIndent()
            )
            .build()

        val response = client.beta().messages().create(params)
        if (response.stopReason().orElse(null) == BetaStopReason.REFUSAL) {
            throw AssistantException(tr("Запрос отклонён моделью."))
        }
        return response.content().mapNotNull { it.text().orElse(null)?.text() }.joinToString("\n").trim()
    }

    override fun close() = client.close()
}
