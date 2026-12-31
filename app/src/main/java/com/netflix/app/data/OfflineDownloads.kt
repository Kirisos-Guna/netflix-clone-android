package com.netflix.app.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebView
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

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
    private const val TAG = "OfflineDownloads"
    private const val COOKIE_TTL_MS = 5 * 60 * 1000L

    @Volatile
    private var initialized = false

    private lateinit var appContext: Context

    lateinit var cache: SimpleCache
        private set

    lateinit var upstream: DataSource.Factory
        private set

    private lateinit var manager: DownloadManager

    /**
     * Cookie snapshot reused across HLS manifest/segment requests (one IPC
     * round-trip per segment would be ~2,500 reads for a feature). Re-read when
     * blank or older than COOKIE_TTL_MS so a cold start or rotated session
     * cookie never leaves the downloader sending requests without a Cookie.
     */
    @Volatile
    private var sessionCookie: String = ""
    @Volatile
    private var sessionCookieAt: Long = 0L
    @Volatile
    private var cookieStoreWarm: Boolean = false

    /**
     * Origin of the live site player host (the site rotates net52.cc -> net89.cc
     * -> net90.cc). The master playlist on that host answers 404 unless Referer
     * is that same host's origin, and the CDN playlists below it accept any
     * live site host — so a request to a netNN.cc host uses its own origin and
     * remembers it for the CDN requests that follow.
     */
    @Volatile
    private var liveSiteOrigin: String = ""

    private fun refererFor(url: String): String {
        val origin = NetMirrorApi.siteOriginOf(url)
        if (origin != null) {
            liveSiteOrigin = origin
            return origin
        }
        return liveSiteOrigin.ifBlank { NetMirrorApi.REFERER }
    }

    /**
     * CookieManager only exposes the persisted site cookies once a WebView
     * provider exists in the process (see NfHome.warmProvider). On a cold start
     * the download manager resumes before any screen has created a WebView, so
     * the first manifest/segment request left without Cookie → CDN 403 →
     * Media3 burned its 5 retries in ~10 s and marked the download FAILED.
     * Warm the provider once per process before a cookie is read.
     */
    private fun warmCookieStore() {
        if (cookieStoreWarm) return
        val create = Runnable {
            runCatching { WebView(appContext).destroy() }
            cookieStoreWarm = true
            val site = runCatching { CookieManager.getInstance().getCookie(NetMirrorSession.SITE_HOME) }.getOrNull()
            Log.i(TAG, "cookie store warmed (site cookie ${if (site.isNullOrBlank()) "missing" else "present"})")
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            create.run()
        } else {
            val done = CountDownLatch(1)
            Handler(Looper.getMainLooper()).post { create.run(); done.countDown() }
            runCatching { done.await(5, TimeUnit.SECONDS) }
        }
    }

    private fun readCookie(url: String?): String {
        val cm = runCatching { CookieManager.getInstance() }.getOrNull() ?: return ""
        val direct = url?.let { u -> runCatching { cm.getCookie(u) }.getOrNull() }.orEmpty()
        if (direct.isNotBlank()) return direct
        return runCatching { cm.getCookie(NetMirrorSession.SITE_HOME) }.getOrNull().orEmpty()
    }

    /** Cookie header for a CDN request: cached snapshot, refreshed when stale or blank. */
    private fun cookieFor(url: String?): String {
        val now = System.currentTimeMillis()
        val cached = sessionCookie
        if (cached.isNotBlank() && now - sessionCookieAt < COOKIE_TTL_MS) return cached
        var cookie = readCookie(url)
        if (cookie.isBlank()) {
            warmCookieStore()
            cookie = readCookie(url)
        }
        if (cookie.isNotBlank()) {
            sessionCookie = cookie
            sessionCookieAt = now
            return cookie
        }
        return cached
    }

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
            // Every header is resolved per request below: cookies and Referer
            // belong to the URL being fetched, not to the process.
            val base = androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(http)

            // Cookies belong to the URL being fetched, not the process: the
            // snapshot self-heals (warm provider + TTL re-read) instead of
            // freezing whatever was in memory when the process started. The
            // Referer follows the live player host (see refererFor).
            upstream = ResolvingDataSource.Factory(base) { spec ->
                val uri = spec.uri.toString()
                val cookie = cookieFor(uri)
                val referer = refererFor(uri)
                val headers = buildMap {
                    put("User-Agent", NetMirrorSession.WEB_UA)
                    put("Referer", referer)
                    put("Origin", referer.trimEnd('/'))
                    put("Accept-Encoding", "identity")
                    if (cookie.isNotBlank()) put("Cookie", cookie)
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
                ) {
                    if (download.state == Download.STATE_FAILED) {
                        Log.e(
                            TAG,
                            "download failed id=${download.request.id} " +
                                "bytes=${download.bytesDownloaded} stop=${download.stopReason}",
                            finalException,
                        )
                    }
                    refresh()
                }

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
        val i = android.content.Intent(appContext, DownloadKeepAliveService::class.java)
        if (active) {
            // Foreground dataSync service keeps the process alive and the CPU
            // awake while the app is backgrounded or swiped out of recents, so
            // the segment workers keep running. If the start is refused (app
            // in background on Android 12+) leave keepAlive false so the next
            // refresh retries once the app is in the foreground again.
            keepAlive = runCatching {
                androidx.core.content.ContextCompat.startForegroundService(appContext, i)
                true
            }.getOrDefault(false)
        } else {
            keepAlive = false
            runCatching { appContext.stopService(i) }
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
        // Seed the live site origin from the captured stream host so the first
        // request (and any resume after a restart) carries the right Referer.
        NetMirrorApi.siteOriginOf(url)?.let { liveSiteOrigin = it }
        // Prime the cookie snapshot once, before the downloader starts hitting
        // the manifest and segments from its own worker threads.
        runCatching { cookieFor(url) }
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
                    Log.i(TAG, "queued ${request.id} (${request.uri.toString().take(90)})")
                    manager.addDownload(request)
                    refresh()
                    onResult(Result.success(request.id))
                } catch (e: Exception) {
                    Log.e(TAG, "getDownloadRequest failed for $url", e)
                    onResult(Result.failure(e))
                } finally {
                    helper.release()
                }
            }

            override fun onPrepareError(helper: DownloadHelper, e: java.io.IOException) {
                Log.e(TAG, "manifest prepare failed for $url", e)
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
