package com.netflix.app.prime.data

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

/**
 * The Prime side of the site the user actually watches.
 *
 * The website (net11.cc) is a Vite SPA whose data comes from `/pv endpoints`. Its
 * own player calls `POST /pv/play.php` with a title id and gets back the real
 * player URL on net52.cc (`/pv/player.php?...&in=...`). That is the same
 * session and the same catalogue, so the app reads and plays exactly what the
 * site shows, with the WebView's cookies.
 *
 * Verified live:
 *   GET  /pv/homepage.php          -> slider[] + post[] rails (ids + cate)
 *   GET  /pv/post.php?id=          -> full metadata + episodes + season[]
 *   GET  /pv/episodes.php?s=&series=&page= -> one season's episodes
 *   GET  /pv/search.php?s=         -> id / t / y / r
 *   POST /pv/play.php  (id=)       -> { h: "https://net52.cc/pv/player.php?..." }
 */
object PrimeSite {
    const val ORIGIN = "https://net11.cc"
    const val API = "$ORIGIN/pv"
    const val HOME = "$ORIGIN/home"
    const val IMG = "https://imgcdn.kim/pv"

    class SiteException(message: String, val code: Int = 0) : Exception(message)

    data class Slide(
        val id: String,
        val title: String,
        val image: String,
        val logo: String,
        val synopsis: String,
        val maturity: String,
    )

    data class RailRef(val title: String, val ids: List<String>)

    data class Home(val slides: List<Slide>, val rails: List<RailRef>)

    data class Hit(val id: String, val title: String, val year: String, val runtime: String)

    fun poster(id: String) = "$IMG/341/$id.jpg"
    /** 2:3 key art used by the app's poster rails (site's `pv/v` folder). */
    fun portrait(id: String) = "$IMG/v/$id.jpg"
    fun logo(id: String) = "$IMG/n/341/$id.jpg"
    fun backdrop(id: String) = "$IMG/c/$id.jpg"

    /**
     * The jar's cookies with the provider forced to pv: the Netflix side of the
     * same site keeps its own ott cookie, and whichever was written last must
     * not decide what this API returns.
     */
    private fun cookies(): String {
        val raw = CookieManager.getInstance().getCookie(ORIGIN).orEmpty()
        val kept = raw.split(';').map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("ott=") }
        return (kept + "ott=pv").joinToString("; ")
    }

    // ---------------------------------------------------------------- transport

    // The site API throttles bursts with 403/429: keep a small shared gap between
    // requests so season pages and metadata never knock each other out.
    private val paceLock = Any()
    private var lastCallAt = 0L
    private const val MIN_CALL_GAP_MS = 180L

    private fun pace() {
        synchronized(paceLock) {
            val wait = MIN_CALL_GAP_MS - (System.currentTimeMillis() - lastCallAt)
            if (wait > 0) Thread.sleep(wait)
            lastCallAt = System.currentTimeMillis()
        }
    }

    private fun call(
        url: String,
        method: String = "GET",
        body: String? = null,
        referer: String = HOME,
    ): String {
        pace()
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
        val json = JSONObject(call("$API/homepage.php"))
        val slides = ArrayList<Slide>()
        json.optJSONArray("slider")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                slides += Slide(
                    id = id,
                    title = o.optString("title"),
                    image = o.optString("img"),
                    logo = o.optString("namelogo"),
                    synopsis = o.optString("desc"),
                    maturity = o.optString("ua"),
                )
            }
        }
        val rails = ArrayList<RailRef>()
        json.optJSONArray("post")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val cate = o.optString("cate").ifBlank { "Prime" }
                val ids = o.optString("ids").split(',').map { it.trim() }.filter { it.isNotBlank() }
                if (ids.isNotEmpty()) rails += RailRef(cate, ids)
            }
        }
        Home(slides, rails)
    }

    // ------------------------------------------------------------------ detail

    suspend fun post(id: String): JSONObject = withContext(Dispatchers.IO) {
        val json = JSONObject(call("$API/post.php?id=$id"))
        if (json.optString("status") != "y") {
            throw SiteException(json.optString("error").ifBlank { "Title not found" })
        }
        json
    }

    /** One page of episodes for a season plus whether another page exists. */
    suspend fun episodesPage(
        seriesId: String,
        seasonId: String,
        page: Int,
    ): Pair<List<JSONObject>, Boolean> = withContext(Dispatchers.IO) {
        var lastError: Exception? = null
        repeat(3) { attempt ->
            try {
                val json = JSONObject(
                    call("$API/episodes.php?s=$seasonId&series=$seriesId&page=$page"),
                )
                val arr: JSONArray? = json.optJSONArray("episodes")
                val out = ArrayList<JSONObject>()
                if (arr != null) {
                    for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out += it }
                }
                val hasNext = json.optInt("nextPageShow", 0) == 1 && out.isNotEmpty()
                return@withContext (out to hasNext)
            } catch (e: Exception) {
                lastError = e
                kotlinx.coroutines.delay(700L * (attempt + 1))
            }
        }
        throw lastError ?: SiteException("Couldn't load episodes")
    }

    suspend fun episodes(seriesId: String, seasonId: String): List<JSONObject> = withContext(Dispatchers.IO) {
        val out = ArrayList<JSONObject>()
        val seenIds = HashSet<String>()
        var page = 1
        while (page <= 25) {
            val (items, hasNext) = try {
                episodesPage(seriesId, seasonId, page)
            } catch (e: Exception) {
                // Keep pages already fetched rather than dropping the whole season.
                break
            }
            var added = 0
            items.forEach { o ->
                val id = o.optString("id").ifBlank { "${page}_$added" }
                if (seenIds.add(id)) {
                    out += o
                    added++
                }
            }
            // Guard against a server ignoring the page parameter.
            if (!hasNext || added == 0) break
            page++
        }
        out
    }

    // ------------------------------------------------------------------ search

    suspend fun search(query: String): List<Hit> = withContext(Dispatchers.IO) {
        val url = "$API/search.php?s=" + java.net.URLEncoder.encode(query, "UTF-8")
        val json = JSONObject(call(url))
        val arr = json.optJSONArray("searchResult") ?: return@withContext emptyList()
        val out = ArrayList<Hit>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id.isBlank()) continue
            out += Hit(id, o.optString("t"), o.optString("y"), o.optString("r"))
        }
        out
    }

    // ------------------------------------------------------------------ player

    /** Exact URL the site's own `<iframe>` loads: net52's `/pv/player.php`. */
    suspend fun playerUrl(playId: String): String = withContext(Dispatchers.IO) {
        val body = "id=" + java.net.URLEncoder.encode(playId, "UTF-8")
        val json = JSONObject(call("$API/play.php", method = "POST", body = body))
        val h = json.optString("h")
        if (h.isBlank()) throw SiteException("Player returned no link")
        h
    }

    /** One HLS source from the site player's playlist (Auto / Mid HD 720p / Full HD 1080p). */
    data class PlaySource(val label: String, val url: String)

    /**
     * The playlist the site's JW page feeds its player, resolved the same way:
     * POST /pv/play.php -> player page attrs (time / hash / title) ->
     * GET net89 `/pv/playlist2.php?id=&t=&tm=&h=` -> sources[].
     */
    /** Code carried by [SiteException] when the CDN answered with its abuse clip. */
    const val CODE_ABUSE = 220884

    const val ABUSE_MESSAGE =
        "NetMirror is serving its \"STOP Abuse\" clip instead of this title (session missing or rate-limited). " +
            "Sign in to NetMirror or try again in a few minutes."

    suspend fun sources(playId: String): List<PlaySource> = withContext(Dispatchers.IO) {
        var last: SiteException? = null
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
        val body = "id=" + java.net.URLEncoder.encode(playId, "UTF-8")
        val json = JSONObject(call("$API/play.php", method = "POST", body = body))
        val h = json.optString("h")
        if (h.isBlank()) throw SiteException("Player returned no link")
        val html = call(h, referer = HOME)
        val time = bodyAttr(html, "data-time")
        val hash = bodyAttr(html, "data-h")
        val title = bodyAttr(html, "data-title")
        val playlist = call(
            "https://net89.cc/pv/playlist2.php?id=$playId&t=" +
                java.net.URLEncoder.encode(title, "UTF-8") + "&tm=$time&h=$hash",
            referer = h,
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
        // Refuse the CDN's "STOP Abuse" placeholder master (stale session or
        // rate-limited network) so a download never records that clip.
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
