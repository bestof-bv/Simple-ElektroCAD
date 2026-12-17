package com.simpleelektrocad.core.ai

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonSchemaLocalValidation
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.MessageCreateParams
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.annotation.JsonPropertyDescription
import com.simpleelektrocad.core.io.ProjectJson
import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.rules.Finding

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
class ClaudeAssistant(apiKey: String, private val model: String = DEFAULT_MODEL) : AutoCloseable {

    companion object {
        const val DEFAULT_MODEL = "claude-opus-5-5"

        private val SYSTEM = """
            You are an assistant for Belgian residential electrical installations (AREI/RGIE) that helps build an
            "eendraadschema" (single-line diagram). Answer in the language of the user.
        """.trimIndent()

        private val ALLOWED_TYPES = BlockType.consumers.joinToString(", ") { "${it.name} (${it.nl})" } +
            ", SCHAKELAAR (light switch)"
    }

    private val client: AnthropicClient = AnthropicOkHttpClient.builder().apiKey(apiKey).build()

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

    /** Free-text description -> room/item inventory. */
    fun designFromDescription(description: String): Design {
        val params = MessageCreateParams.builder()
            .model(model)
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
            throw AssistantException("Запрос отклонён моделью. Переформулируйте описание.")
        }
        val house = response.content().firstNotNullOfOrNull { it.text().orElse(null)?.text() }
            ?: throw AssistantException("Пустой ответ модели.")

        val rooms = house.rooms.map { r ->
            RoomSpec(
                name = r.name.ifBlank { "Algemeen" },
                items = r.items.mapNotNull { i ->
                    val t = runCatching { BlockType.valueOf(i.type.trim().uppercase()) }.getOrNull()
                        ?: TextParser.detectItem(i.type)
                    t?.takeIf { it.isConsumer || it == BlockType.SCHAKELAAR }?.let { ItemSpec(it, i.count.coerceIn(1, 100)) }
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
            .model(model)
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
                ${ProjectJson.encode(project)}

                FINDINGS:
                $findingsText
                """.trimIndent()
            )
            .build()

        val response = client.beta().messages().create(params)
        if (response.stopReason().orElse(null) == BetaStopReason.REFUSAL) {
            throw AssistantException("Запрос отклонён моделью.")
        }
        return response.content().mapNotNull { it.text().orElse(null)?.text() }.joinToString("\n").trim()
    }

    override fun close() = client.close()
}
