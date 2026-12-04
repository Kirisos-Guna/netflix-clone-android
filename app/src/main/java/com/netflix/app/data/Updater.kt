package com.netflix.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Release check against the project's public GitHub releases. No SDK, no service:
 * one HTTPS call for the latest tag and its APK asset.
 */
object Updater {
    const val OWNER = "Kirisos-Guna"
    const val REPO = "netflix-clone-android"

    data class Release(
        val version: String,
        val notes: String,
        val pageUrl: String,
        val apkUrl: String?,
    )

    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = URL("https://api.github.com/repos/$OWNER/$REPO/releases/latest")
                .openConnection() as HttpURLConnection
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "NetflixCloneUpdater")
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000
            if (conn.responseCode != 200) return@withContext null
            val body = conn.inputStream.bufferedReader().readText()
            val o = JSONObject(body)
            val tag = o.optString("tag_name").removePrefix("v")
            if (tag.isBlank()) return@withContext null
            var apk: String? = null
            val assets = o.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    if (a.optString("name").endsWith(".apk", true)) {
                        apk = a.optString("browser_download_url")
                        break
                    }
                }
            }
            Release(
                version = tag,
                notes = o.optString("body"),
                pageUrl = o.optString("html_url"),
                apkUrl = apk,
            )
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    /** Compares dotted versions numerically; "1.10.0" is newer than "1.9.0". */
    fun isNewer(latest: String, current: String): Boolean {
        fun parts(v: String) = v.split(".").mapNotNull { it.trim().toIntOrNull() }
        val a = parts(latest)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
