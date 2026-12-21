package com.simpleelektrocad.app.ai

import android.app.Application

/** Main app: Claude through the PRO server. */
object Engines {
    fun create(app: Application, token: () -> String): AiEngine = ClaudeEngine(token)
}
