package com.simpleelektrocad.core.io

import com.simpleelektrocad.core.model.Project
import kotlinx.serialization.json.Json

object ProjectJson {
    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    fun encode(p: Project): String = json.encodeToString(Project.serializer(), p)
    fun decode(s: String): Project = json.decodeFromString(Project.serializer(), s)
}
