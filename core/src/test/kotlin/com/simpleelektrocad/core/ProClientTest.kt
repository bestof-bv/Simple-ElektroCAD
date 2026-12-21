package com.simpleelektrocad.core

import com.simpleelektrocad.core.pro.ProClient
import com.simpleelektrocad.core.pro.ProConfig
import com.simpleelektrocad.core.pro.ProException
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProClientTest {
    private val seen = mutableListOf<String>()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { ex ->
            val body = ex.requestBody.readBytes().decodeToString()
            val auth = ex.requestHeaders.getFirst("Authorization") ?: ""
            seen += "${ex.requestMethod} ${ex.requestURI} ${ex.requestHeaders.getFirst("apikey")} $auth $body"
            val (code, out) = when (ex.requestURI.path) {
                "/auth/v1/otp" -> 200 to "{}"
                "/auth/v1/verify" -> if (body.contains("\"123456\"")) 200 to """{"access_token":"A1","refresh_token":"R1","expires_in":3600,"user":{"email":"anna@example.com"}}"""
                    else 403 to """{"code":403,"msg":"Token has expired or is invalid"}"""
                "/auth/v1/token" -> 200 to """{"access_token":"A2","refresh_token":"R2","expires_in":3600}"""
                "/functions/v1/pro/status" -> 200 to (if (auth == "Bearer A1") """{"signedIn":true,"email":"anna@example.com","active":true,"status":"active","until":"2027-01-21T10:00:00Z","renews":true,"price":"12.09","priceExcl":"9.99","vatRate":21,"currency":"EUR","interval":"1 month","aiTokens":123456}"""
                    else """{"signedIn":false,"active":false,"price":"4.99","currency":"EUR","interval":"1 month"}""")
                "/functions/v1/pro/checkout" -> 200 to """{"url":"https://pay.mollie.com/tr_1"}"""
                else -> 404 to """{"error":"not found"}"""
            }
            val b = out.toByteArray()
            ex.sendResponseHeaders(code, b.size.toLong()); ex.responseBody.use { it.write(b) }
        }
        start()
    }
    private val config = ProConfig("http://127.0.0.1:${server.address.port}/", "anon")
    private val client = ProClient(config) { 1_000_000L }

    @AfterTest fun stop() = server.stop(0)

    @Test fun signInStatusCheckout() {
        client.sendCode(" anna@example.com ")
        assertTrue(seen.last().contains("\"email\":\"anna@example.com\""))
        assertTrue(seen.last().contains("anon Bearer anon"))
        val e = assertFailsWith<ProException> { client.verify("anna@example.com", "000000") }
        assertEquals(403, e.code); assertEquals("Token has expired or is invalid", e.message)

        val s = client.verify("anna@example.com", "123456")
        assertEquals("A1", s.accessToken); assertEquals(1_000_000L + 3_600_000L, s.expiresAt)
        assertFalse(s.needsRefresh(1_000_000L)); assertTrue(s.needsRefresh(1_000_000L + 3_590_000L))

        assertFalse(client.status(null).signedIn)
        val st = client.status(s)
        assertTrue(st.active); assertEquals("2027-01-21T10:00:00Z", st.until); assertEquals("12.09", st.price)
        assertEquals("9.99", st.priceExcl); assertEquals("21", st.vatRate); assertEquals(123456L, st.aiTokens)
        assertEquals("https://pay.mollie.com/tr_1", client.checkout(s))
        assertTrue(seen.last().contains("Bearer A1"))

        val r = client.refresh(s)
        assertEquals("A2", r.accessToken); assertEquals("anna@example.com", r.email)
        assertTrue(seen.last().startsWith("POST /auth/v1/token?grant_type=refresh_token"))
        assertEquals("http://127.0.0.1:${server.address.port}/functions/v1/pro/ai", config.aiBaseUrl)
    }

    @Test fun notConfigured() {
        assertFalse(ProConfig("", "").configured)
        assertFailsWith<ProException> { ProClient(ProConfig("", "")).status(null) }
    }
}
