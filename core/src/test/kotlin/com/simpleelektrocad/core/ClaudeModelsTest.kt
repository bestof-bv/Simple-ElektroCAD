package com.simpleelektrocad.core

import com.simpleelektrocad.core.ai.ClaudeAssistant
import com.simpleelektrocad.core.model.Project
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Text work goes to Sonnet, the board photo to Opus (the PRO server bills by model). */
class ClaudeModelsTest {
    private val models = mutableListOf<String>()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { ex ->
            val body = ex.requestBody.readBytes().decodeToString()
            models += Regex("\"model\"\\s*:\\s*\"([^\"]+)\"").find(body)!!.groupValues[1]
            val err = """{"type":"error","error":{"type":"invalid_request_error","message":"stop"}}""".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(400, err.size.toLong()); ex.responseBody.use { it.write(err) }
        }
        start()
    }

    @AfterTest fun stop() = server.stop(0)

    @Test
    fun textSonnetPhotoOpus() {
        ClaudeAssistant("key", baseUrl = "http://127.0.0.1:${server.address.port}").use { a ->
            runCatching { a.designFromDescription("Keuken: 2 stopcontacten") }
            runCatching { a.review(Project(), emptyList()) }
            runCatching { a.readBoardPhoto("AAAA") }
        }
        assertEquals(listOf("claude-sonnet-5-5", "claude-sonnet-5-5", "claude-opus-5-5"), models)
    }
}
