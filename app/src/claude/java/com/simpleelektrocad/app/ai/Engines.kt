package com.simpleelektrocad.app.ai

import android.app.Application
import android.content.Context
import android.net.Uri
import com.simpleelektrocad.app.Photos
import com.simpleelektrocad.core.ai.ClaudeAssistant
import com.simpleelektrocad.core.ai.CompactAi
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.rules.Finding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** Main app: Claude through the Anthropic API with the user's key. */
object Engines {
    fun create(app: Application, apiKey: () -> String): AiEngine = ClaudeEngine(apiKey)
}

private class ClaudeEngine(private val apiKey: () -> String) : AiEngine {
    override val name = "Claude"
    override val needsKey = true
    override val status: StateFlow<EngineStatus> = MutableStateFlow(EngineStatus(ready = true))

    private suspend fun <T> use(block: (ClaudeAssistant) -> T): T = withContext(Dispatchers.IO) { ClaudeAssistant(apiKey()).use(block) }

    override suspend fun design(description: String): CompactAi.Design = use { a ->
        val d = a.designFromDescription(description)
        CompactAi.Design(d.spec, d.notes)
    }

    override suspend fun readPhoto(context: Context, uri: Uri, hint: String): CompactAi.PhotoResult {
        val jpeg = withContext(Dispatchers.IO) { Photos.toBase64Jpeg(context, uri) }
        return use { a ->
            val r = a.readBoardPhoto(jpeg, "image/jpeg", hint)
            CompactAi.PhotoResult(r.root, r.boardName, r.notes, r.deviceCount)
        }
    }

    override suspend fun review(project: Project, findings: List<Finding>, question: String): String =
        use { a -> a.review(project, findings, question) }
}
