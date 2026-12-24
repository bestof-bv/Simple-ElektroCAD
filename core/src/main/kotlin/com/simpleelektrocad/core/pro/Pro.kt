package com.simpleelektrocad.core.pro

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Properties

/** Where the PRO server is: `pro.properties` in the core resources (empty = no PRO in this build). */
data class ProConfig(val url: String, val anonKey: String) {
    val configured get() = url.isNotBlank() && anonKey.isNotBlank()
    /** Anthropic-compatible base URL of the AI proxy; the SDK adds /v1/messages. */
    val aiBaseUrl get() = "${url.trimEnd('/')}/functions/v1/pro/ai"

    companion object {
        val default: ProConfig by lazy {
            val p = Properties()
            ProConfig::class.java.getResourceAsStream("/pro.properties")?.use { p.load(it) }
            ProConfig(p.getProperty("supabase.url", "").trim(), p.getProperty("supabase.anonKey", "").trim())
        }
    }
}

/** A signed-in user: Supabase Auth tokens. [expiresAt] in epoch milliseconds. */
data class ProSession(val accessToken: String, val refreshToken: String, val expiresAt: Long, val email: String) {
    fun needsRefresh(now: Long = System.currentTimeMillis()) = now > expiresAt - 60_000
}

/** What the server says about the user and the plan. */
data class ProStatus(
    val signedIn: Boolean = false,
    val email: String = "",
    val active: Boolean = false,
    /** none | pending | active | past_due | canceled */
    val status: String = "none",
    /** ISO date-time until which PRO is paid. */
    val until: String? = null,
    val renews: Boolean = false,
    /** Charged amount, BTW included. */
    val price: String = "",
    /** Advertised amount, BTW excluded (empty from older servers). */
    val priceExcl: String = "",
    val vatRate: String = "",
    val currency: String = "EUR",
    val interval: String = "1 month",
    /** AI tokens (input + output) used this calendar month. */
    val aiTokens: Long = 0,
)

class ProException(val code: Int, message: String) : IOException(message)

/**
 * The PRO account: sign-in with a code sent by e-mail (Supabase Auth), subscription status, Mollie
 * checkout and cancel through the "pro" edge function. Plain HTTP, so it runs on Android and desktop.
 */
class ProClient(private val config: ProConfig = ProConfig.default, private val now: () -> Long = System::currentTimeMillis) {
    private val json = Json { ignoreUnknownKeys = true }
    private val base get() = config.url.trimEnd('/')

    /** Sends a 6-digit sign-in code (and creates the account the first time). */
    fun sendCode(email: String) {
        call("POST", "/auth/v1/otp", buildJsonObject { put("email", email.trim()); put("create_user", true) })
    }

    fun verify(email: String, code: String): ProSession =
        session(call("POST", "/auth/v1/verify", buildJsonObject { put("type", "email"); put("email", email.trim()); put("token", code.trim()) }), email.trim())

    fun refresh(s: ProSession): ProSession =
        session(call("POST", "/auth/v1/token?grant_type=refresh_token", buildJsonObject { put("refresh_token", s.refreshToken) }), s.email)

    fun signOut(s: ProSession) {
        runCatching { call("POST", "/auth/v1/logout", JsonObject(emptyMap()), token = s.accessToken) }
    }

    fun status(s: ProSession?): ProStatus {
        val o = call("GET", "/functions/v1/pro/status", null, token = s?.accessToken)
        fun str(k: String) = o[k]?.jsonPrimitive?.contentOrNull
        return ProStatus(
            signedIn = o["signedIn"]?.jsonPrimitive?.booleanOrNull ?: false,
            email = str("email") ?: "",
            active = o["active"]?.jsonPrimitive?.booleanOrNull ?: false,
            status = str("status") ?: "none",
            until = str("until"),
            renews = o["renews"]?.jsonPrimitive?.booleanOrNull ?: false,
            price = str("price") ?: "",
            priceExcl = str("priceExcl") ?: "",
            vatRate = str("vatRate") ?: "",
            currency = str("currency") ?: "EUR",
            interval = str("interval") ?: "1 month",
            aiTokens = o["aiTokens"]?.jsonPrimitive?.longOrNull ?: 0,
        )
    }

    /** Returns the Mollie checkout URL to open in the browser. */
    fun checkout(s: ProSession): String =
        call("POST", "/functions/v1/pro/checkout", JsonObject(emptyMap()), token = s.accessToken)["url"]?.jsonPrimitive?.contentOrNull
            ?: throw ProException(500, "no checkout url")

    fun cancel(s: ProSession) {
        call("POST", "/functions/v1/pro/cancel", JsonObject(emptyMap()), token = s.accessToken)
    }

    private fun session(o: JsonObject, email: String): ProSession {
        val access = o["access_token"]?.jsonPrimitive?.contentOrNull ?: throw ProException(500, "no access token")
        val refresh = o["refresh_token"]?.jsonPrimitive?.contentOrNull ?: ""
        val expiresIn = o["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600
        val mail = o["user"]?.jsonObject?.get("email")?.jsonPrimitive?.contentOrNull ?: email
        return ProSession(access, refresh, now() + expiresIn * 1000, mail)
    }

    private fun call(method: String, path: String, body: JsonObject?, token: String? = null): JsonObject {
        if (!config.configured) throw ProException(0, "PRO is not configured in this build")
        val c = URL(base + path).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("apikey", config.anonKey)
            c.setRequestProperty("Authorization", "Bearer ${token ?: config.anonKey}")
            c.setRequestProperty("Accept", "application/json")
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.use { it.readBytes().decodeToString() } ?: ""
            if (code !in 200..299) throw ProException(code, errorText(text).ifBlank { "HTTP $code" })
            return if (text.isBlank()) JsonObject(emptyMap()) else json.parseToJsonElement(text).jsonObject
        } finally {
            c.disconnect()
        }
    }

    private fun errorText(text: String): String = runCatching {
        val o = json.parseToJsonElement(text).jsonObject
        listOf("msg", "error_description", "message", "error").firstNotNullOfOrNull { o[it]?.jsonPrimitive?.contentOrNull } ?: text
    }.getOrDefault(text).take(300)
}
