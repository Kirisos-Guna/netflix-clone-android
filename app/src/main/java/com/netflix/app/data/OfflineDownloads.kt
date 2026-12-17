package com.netflix.app.data

import android.content.Context
import android.webkit.CookieManager
import androidx.annotation.OptIn
import androidx.compose.runtime.mutableStateMapOf
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadHelper
import androidx.media3.exoplayer.offline.DownloadManager
import java.io.File
import java.util.concurrent.Executors

/**
 * Offline downloads, backed by Media3's cache + download database.
 *
 * A download starts from the HLS URL the site player actually requested, so no
 * second authentication path is invented: the same cookies and Referer travel on
 * every manifest, key and segment request. DownloadHelper selects the chosen
 * audio language and subtitle language into DownloadRequest.streamKeys, which is
 * what makes the downloaded copy play in those languages offline.
 */
@OptIn(UnstableApi::class)
object OfflineDownloads {

    private const val CACHE_DIR = "downloads"

    @Volatile
    private var initialized = false

    private lateinit var appContext: Context

    lateinit var cache: SimpleCache
        private set

    lateinit var upstream: DataSource.Factory
        private set

    private lateinit var manager: DownloadManager

    /**
     * Cookie snapshot primed when a download is queued. Resolving the WebView
     * cookie on every HLS manifest/segment request costs a IPC round-trip per
     * segment (~2,500 requests for a feature), so reuse one snapshot instead.
     */
    @Volatile
    private var sessionCookie: String = ""

    /** Live Download records keyed by request id, for Compose. */
    val downloads = mutableStateMapOf<String, Download>()

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            initialized = true
            appContext = context.applicationContext

            val db = StandaloneDatabaseProvider(appContext)
            cache = SimpleCache(File(appContext.filesDir, CACHE_DIR), NoOpCacheEvictor(), db)

            val base = DefaultHttpDataSource.Factory()
                .setDefaultRequestProperties(
                    mapOf(
                        "User-Agent" to NetMirrorSession.WEB_UA,
                        "Referer" to NetMirrorApi.REFERER,
                        "Origin" to "https://net52.cc",
                    ),
                )
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(20_000)
                .setReadTimeoutMs(20_000)

            // Cookies belong to the URL being fetched, not the process, so resolve
            // them on every DataSpec instead of freezing one header at startup.
            upstream = ResolvingDataSource.Factory(base) { spec ->
                val cookie = sessionCookie.ifBlank {
                    CookieManager.getInstance().getCookie(spec.uri.toString())
                        ?: CookieManager.getInstance().getCookie(NetMirrorSession.SITE_HOME)
                }
                val headers = buildMap {
                    put("User-Agent", NetMirrorSession.WEB_UA)
                    put("Referer", NetMirrorApi.REFERER)
                    put("Origin", "https://net52.cc")
                    if (!cookie.isNullOrBlank()) put("Cookie", cookie)
                }
                spec.withAdditionalHeaders(headers)
            }

            manager = DownloadManager(
                appContext,
                db,
                cache,
                upstream,
                Executors.newFixedThreadPool(2),
            )
            // Media3's default requirements can include charging/idle; a download
            // tapped by the operator should begin now over whatever network exists.
            manager.requirements = androidx.media3.exoplayer.scheduler.Requirements(
                androidx.media3.exoplayer.scheduler.Requirements.NETWORK,
            )
            manager.resumeDownloads()
            manager.addListener(object : DownloadManager.Listener {
                override fun onInitialized(downloadManager: DownloadManager) = refresh()
                override fun onDownloadChanged(
                    downloadManager: DownloadManager,
                    download: Download,
                    finalException: Exception?,
                ) = refresh()

                override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) = refresh()
            })
            refresh()
        }
    }

    /** Re-reads the persisted index. Safe to call from the UI thread. */
    fun refresh() {
        if (!initialized) return
        val next = LinkedHashMap<String, Download>()
        runCatching {
            manager.downloadIndex.getDownloads().use { cursor ->
                while (cursor.moveToNext()) {
                    val download = cursor.download
                    next[download.request.id] = download
                }
            }
        }
        downloads.clear()
        downloads.putAll(next)
    }

    /**
     * Folds the manager's live in-memory rows (real-time percentDownloaded)
     * over the persisted index rows, so progress UIs tick smoothly between
     * state-change callbacks. Cheap to call on a timer.
     */
    @OptIn(UnstableApi::class)
    fun refreshLive() {
        if (!initialized) return
        runCatching {
            val live = manager.currentDownloads
            if (live.isEmpty()) return
            var changed = false
            val next = LinkedHashMap(downloads)
            live.forEach { d ->
                val prev = next[d.request.id]
                if (prev == null || prev.percentDownloaded != d.percentDownloaded || prev.state != d.state ||
                    prev.bytesDownloaded != d.bytesDownloaded || prev.stopReason != d.stopReason
                ) {
                    next[d.request.id] = d
                    changed = true
                }
            }
            if (changed) {
                downloads.clear()
                downloads.putAll(next)
            }
        }
    }

    fun get(id: String): Download? = downloads[id]

    fun cacheFactory(): CacheDataSource.Factory = CacheDataSource.Factory()
        .setCache(cache)
        .setUpstreamDataSourceFactory(upstream)

    /**
     * Prepares the manifest, applies the chosen track languages, and queues the
     * download. Callback runs on the main thread.
     */
    fun enqueue(
        url: String,
        meta: DownloadMeta,
        audioLanguage: String,
        textLanguage: String,
        videoHeight: Int = 720,
        onResult: (Result<String>) -> Unit,
    ) {
        if (!initialized) {
            onResult(Result.failure(IllegalStateException("Downloads are not initialized")))
            return
        }
        if (hasForPlay(meta.playId, meta.profileId)) {
            onResult(Result.failure(IllegalStateException("Already downloaded")))
            return
        }
        // Prime the cookie snapshot once, before the downloader starts hitting
        // the manifest and segments from its own worker threads.
        runCatching {
            val cookie = CookieManager.getInstance().getCookie(url)
                ?: CookieManager.getInstance().getCookie(NetMirrorSession.SITE_HOME)
            if (!cookie.isNullOrBlank()) sessionCookie = cookie
        }
        val item = MediaItem.Builder()
            .setUri(url)
            .setMimeType(MimeTypes.APPLICATION_M3U8)
            .build()
        // Exact height window: setting only maxVideoSize let ExoPlayer pick the
        // 720p AND 480p variants at once (half the bandwidth wasted; 931 MB for
        // a 2h21m movie). Min height == requested height forces one rendition.
        val exactWidth = when (videoHeight) {
            1080 -> 1920
            720 -> 1280
            480 -> 854
            else -> 0
        }
        val params = TrackSelectionParameters.Builder()
            // One rendition at the operator's chosen height, not every HLS variant.
            .apply {
                if (exactWidth > 0) {
                    setMinVideoSize(1, videoHeight)
                    setMaxVideoSize(exactWidth, videoHeight)
                } else {
                    setMaxVideoSize(1280, videoHeight)
                }
                setMaxVideoBitrate(
                    when (videoHeight) {
                        1080 -> 12_000_000
                        720 -> 2_500_000
                        480 -> 1_200_000
                        else -> 700_000
                    },
                )
                if (audioLanguage.isNotBlank()) setPreferredAudioLanguage(audioLanguage)
                if (textLanguage.isNotBlank()) {
                    setPreferredTextLanguage(textLanguage)
                } else {
                    setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                }
            }
            .build()
        val helper = DownloadHelper.forMediaItem(
            item,
            params,
            DefaultRenderersFactory(appContext),
            upstream,
        )
        helper.prepare(object : DownloadHelper.Callback {
            override fun onPrepared(helper: DownloadHelper, isMediaItemPrepared: Boolean) {
                try {
                    val request = helper.getDownloadRequest(meta.toJson().toByteArray(Charsets.UTF_8))
                    manager.addDownload(request)
                    refresh()
                    onResult(Result.success(request.id))
                } catch (e: Exception) {
                    onResult(Result.failure(e))
                } finally {
                    helper.release()
                }
            }

            override fun onPrepareError(helper: DownloadHelper, e: java.io.IOException) {
                helper.release()
                onResult(Result.failure(e))
            }
        })
    }

    /**
     * True when this play id already has a copy for the profile, in any state
     * (queued, running, paused or complete). Used to stop repeat taps from
     * queueing the same episode again.
     */
    @OptIn(UnstableApi::class)
    fun hasForPlay(playId: String, profileId: String?): Boolean {
        if (playId.isBlank()) return false
        val owner = profileId?.takeIf { it.isNotBlank() } ?: return downloads.values.any { d ->
            DownloadMeta.from(d.request.data.toString(Charsets.UTF_8))?.playId == playId
        }
        return downloads.values.any { d ->
            val meta = DownloadMeta.from(d.request.data.toString(Charsets.UTF_8)) ?: return@any false
            meta.playId == playId &&
                (meta.profileId == owner || (meta.profileId.isNullOrBlank() && owner == Repository.profiles.firstOrNull()?.id))
        }
    }

    /** Live state of the download for one play id, for detail-page badges. */
    data class PlayDownloadStatus(
        val id: String,
        val completed: Boolean,
        val queued: Boolean,
        val percent: Int,
        val paused: Boolean,
        val failed: Boolean = false,
    )

    /** Non-zero stop reason that marks a download paused by the operator. */
    const val PAUSE_REASON = 1000

    /** True when this download row is sitting paused by the operator. */
    fun isPaused(download: Download): Boolean = download.stopReason == PAUSE_REASON

    /** Pause every active/queued download for this profile (menu "Pause All"). */
    @OptIn(UnstableApi::class)
    fun pauseAll(profileId: String?) {
        if (!initialized) return
        val owner = profileId?.takeIf { it.isNotBlank() }
        downloads.values.toList().forEach { d ->
            val meta = DownloadMeta.from(d.request.data.toString(Charsets.UTF_8)) ?: return@forEach
            if (owner != null && !meta.profileId.isNullOrBlank() && meta.profileId != owner) return@forEach
            if (d.state == Download.STATE_DOWNLOADING || d.state == Download.STATE_QUEUED) {
                manager.setStopReason(d.request.id, PAUSE_REASON)
            }
        }
        refresh()
    }

    /** Resume every paused download for this profile (menu "Resume All"). */
    @OptIn(UnstableApi::class)
    fun resumeAll(profileId: String?) {
        if (!initialized) return
        val owner = profileId?.takeIf { it.isNotBlank() }
        downloads.values.toList().forEach { d ->
            val meta = DownloadMeta.from(d.request.data.toString(Charsets.UTF_8)) ?: return@forEach
            if (owner != null && !meta.profileId.isNullOrBlank() && meta.profileId != owner) return@forEach
            if (d.stopReason == PAUSE_REASON) manager.addDownload(d.request)
        }
        refresh()
    }

    @OptIn(UnstableApi::class)
    fun pause(id: String) {
        if (!initialized) return
        manager.setStopReason(id, PAUSE_REASON)
        refresh()
    }

    @OptIn(UnstableApi::class)
    fun resume(id: String) {
        if (!initialized) return
        val d = downloads[id] ?: return
        manager.addDownload(d.request)
        refresh()
    }

    @OptIn(UnstableApi::class)
    fun statusForPlay(playId: String, profileId: String?): PlayDownloadStatus? {
        if (playId.isBlank()) return null
        val owner = profileId?.takeIf { it.isNotBlank() }
        // A play id can be queued more than once by older builds; report the
        // most advanced copy so the badge matches the Downloads screen.
        val d = downloads.values
            .filter { dl ->
                val meta = DownloadMeta.from(dl.request.data.toString(Charsets.UTF_8)) ?: return@filter false
                meta.playId == playId &&
                    (owner == null || meta.profileId == owner || meta.profileId.isNullOrBlank())
            }
            .maxWithOrNull(
                compareBy<Download>({ it.state == Download.STATE_COMPLETED }, { it.percentDownloaded }),
            )
            ?: return null
        val pct = d.percentDownloaded
        val paused = d.stopReason == PAUSE_REASON
        return PlayDownloadStatus(
            id = d.request.id,
            completed = d.state == Download.STATE_COMPLETED,
            // "Waiting" means nothing is on disk yet. A resume of a partly
            // downloaded copy keeps its percentage instead of dropping back to
            // an indefinite label for a couple of seconds.
            queued = !paused && pct <= 0f,
            percent = pct.toInt().coerceIn(0, 100),
            paused = paused,
            failed = d.state == Download.STATE_FAILED,
        )
    }

    fun delete(id: String) {
        if (!initialized) return
        manager.removeDownload(id)
        refresh()
    }

    /** Removing a profile removes its offline copies from this device. */
    fun deleteForProfile(profileId: String) {
        if (!initialized) return
        refresh()
        val ids = downloads.values.filter { download ->
            DownloadMeta.from(download.request.data.toString(Charsets.UTF_8))?.profileId == profileId
        }.map { it.request.id }
        ids.forEach { manager.removeDownload(it) }
        refresh()
    }

    /** Offline playback source: same cache keys the downloader wrote. */
    fun mediaSource(request: androidx.media3.exoplayer.offline.DownloadRequest) =
        DownloadHelper.createMediaSource(request, cacheFactory())
}
