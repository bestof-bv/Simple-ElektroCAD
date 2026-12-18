package com.simpleelektrocad.app.ai

import android.app.Application

/** Main app: Claude through the Anthropic API with the user's key. */
object Engines {
    fun create(app: Application, apiKey: () -> String): AiEngine = ClaudeEngine(apiKey)
}
