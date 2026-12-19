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

    /**
     * Percent floor preserved across pause -> resume. Media3 resets a resumed
     * request's percentDownloaded to 0 until the first segment lands and the
     * index writer persists the next 5 s tick; holding the old percent keeps
     * the ring at, say, 46% instead of flashing back to "Starting".
     */
    private val resumeFloor = HashMap<String, Float>()

    /** Percent to show for [download]: the persisted value, floored across resume. */
    fun displayPercent(download: Download): Float {
        val id = download.request.id
        val raw = download.percentDownloaded
        val floor = resumeFloor[id] ?: return raw
        if (raw >= floor || download.state == Download.STATE_COMPLETED || download.state == Download.STATE_FAILED) {
            resumeFloor.remove(id)
            return raw
        }
        return floor
    }

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            initialized = true
            appContext = context.applicationContext

            val db = StandaloneDatabaseProvider(appContext)
            cache = SimpleCache(File(appContext.filesDir, CACHE_DIR), NoOpCacheEvictor(), db)

            // OkHttp handles the segment fan-out: shared connection pool, keep-alive,
            // HTTP/2 where the CDN offers it, and a large per-host concurrency budget.
            // (Android's HttpURLConnection underneath DefaultHttpDataSource throttles
            // parallel segment fetches per host.)
            val http = okhttp3.OkHttpClient.Builder()
                .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .connectionPool(okhttp3.ConnectionPool(64, 5, java.util.concurrent.TimeUnit.MINUTES))
                .dispatcher(okhttp3.Dispatcher().apply { maxRequests = 64; maxRequestsPerHost = 32 })
                .build()
            val base = androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(http)
                .setDefaultRequestProperties(
                    mapOf(
                        "User-Agent" to NetMirrorSession.WEB_UA,
                        "Referer" to NetMirrorApi.REFERER,
                        "Origin" to "https://net52.cc",
                        "Accept-Encoding" to "identity",
                    ),
                )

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
                    put("Accept-Encoding", "identity")
                    if (!cookie.isNullOrBlank()) put("Cookie", cookie)
                }
                spec.withAdditionalHeaders(headers)
            }

            // Media3's SegmentDownloader fans every HLS segment out to the executor:
            // the old 2-thread pool was capping the whole app at two segment
            // connections at a time. 16 workers lets one title pull many segments
            // (and a season batch pull several episodes) in parallel.
            manager = DownloadManager(
                appContext,
                db,
                cache,
                upstream,
                Executors.newFixedThreadPool(16),
            )
            // Media3 defaults to 3 concurrent downloads; lift it so season batches
            // and multiple queued titles all run at once.
            manager.maxParallelDownloads = 10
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

    /**
     * Re-reads the persisted index and pushes only the fields the UIs bind to,
     * so state callbacks and the 500 ms progress poll don't churn Compose state
     * when nothing moved. Safe to call from the UI thread.
     */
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
        var changed = downloads.size != next.size
        if (!changed) {
            for ((id, d) in next) {
                val prev = downloads[id]
                if (prev == null || prev.state != d.state || prev.percentDownloaded != d.percentDownloaded ||
                    prev.bytesDownloaded != d.bytesDownloaded || prev.stopReason != d.stopReason ||
                    prev.failureReason != d.failureReason
                ) {
                    changed = true
                    break
                }
            }
        }
        if (changed) {
            downloads.clear()
            downloads.putAll(next)
        }
        syncKeepAlive()
    }

    @Volatile
    private var keepAlive = false

    /**
     * Runs the foreground dataSync service + partial wake lock only while a
     * download is actually active, so screen-off/Doze network throttling does
     * not drop segment speed to ~1 MB/s.
     */
    private fun syncKeepAlive() {
        val active = downloads.values.any {
            it.state == Download.STATE_DOWNLOADING || it.state == Download.STATE_QUEUED
        }
        if (active == keepAlive) return
        keepAlive = active
        runCatching {
            val i = android.content.Intent(appContext, DownloadKeepAliveService::class.java)
            if (active) androidx.core.content.ContextCompat.startForegroundService(appContext, i)
            else appContext.stopService(i)
        }
    }

    /**
     * Live progress poll. Media3 only refreshes DownloadManager.currentDownloads
     * on state changes; the index writer (InternalHandler.updateProgress) is what
     * persists percentDownloaded every 5 s, so the persisted index is the only
     * public source that moves between callbacks. Re-reading it here is what
     * makes the ring and "N% Done" tick. Cheap to call on a timer.
     */
    fun refreshLive() = refresh()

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
            val floor = displayPercent(d)
            if (floor > 0f) resumeFloor[d.request.id] = floor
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
        val floor = displayPercent(d)
        if (floor > 0f) resumeFloor[id] = floor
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
                compareBy<Download>({ it.state == Download.STATE_COMPLETED }, { displayPercent(it) }),
            )
            ?: return null
        val pct = displayPercent(d)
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
        resumeFloor.remove(id)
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
