package com.simpleelektrocad.app.ai

import com.simpleelektrocad.app.Photo
import com.simpleelektrocad.core.ai.CompactAi
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.rules.Finding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/**
 * The AI behind "build from description", "board from photo" and "review": Claude through the PRO
 * server in the main app, Gemini Nano on the phone in the Nano app. Both need an active PRO
 * subscription. Each build flavor provides [Engines.create].
 */
interface AiEngine {
    /** Shown on buttons: "Claude", "Gemini Nano". */
    val name: String
    /** True when the engine runs on the PRO server and needs the PRO sign-in token. */
    val needsKey: Boolean
    /** Whether the engine can be used now; for an on-device model also download state. */
    val status: StateFlow<EngineStatus>

    /** Checks availability again (on-device model: installed, downloadable, unsupported). */
    fun refresh(scope: CoroutineScope) {}

    /** Starts downloading the on-device model. */
    fun download(scope: CoroutineScope) {}

    suspend fun design(description: String): CompactAi.Design
    suspend fun readPhoto(photo: Photo, hint: String): CompactAi.PhotoResult
    suspend fun review(project: Project, findings: List<Finding>, question: String): String
}

data class EngineStatus(
    val ready: Boolean,
    /** Explanation for the user; empty when there is nothing to say. */
    val text: String = "",
    val canDownload: Boolean = false,
    val downloading: Boolean = false,
    /** 0..1 while the size is known. */
    val progress: Float? = null,
)
