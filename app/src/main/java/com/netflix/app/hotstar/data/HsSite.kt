package com.netflix.app.hotstar.data

import android.webkit.CookieManager
import com.netflix.app.data.NetMirrorApi
import com.netflix.app.data.NetMirrorSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * The Hotstar side of the NetMirror site (net11.cc with the `ott=hs` cookie),
 * the same way [com.netflix.app.prime.data.PrimeSite] reads the Prime side.
 *
 * Verified live against the site's own /hs/app.js CONFIG:
 *   GET  /home (ott=hs)                         -> hero slides + rows (HTML)
 *   GET  /hs/search.php?s=&ADSearch=false       -> { searchResult: [{ id, t }] }
 *   GET  /hs/post.php?id=                       -> meta, season[], episodes[], suggest[]
 *   GET  /hs/episodes.php?series=&s=&page=      -> episodes[] for a season
 *   POST /hs/play.php (id=)                     -> { h: "in=..." } token
 *   PLAYER = https://net89.cc/mobile/hs/player.php?id=<id>&<h>   (JW player page)
 */
object HsSite {

    const val ORIGIN = "https://net11.cc"
    const val HOME = "$ORIGIN/home"
    const val API = "$ORIGIN/hs"
    const val PLAYER = "https://net89.cc/mobile/hs/player.php"
    const val IMG = "https://imgcdn.kim/hs"

    class SiteException(message: String, val code: Int = 0) : Exception(message)

    data class Slide(
        val id: String,
        val title: String,
        val image: String,
        val meta: String,
        val badge: String,
        val synopsis: String,
    )

    data class RailRef(val title: String, val ids: List<String>)

    data class Home(val slides: List<Slide>, val rails: List<RailRef>)

    data class Hit(val id: String, val title: String)

    /**
     * The site's own `CONFIG.IMG` templates (hs_app.js) — the exact art its
     * webview loads. No width-parameterised "API" poster variants:
     *   card    /hs/v/{id}.jpg       portrait card art (rows, search, modal cards)
     *   hover   /hs/h/700/{id}.jpg   16:9 landscape card art (hover card, continue)
     *   hero    /hs/h/1080/{id}.jpg  title hero art (site modal hero, trailer frame)
     *   logo    /hs/n/{id}.png       title logo art
     *   episode /hs/h/700/{id}.jpg   episode still, keyed by the episode play id
     */
    fun card(id: String) = "$IMG/v/$id.jpg"

    fun hover(id: String) = "$IMG/h/700/$id.jpg"

    fun hero(id: String) = "$IMG/h/1080/$id.jpg"

    fun logo(id: String) = "$IMG/n/$id.png"

    fun episode(id: String) = "$IMG/h/700/$id.jpg"

    /**
     * The jar's cookies with the provider forced to hs: the Netflix / Prime
     * sides keep their own ott cookie and whichever was written last must not
     * decide what this API returns.
     */
    private fun cookies(): String {
        val raw = CookieManager.getInstance().getCookie(ORIGIN).orEmpty()
        val kept = raw.split(';').map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("ott=") }
        return (kept + "ott=hs").joinToString("; ")
    }

    private fun call(
        url: String,
        method: String = "GET",
        body: String? = null,
        referer: String = HOME,
    ): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000
            readTimeout = 25_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", NetMirrorSession.WEB_UA)
            setRequestProperty("Accept", "application/json, text/plain, */*")
            setRequestProperty("Accept-Language", "en-IN,en;q=0.9")
            setRequestProperty("Referer", referer)
            val ck = cookies()
            if (ck.isNotBlank()) setRequestProperty("Cookie", ck)
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                setRequestProperty("X-Requested-With", "XMLHttpRequest")
                setRequestProperty("Origin", ORIGIN)
            }
        }
        try {
            if (body != null) conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
            if (code !in 200..299) throw SiteException("HTTP $code from ${URL(url).host}", code)
            return text
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun get(path: String): String = withContext(Dispatchers.IO) { call(API + path) }

    // -------------------------------------------------------------------- home

    suspend fun home(): Home = withContext(Dispatchers.IO) {
        val html = call(HOME)
        val slides = ArrayList<Slide>()
        val rows = ArrayList<RailRef>()

        val rowsAt = html.indexOf("id=\"rows\"")
        val heroAt = html.indexOf("id=\"hero\"")
        if (heroAt >= 0) {
            val end = if (rowsAt > heroAt) rowsAt else minOf(html.length, heroAt + 80_000)
            val heroHtml = html.substring(heroAt, end)
            heroHtml.split("class=\"hero-slide").drop(1).forEach { part ->
                val id = Regex("data-id=\"(\\d+)\"").find(part)?.groupValues?.get(1) ?: return@forEach
                val title = Regex("<img class=\"hero-logo\"[^>]*alt=\"([^\"]*)\"").find(part)
                    ?.groupValues?.get(1).orEmpty()
                val image = Regex("class=\"bg\" style=\"background-image: url\\(&quot;(.*?)&quot;\\)\"")
                    .find(part)?.groupValues?.get(1).orEmpty()
                val badge = Regex("class=\"hero-rank\">([^<]*)<").find(part)?.groupValues?.get(1).orEmpty()
                val meta = Regex("class=\"hero-meta\">([^<]*)<").find(part)?.groupValues?.get(1).orEmpty()
                val sub = Regex("class=\"hero-sub\">(.*?)</p>", RegexOption.DOT_MATCHES_ALL)
                    .find(part)?.groupValues?.get(1)?.trim().orEmpty()
                slides += Slide(id, title.trim(), image, meta.trim(), badge.trim(), sub)
            }
        }
        if (rowsAt >= 0) {
            val rowsHtml = html.substring(rowsAt)
            val heads = Regex("<div class=\"row-head\">\\s*<h1>([^<]*)</h1>").findAll(rowsHtml).toList()
            heads.forEachIndexed { i, m ->
                val title = m.groupValues[1].trim()
                val start = m.range.last + 1
                val end = heads.getOrNull(i + 1)?.range?.first ?: minOf(rowsHtml.length, start + 60_000)
                if (end <= start) return@forEachIndexed
                val ids = Regex("data-id=\"(\\d+)\"").findAll(rowsHtml.substring(start, end))
                    .map { it.groupValues[1] }
                    .distinct()
                    .take(24)
                    .toList()
                if (ids.size >= 2) rows += RailRef(title, ids)
            }
        }
        Home(slides, rows)
    }

    // ------------------------------------------------------------------- search

    suspend fun search(query: String): List<Hit> = withContext(Dispatchers.IO) {
        val url = "$API/search.php?s=" + URLEncoder.encode(query, "UTF-8") + "&ADSearch=false"
        val json = JSONObject(call(url))
        val arr = json.optJSONArray("searchResult") ?: return@withContext emptyList()
        val out = ArrayList<Hit>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id.isBlank()) continue
            out += Hit(id, o.optString("t"))
        }
        out
    }

    // ------------------------------------------------------------------- detail

    suspend fun post(id: String): JSONObject = withContext(Dispatchers.IO) {
        val json = JSONObject(call("$API/post.php?id=$id"))
        if (json.optString("status") != "y") {
            throw SiteException(json.optString("error").ifBlank { "Title not found" })
        }
        json
    }

    suspend fun episodes(seriesId: String, seasonId: String): List<JSONObject> =
        withContext(Dispatchers.IO) {
            val out = ArrayList<JSONObject>()
            var page = 1
            while (page <= 8) {
                val json = JSONObject(call("$API/episodes.php?series=$seriesId&s=$seasonId&page=$page"))
                val arr: JSONArray = json.optJSONArray("episodes") ?: break
                if (arr.length() == 0) break
                for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out += it }
                if (json.optInt("nextPageShow", 0) != 1) break
                page++
            }
            out
        }

    // ------------------------------------------------------------------- player

    /** Exact URL the site's own player opens: net89's `/mobile/hs/player.php?id=<id>&<h>`. */
    suspend fun playerUrl(playId: String): String = withContext(Dispatchers.IO) {
        val body = "id=" + URLEncoder.encode(playId, "UTF-8")
        val json = JSONObject(call("$API/play.php", method = "POST", body = body))
        val h = json.optString("h")
        if (h.isBlank()) throw SiteException("Player returned no link")
        "$PLAYER?id=$playId&$h"
    }

    /**
     * One HLS source from the site player's own playlist: the m3u8 the JW page
     * hands to its player (`Auto` / `Mid HD` 720p / `Low HD` 480p).
     */
    data class PlaySource(val label: String, val url: String)

    /**
     * The playlist the site player uses for [playId], fetched the same way its
     * player page does: play.php token -> player.php attrs (time/hash/title) ->
     * POST-less GET `/mobile/hs/playlist2.php?id=&t=&tm=&h=` -> sources[].
     */
    /** Code carried by [SiteException] when the CDN answered with its abuse clip. */
    const val CODE_ABUSE = 220884

    const val ABUSE_MESSAGE =
        "NetMirror is serving its \"STOP Abuse\" clip instead of this title (session missing or rate-limited). " +
            "Sign in to NetMirror or try again in a few minutes."

    suspend fun sources(playId: String): List<PlaySource> = withContext(Dispatchers.IO) {
        var last: SiteException? = null
        // A fresh play.php token usually mints a clean master on the next try
        // when the placeholder came from a momentary throttle; give it 3 shots.
        for (attempt in 0 until 3) {
            try {
                return@withContext resolveSources(playId)
            } catch (e: SiteException) {
                last = e
                if (e.code != CODE_ABUSE) throw e
                if (attempt < 2) Thread.sleep(600)
            }
        }
        throw last ?: SiteException("No stream for this title")
    }

    private fun resolveSources(playId: String): List<PlaySource> {
        val body = "id=" + URLEncoder.encode(playId, "UTF-8")
        val json = JSONObject(call("$API/play.php", method = "POST", body = body))
        val h = json.optString("h")
        if (h.isBlank()) throw SiteException("Player returned no link")
        val player = "$PLAYER?id=$playId&$h"
        val html = call(player, referer = HOME)
        val time = bodyAttr(html, "data-time")
        val hash = bodyAttr(html, "data-h")
        val title = bodyAttr(html, "data-title")
        val playlist = call(
            "https://net89.cc/mobile/hs/playlist2.php?id=$playId&t=" + URLEncoder.encode(title, "UTF-8") +
                "&tm=$time&h=$hash",
            referer = player,
        )
        val arr = JSONArray(playlist)
        val srcs = arr.optJSONObject(0)?.optJSONArray("sources") ?: JSONArray()
        val out = ArrayList<PlaySource>()
        for (i in 0 until srcs.length()) {
            val o = srcs.optJSONObject(i) ?: continue
            val file = o.optString("file")
            if (file.isBlank()) continue
            val url = if (file.startsWith("http")) file else "https://net89.cc$file"
            out += PlaySource(o.optString("label").ifBlank { "Auto" }, url)
        }
        if (out.isEmpty()) throw SiteException("No stream for this title")
        // Guard: with a stale/missing site session (or while the network is
        // rate-limited) the CDN still answers 200 with a well-formed master
        // whose variants all point at the fixed "STOP Abuse" clip. Probe the
        // master here so neither the player nor a download ever surfaces it as
        // if it were the title.
        val master = out.firstOrNull { it.label.equals("Auto", ignoreCase = true) } ?: out.first()
        val probe = runCatching { call(master.url, referer = "https://net89.cc/") }.getOrNull()
        if (probe != null && NetMirrorApi.isAbusePlaylist(probe)) {
            throw SiteException(ABUSE_MESSAGE, CODE_ABUSE)
        }
        return out
    }

    private fun bodyAttr(html: String, name: String): String =
        Regex("$name=\"([^\"]*)\"").find(html)?.groupValues?.get(1).orEmpty()
}
