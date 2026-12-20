package com.netflix.app.prime.data

import android.content.Context
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import com.netflix.app.data.DownloadMeta
import com.netflix.app.data.OfflineDownloads
import com.netflix.app.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Real Prime downloads on the shared Media3 OfflineDownloads engine.
 *
 * The site's player resolves a play id through POST /pv/play.php -> the net89
 * player page -> /pv/playlist2.php sources[]; that m3u8 is handed to the same
 * download manager Netflix and Hotstar use. Every Prime row carries a
 * `imgcdn.kim/pv/...` poster so it stays invisible to the other providers.
 */
@OptIn(UnstableApi::class)
object PrimeDownloads {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private data class Item(
        val key: String,
        val titleId: String,
        val playId: String,
        val title: String,
        val episode: String,
        val episodeTitle: String,
        val episodeMeta: String,
        val still: String,
    )

    private val registry = ConcurrentHashMap<String, Item>()
    private val starting = java.util.Collections.synchronizedSet(HashSet<String>())

    @Volatile
    private var appContext: Context? = null

    private const val PREFIX = "${PrimeSite.IMG}/"

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    fun isPrime(meta: DownloadMeta?): Boolean = meta != null && meta.poster.startsWith(PREFIX)

    /** Remembers play ids + labels for every title/episode a details page shows. */
    fun register(t: Title) {
        val id = t.id
        if (t.kind == Kind.Movie) {
            val playId = t.videoUrl.ifBlank { id }
            registry[id] = Item(
                key = id, titleId = id, playId = playId, title = t.name,
                episode = "", episodeTitle = "",
                episodeMeta = "${t.minutes / 60}h ${t.minutes % 60}m",
                still = PrimeSite.poster(playId),
            )
        }
        t.seasons.forEach { s ->
            s.episodes.forEach { ep ->
                if (ep.videoUrl.isBlank()) return@forEach
                val key = AppState.epKey(id, s.number, ep.number)
                registry[key] = Item(
                    key = key, titleId = id, playId = ep.videoUrl, title = t.name,
                    episode = "S${s.number} E${ep.number}",
                    episodeTitle = ep.title,
                    episodeMeta = "${ep.minutes}m  ${ep.airDate}",
                    still = PrimeSite.poster(ep.videoUrl),
                )
            }
        }
    }

    /** Key the Prime UI addresses this request by (movie id, or id:S:E). */
    private fun keyOf(meta: DownloadMeta): String {
        val m = Regex("S(\\d+)\\s+E(\\d+)").find(meta.episode) ?: return meta.titleId
        return AppState.epKey(meta.titleId, m.groupValues[1].toInt(), m.groupValues[2].toInt())
    }

    private fun mine(meta: DownloadMeta, profile: String): Boolean {
        val owner = meta.profileId
        if (owner.isNotBlank()) return owner == profile
        return profile == Repository.profiles.firstOrNull()?.id.orEmpty()
    }

    /** Live download rows for the active profile, keyed the way the Prime UI asks. */
    fun states(): Map<String, DlState> {
        val profile = AppState.profileId
        val out = LinkedHashMap<String, DlState>()
        OfflineDownloads.downloads.values.forEach { d ->
            val meta = DownloadMeta.from(d.request.data.toString(Charsets.UTF_8)) ?: return@forEach
            if (!isPrime(meta) || !mine(meta, profile)) return@forEach
            val key = keyOf(meta)
            val done = d.state == Download.STATE_COMPLETED
            val pct = if (done) 100f else OfflineDownloads.displayPercent(d).coerceIn(0f, 100f)
            val paused = OfflineDownloads.isPaused(d) || d.state == Download.STATE_FAILED
            val status = when {
                done -> DlStatus.Done
                paused -> DlStatus.Paused
                pct <= 0f -> DlStatus.Queued
                else -> DlStatus.Downloading
            }
            val bytes = d.bytesDownloaded.coerceAtLeast(0L)
            val total = when {
                done -> bytes
                pct > 0f -> (bytes * 100.0 / pct).toLong()
                else -> 0L
            }
            out[key] = DlState(pct / 100f, status, (total / (1024 * 1024)).toInt())
        }
        return out
    }

    private fun downloadFor(key: String): Download? {
        val profile = AppState.profileId
        return OfflineDownloads.downloads.values.firstOrNull { d ->
            val meta = DownloadMeta.from(d.request.data.toString(Charsets.UTF_8)) ?: return@firstOrNull false
            isPrime(meta) && mine(meta, profile) && keyOf(meta) == key
        }
    }

    /**
     * Request id of a completed download for this title / episode, or null.
     * The player uses it to play the cached copy (works with no network).
     */
    fun completedRequestId(titleId: String, season: Int, episode: Int): String? {
        val key = if (season > 0 && episode > 0) AppState.epKey(titleId, season, episode) else titleId
        val d = downloadFor(key) ?: return null
        return if (d.state == Download.STATE_COMPLETED) d.request.id else null
    }

    /** Download metadata stored in a row's request, for offline labels/player. */
    fun metaForRequest(requestId: String): DownloadMeta? =
        OfflineDownloads.get(requestId)?.let { DownloadMeta.from(it.request.data.toString(Charsets.UTF_8)) }

    /** Download metadata for a Prime UI key (id or id:S:E). */
    fun metaForKey(key: String): DownloadMeta? =
        downloadFor(key)?.let { DownloadMeta.from(it.request.data.toString(Charsets.UTF_8)) }

    fun start(key: String, extraLanguage: String?) {
        if (starting.contains(key) || downloadFor(key) != null) return
        starting.add(key)
        scope.launch {
            try {
                val item = resolve(key) ?: throw IllegalStateException("Title details aren't loaded yet")
                val height = if (AppState.choices["Download quality"] == "Best") 1080 else 720
                val sources = withContext(Dispatchers.IO) { PrimeSite.sources(item.playId) }
                val source = if (height >= 1080) {
                    sources.firstOrNull { it.label.equals("Full HD", true) }
                        ?: sources.firstOrNull { it.label.equals("Auto", true) }
                        ?: sources.first()
                } else {
                    sources.firstOrNull { it.label.equals("Mid HD", true) }
                        ?: sources.firstOrNull { it.label.equals("Auto", true) }
                        ?: sources.first()
                }
                val meta = DownloadMeta(
                    titleId = item.titleId,
                    playId = item.playId,
                    title = item.title,
                    episode = item.episode,
                    poster = PrimeSite.poster(item.titleId),
                    audio = "Default",
                    subtitle = "Off",
                    audioLanguage = extraLanguage.orEmpty(),
                    textLanguage = "",
                    resolution = if (height >= 1080) "Full HD 1080p" else "HD 720p",
                    profileId = AppState.profileId,
                    episodeTitle = item.episodeTitle,
                    episodeMeta = item.episodeMeta,
                    backdrop = PrimeSite.backdrop(item.titleId),
                    still = item.still,
                )
                OfflineDownloads.enqueue(source.url, meta, "", "", height) { r ->
                    starting.remove(key)
                    if (r.isSuccess) OfflineDownloads.refresh()
                    else toast(r.exceptionOrNull()?.message ?: "Couldn't start the download")
                }
            } catch (e: Exception) {
                starting.remove(key)
                toast(e.message ?: "Couldn't start the download")
            }
        }
    }

    private suspend fun resolve(key: String): Item? {
        registry[key]?.let { return it }
        val parts = key.split(":")
        val id = parts.firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        var full = PrimeRepo.details(id) ?: return null
        register(full)
        if (parts.size >= 3) {
            val s = parts[1].toIntOrNull() ?: return registry[key]
            if (full.seasons.firstOrNull { it.number == s }?.episodes.isNullOrEmpty()) {
                PrimeRepo.loadSeason(id, s)?.let { loaded ->
                    full = loaded
                    register(loaded)
                }
            }
        }
        return registry[key]
    }

    fun pause(key: String) {
        downloadFor(key)?.let { OfflineDownloads.pause(it.request.id) }
    }

    fun resume(key: String) {
        downloadFor(key)?.let { OfflineDownloads.resume(it.request.id) }
    }

    fun cancel(key: String) {
        downloadFor(key)?.let { OfflineDownloads.delete(it.request.id) }
    }

    private fun toast(msg: String) {
        val c = appContext ?: return
        Toast.makeText(c, msg, Toast.LENGTH_SHORT).show()
    }
}
