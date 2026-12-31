package com.simpleelektrocad.core.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

/** New versions from the GitHub releases of the project (public repository: no token needed). */
object Updates {
    const val LATEST = "https://api.github.com/repos/bestof-bv/Simple-ElektroCAD/releases/latest"
    const val PAGE = "https://github.com/bestof-bv/Simple-ElektroCAD/releases/latest"

    /** Which file of a release this installation needs. */
    enum class Kind { APK, NANO_APK, SETUP_EXE, MSI }

    data class Asset(val name: String, val url: String)
    data class Release(val version: String, val page: String, val notes: String, val assets: List<Asset>) {
        /** The download of [kind], or null when the release has none. */
        fun asset(kind: Kind): Asset? = assets.firstOrNull { a ->
            val n = a.name
            when (kind) {
                Kind.APK -> n.endsWith(".apk") && !n.contains("Nano", ignoreCase = true)
                Kind.NANO_APK -> n.endsWith(".apk") && n.contains("Nano", ignoreCase = true)
                Kind.SETUP_EXE -> n.endsWith(".exe")
                Kind.MSI -> n.endsWith(".msi")
            }
        }
    }

    /** "v1.0.0", "0.9.10-nano" → [1, 0, 0], [0, 9, 10]; null when it is no version ("dev"). */
    fun numbers(v: String): List<Int>? {
        val core = v.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
        val parts = core.split('.')
        if (parts.isEmpty() || parts.any { it.toIntOrNull() == null }) return null
        return parts.map { it.toInt() }
    }

    /** true when [latest] is a higher version than [current] (1.0.0 > 0.9.10 > 0.9.9). */
    fun isNewer(latest: String, current: String): Boolean {
        val a = numbers(latest) ?: return false
        val b = numbers(current) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private val json = Json { ignoreUnknownKeys = true }

    /** The GitHub "latest release" JSON. */
    fun parse(text: String): Release {
        val o = json.parseToJsonElement(text).jsonObject
        fun JsonObject.s(k: String) = this[k]?.jsonPrimitive?.contentOrNull ?: ""
        val assets = o["assets"]?.jsonArray?.map { it.jsonObject }?.map { Asset(it.s("name"), it.s("browser_download_url")) } ?: emptyList()
        return Release(o.s("tag_name").removePrefix("v"), o.s("html_url").ifEmpty { PAGE }, o.s("body"), assets)
    }

    /** Asks GitHub for the latest release (blocking: call it off the main thread). */
    fun fetch(url: String = LATEST, timeoutMs: Int = 10_000): Release {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = timeoutMs
        c.readTimeout = timeoutMs
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("User-Agent", "SimpleElektroCAD")
        try {
            val code = c.responseCode
            if (code != 200) error("HTTP $code")
            return parse(c.inputStream.bufferedReader(Charsets.UTF_8).readText())
        } finally {
            c.disconnect()
        }
    }
}
