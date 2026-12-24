package com.simpleelektrocad.app.ai

import com.simpleelektrocad.app.Photo
import com.simpleelektrocad.core.ai.ClaudeAssistant
import com.simpleelektrocad.core.ai.CompactAi
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.pro.ProConfig
import com.simpleelektrocad.core.rules.Finding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/**
 * Claude through the PRO server (main Android app and desktop): [token] is the user's PRO access
 * token, [baseUrl] the Anthropic-compatible AI proxy of the PRO server, which holds the real key.
 */
class ClaudeEngine(private val token: () -> String, private val baseUrl: String = ProConfig.default.aiBaseUrl) : AiEngine {
    override val name = "Claude"
    override val needsKey = true
    override val status: StateFlow<EngineStatus> = MutableStateFlow(EngineStatus(ready = true))

    private suspend fun <T> use(block: (ClaudeAssistant) -> T): T = withContext(Dispatchers.IO) { ClaudeAssistant(token(), baseUrl = baseUrl).use(block) }

    override suspend fun design(description: String): CompactAi.Design = use { a ->
        val d = a.designFromDescription(description)
        CompactAi.Design(d.spec, d.notes)
    }

    override suspend fun readPhoto(photo: Photo, hint: String): CompactAi.PhotoResult {
        val jpeg = withContext(Dispatchers.IO) { photo.base64Jpeg() }
        return use { a ->
            val r = a.readBoardPhoto(jpeg, "image/jpeg", hint)
            CompactAi.PhotoResult(r.root, r.boardName, r.notes, r.deviceCount)
        }
    }

    override suspend fun review(project: Project, findings: List<Finding>, question: String): String =
        use { a -> a.review(project, findings, question) }
}
