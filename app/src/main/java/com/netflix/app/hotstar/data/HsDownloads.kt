package com.netflix.app.hotstar.data

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import com.netflix.app.data.AppState
import com.netflix.app.data.DownloadMeta
import com.netflix.app.data.OfflineDownloads
import com.netflix.app.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One Hotstar download row, flattened from Media3's Download + DownloadMeta. */
data class HsDownloadRow(
    val requestId: String,
    val titleId: String,
    val playId: String,
    val title: String,
    val episode: String,
    val episodeTitle: String,
    val episodeMeta: String,
    val poster: String,
    val resolution: String,
    val percent: Int,
    val paused: Boolean,
    val completed: Boolean,
    val running: Boolean,
    val bytes: Long,
) {
    val isSeries: Boolean get() = episode.isNotBlank() || episodeTitle.isNotBlank()

    /** Best-effort total size: exact once complete, scaled by progress before that. */
    val estimatedBytes: Long
        get() = when {
            completed -> bytes
            percent > 0 -> bytes * 100L / percent
            else -> 0L
        }
}

/**
 * The Hotstar side of the download engine. Playback resolves its stream through
 * the site player; downloads resolve the same playlist (`playlist2.php` -> HLS
 * sources) and hand the m3u8 to the shared [OfflineDownloads] engine with the
 * profile's quality, same store Netflix/Prime use.
 */
@OptIn(UnstableApi::class)
object HsDownloads {
    private const val PREFS = "hotstar_downloads"
    private const val KEY_QUALITY = "quality"

    /**
     * Quality choices the Select Quality sheet offers. HD takes the site's full
     * master playlist (Auto) and lets the track selector pick the best variant
     * the title carries up to 1080p (NetMirror's Hotstar streams top out at
     * 720p today; a 1080p rendition is taken whenever one is served).
     */
    data class Quality(val label: String, val sourceLabel: String, val height: Int)

    val qualities = listOf(
        Quality("HD (1080p)", "Auto", 1080),
        Quality("SD (480p)", "Low HD", 480),
        Quality("Auto", "Auto", 720),
    )

    fun defaultQuality(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_QUALITY, 0).coerceIn(0, qualities.size - 1)

    fun setDefaultQuality(context: Context, index: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_QUALITY, index.coerceIn(0, qualities.size - 1)).apply()
    }

    fun profileId(): String =
        AppState.profile.value?.id ?: Repository.profiles.firstOrNull()?.id.orEmpty()

    fun status(playId: String): OfflineDownloads.PlayDownloadStatus? =
        OfflineDownloads.statusForPlay(playId, profileId())

    /** Hotstar downloads carry a Hotstar poster URL (`imgcdn.kim/hs/...`). */
    fun isHotstar(meta: DownloadMeta?): Boolean =
        meta != null && meta.poster.startsWith(HsSite.IMG + "/")

    /**
     * Hotstar downloads for the active profile, flattened. Like the status
     * lookup, a row belongs to the profile stored in its meta (legacy blank
     * rows count as the first profile's). Reading the state map subscribes
     * the caller.
     */
    fun rows(): List<HsDownloadRow> {
        val owner = profileId()
        val firstProfile = Repository.profiles.firstOrNull()?.id
        return OfflineDownloads.downloads.values.mapNotNull { d ->
            val meta = DownloadMeta.from(d.request.data.toString(Charsets.UTF_8)) ?: return@mapNotNull null
            if (!isHotstar(meta) || meta.titleId.isBlank() || meta.playId.isBlank()) return@mapNotNull null
            val mine = meta.profileId == owner || (meta.profileId.isNullOrBlank() && owner == firstProfile)
            if (!mine) return@mapNotNull null
            val completed = d.state == Download.STATE_COMPLETED
            val paused = OfflineDownloads.isPaused(d)
            HsDownloadRow(
                requestId = d.request.id,
                titleId = meta.titleId,
                playId = meta.playId,
                title = meta.title,
                episode = meta.episode,
                episodeTitle = meta.episodeTitle,
                episodeMeta = meta.episodeMeta,
                poster = meta.poster,
                resolution = meta.resolution,
                percent = if (completed) 100 else d.percentDownloaded.toInt().coerceIn(0, 100),
                paused = paused,
                completed = completed,
                running = !completed && !paused,
                bytes = d.bytesDownloaded,
            )
        }
    }

    fun row(requestId: String): HsDownloadRow? = rows().firstOrNull { it.requestId == requestId }

    /**
     * Resolves the site playlist for [playId] and queues the HLS download in the
     * profile's quality. Call from the main thread; [onResult] lands on main.
     */
    suspend fun start(
        item: HsTitle,
        playId: String,
        episode: HsEpisode?,
        qualityIndex: Int,
        showTitle: String = "",
        runtime: String = "",
        onResult: (Result<String>) -> Unit,
    ) {
        val quality = qualities.getOrElse(qualityIndex) { qualities[0] }
        val resolved = withContext(Dispatchers.IO) {
            runCatching {
                val sources = HsSite.sources(playId)
                if (sources.isEmpty()) throw HsSite.SiteException("No stream for this title")
                val lowHd = sources.firstOrNull { it.label.equals("Low HD", ignoreCase = true) }
                when {
                    // SD with its own 480p source: take it, capped at 480p.
                    quality.sourceLabel == "Low HD" && lowHd != null -> lowHd to 480
                    // SD where the title lists no 480p source: Auto master, lowest cap it satisfies.
                    quality.sourceLabel == "Low HD" ->
                        (sources.firstOrNull { it.label.equals("Auto", ignoreCase = true) } ?: sources.first()) to 720
                    // HD / Auto: the master playlist; the selector picks the best variant up to the cap.
                    else -> {
                        val src = sources.firstOrNull { it.label.equals(quality.sourceLabel, ignoreCase = true) }
                            ?: sources.firstOrNull { it.label.contains(quality.sourceLabel, ignoreCase = true) }
                            ?: sources.first()
                        src to quality.height
                    }
                }
            }
        }
        val (source, heightCap) = resolved.getOrElse { e ->
            onResult(Result.failure(e))
            return
        }
        val meta = DownloadMeta(
            titleId = item.id,
            playId = playId,
            title = showTitle.ifBlank { item.title }.ifBlank { "Untitled" },
            episode = episode?.let { ep ->
                "S${ep.season} E${ep.number}".takeIf { ep.season > 0 && ep.number > 0 } ?: ""
            }.orEmpty(),
            poster = HsSite.hover(item.id),
            audio = "Default",
            subtitle = "Off",
            audioLanguage = "",
            textLanguage = "",
            resolution = quality.label,
            profileId = profileId(),
            episodeTitle = episode?.title.orEmpty(),
            episodeMeta = if (episode != null) {
                listOfNotNull(
                    episode.date.takeIf { it.isNotBlank() },
                    episode.minutes.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
            } else {
                runtime
            },
        )
        OfflineDownloads.enqueue(source.url, meta, "", "", heightCap) { r ->
            if (r.isSuccess) OfflineDownloads.refresh()
            onResult(r)
        }
    }

    fun pause(requestId: String) = OfflineDownloads.pause(requestId)

    fun resume(requestId: String) = OfflineDownloads.resume(requestId)

    fun cancel(requestId: String) = OfflineDownloads.delete(requestId)
}
