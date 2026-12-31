package com.netflix.app.hotstar.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.provider.Settings
import android.util.TypedValue
import android.webkit.CookieManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.netflix.app.data.DownloadMeta
import com.netflix.app.data.NetMirrorSession
import com.netflix.app.data.OfflineDownloads
import com.netflix.app.hotstar.data.ContinueStore
import com.netflix.app.hotstar.data.HsDownloads
import com.netflix.app.hotstar.data.HsEpisode
import com.netflix.app.hotstar.data.HsSite
import com.netflix.app.hotstar.data.HsRepo
import com.netflix.app.hotstar.data.HsTitle
import com.netflix.app.ui.components.AppIcons
import com.netflix.app.ui.components.NetMirrorSessionWarmup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val PlayerBg = Color(0xFF0B0B10)
private val PlayerDim = Color(0xFFAEB4C7)
private val SpeedValues = floatArrayOf(0.5f, 0.75f, 1f, 1.25f, 1.5f)
private val SpeedLabels = listOf("0.5x", "0.75x", "1x", "1.25x", "1.5x")

private data class Track(val i: Int, val name: String, val lang: String)

private class SitePlayerState {
    var position by mutableFloatStateOf(0f)
    var duration by mutableFloatStateOf(0f)
    var playing by mutableStateOf(false)
    var ready by mutableStateOf(false)
    var buffering by mutableStateOf(true)
    var audio by mutableStateOf<List<Track>>(emptyList())
    var text by mutableStateOf<List<Track>>(emptyList())
    var curAudio by mutableIntStateOf(-1)
    var curText by mutableIntStateOf(0)
}

/** HLS language code (ISO 639-1 or 639-2) / playlist label to the player's language row. */
private fun hsLangName(code: String): String {
    val key = code.trim().lowercase().substringBefore('-')
    return when (key) {
        "tam", "ta" -> "Tamil"
        "hin", "hi" -> "Hindi"
        "mal", "ml" -> "Malayalam"
        "tel", "te" -> "Telugu"
        "kan", "kn" -> "Kannada"
        "eng", "en" -> "English"
        "mar", "mr" -> "Marathi"
        "ben", "bn" -> "Bengali"
        "guj", "gu" -> "Gujarati"
        "pan", "pun", "pa" -> "Punjabi"
        "bho" -> "Bhojpuri"
        "urd", "ur" -> "Urdu"
        "ori", "ory", "or" -> "Odia"
        "asm", "as" -> "Assamese"
        "san", "sa" -> "Sanskrit"
        "ara", "ar" -> "Arabic"
        "spa", "es" -> "Spanish"
        "fra", "fre", "fr" -> "French"
        "deu", "ger", "de" -> "German"
        "jpn", "ja" -> "Japanese"
        "kor", "ko" -> "Korean"
        "zho", "chi", "zh" -> "Chinese"
        "" -> "Original"
        else -> code.trim().replaceFirstChar { it.uppercase() }
    }
}

private fun hsTrackName(format: Format): String {
    val label = format.label?.trim().orEmpty()
    if (label.isNotEmpty()) {
        val cleaned = cleanTrackName(label)
        // HLS audio group labels can be bare codes ("tam") or names ("Tamil").
        return if (cleaned.length <= 3) hsLangName(cleaned) else cleaned
    }
    return hsLangName(format.language.orEmpty())
}

/**
 * JioHotstar player: native ExoPlayer on the title's HLS master playlist
 * (`HsSite.sources`), with the app's own portrait / fullscreen Compose chrome.
 *
 * The previous build embedded the site's web player page in a WebView: on the
 * phone the page drew its own control bar on top of ours (two players) and the
 * <video> surface stayed black while the audio track played. Playing the HLS
 * stream directly keeps one player, renders video through a real SurfaceView
 * and leaves every control to the Compose chrome matched to the app.
 */
@OptIn(UnstableApi::class)
@Composable
fun HotstarPlayer(
    item: HsTitle,
    playId: String,
    episodes: List<HsEpisode> = emptyList(),
    startFromBeginning: Boolean = false,
    onPlayEpisode: (String) -> Unit = {},
    onPlayTitle: (HsTitle, String) -> Unit = { _, _ -> },
    onExit: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    offlineRequestId: String? = null,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val offline = offlineRequestId != null
    val offlineDownload = remember(offlineRequestId) {
        offlineRequestId?.let { id ->
            OfflineDownloads.get(id) ?: run {
                OfflineDownloads.refresh()
                OfflineDownloads.get(id)
            }
        }
    }
    val offlineMeta = remember(offlineDownload) {
        offlineDownload?.let { DownloadMeta.from(it.request.data.toString(Charsets.UTF_8)) }
    }
    val state = remember { SitePlayerState() }
    val scope = rememberCoroutineScope()
    // The in-player sheet's data: episodes for a series, plus the post.php
    // record (synopsis, genres, More Like This) for whatever is playing.
    var sheetEpisodes by remember(playId) { mutableStateOf(episodes) }
    var sheetShow by remember(item.id) { mutableStateOf(HsRepo.cached(item.id)) }
    LaunchedEffect(episodes) { if (episodes.isNotEmpty()) sheetEpisodes = episodes }
    LaunchedEffect(item.id) {
        if (offline) return@LaunchedEffect
        val loaded = HsRepo.detail(item.id)
        if (loaded != null) {
            sheetShow = loaded
            if (loaded.episodes.isNotEmpty()) sheetEpisodes = loaded.episodes
        }
    }
    var failure by remember(playId) { mutableStateOf<String?>(null) }
    // Re-run the stream resolve after a silent session refresh; warmedOnce keeps
    // the retry single-shot so a genuinely rate-limited network ends on a clear
    // message instead of looping.
    var resolveTick by remember(playId) { mutableIntStateOf(0) }
    var sessionWarmup by remember(playId) { mutableStateOf(false) }
    var warmedOnce by remember(playId) { mutableStateOf(false) }
    var controls by remember { mutableStateOf(true) }
    var settings by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    var quality by remember { mutableIntStateOf(0) }
    var speedIndex by remember { mutableIntStateOf(2) }
    // Double-tap ±10 s pulse shown on the tapped side (0 none, -1 back, +1 forward).
    var seekPulse by remember { mutableIntStateOf(0) }
    var seekPulseTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(seekPulseTick) {
        if (seekPulseTick > 0) {
            delay(650)
            seekPulse = 0
        }
    }

    // Brightness / volume: the same two edge sliders as the app. Brightness
    // starts from the system level; the volume slider is a transient overlay
    // that appears while the volume changes (swipe on the right half or the
    // hardware keys) and hides itself again.
    val audioManager = remember { context.getSystemService(AudioManager::class.java) }
    var brightness by remember {
        mutableFloatStateOf(
            runCatching {
                Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
            }.getOrDefault(0.5f),
        )
    }
    var volume by remember {
        mutableFloatStateOf(
            audioManager?.let { am ->
                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                if (max > 0) am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max else 0.5f
            } ?: 0.5f,
        )
    }
    var volumeShown by remember { mutableStateOf(false) }
    var brightnessShown by remember { mutableStateOf(false) }
    val applyBrightness: (Float) -> Unit = { f ->
        val v = f.coerceIn(0.02f, 1f)
        brightness = v
        activity?.window?.let { w ->
            val lp = w.attributes
            lp.screenBrightness = v
            w.attributes = lp
        }
        brightnessShown = true
    }
    val applyVolume: (Float) -> Unit = { f ->
        val v = f.coerceIn(0f, 1f)
        volume = v
        audioManager?.let { am ->
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, (v * max).roundToInt(), 0)
        }
        volumeShown = true
    }
    LaunchedEffect(volumeShown, volume) {
        if (volumeShown) {
            delay(1400)
            volumeShown = false
        }
    }
    LaunchedEffect(brightnessShown, brightness) {
        if (brightnessShown) {
            delay(1400)
            brightnessShown = false
        }
    }
    // Hardware volume keys: pick up the system volume change and flash the
    // slider, as the app does.
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                audioManager?.let { am ->
                    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    if (max > 0) {
                        volume = am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
                        volumeShown = true
                    }
                }
            }
        }
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        runCatching {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    // ------------------------------------------------------------- ExoPlayer
    // Stream the site's HLS master playlist natively: the same UA / Referer /
    // Origin / cookie headers the downloader uses on every manifest, key and
    // segment request.
    val exo = remember(playId, offlineRequestId) {
        if (offline) {
            // Offline playback: the downloaded copy sits in the shared Media3
            // cache; mediaSource(request) points every segment at cached keys,
            // so nothing touches the network.
            ExoPlayer.Builder(context).build()
        } else {
        val base = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(
                mapOf(
                    "User-Agent" to NetMirrorSession.WEB_UA,
                    "Referer" to "https://net89.cc/",
                    "Origin" to "https://net89.cc",
                ),
            )
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(25_000)
        val upstream = ResolvingDataSource.Factory(base) { spec ->
            val cookie = CookieManager.getInstance().getCookie(spec.uri.toString())
                ?: CookieManager.getInstance().getCookie(HsSite.ORIGIN)
                ?: CookieManager.getInstance().getCookie(NetMirrorSession.SITE_HOME)
            if (cookie.isNullOrBlank()) {
                spec
            } else {
                spec.withAdditionalHeaders(mapOf("Cookie" to cookie))
            }
        }
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(upstream))
            .build()
        }
    }

    DisposableEffect(exo) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                failure = "Couldn't play this video."
            }
        }
        exo.addListener(listener)
        onDispose {
            exo.removeListener(listener)
            exo.release()
        }
    }

    LaunchedEffect(playId, offlineRequestId, resolveTick) {
        failure = null
        state.position = 0f
        state.duration = 0f
        state.ready = false
        state.buffering = true
        state.playing = false
        state.audio = emptyList()
        state.text = emptyList()
        state.curAudio = -1
        state.curText = 0
        if (offline) {
            val d = offlineDownload
            if (d == null) {
                state.buffering = false
                failure = "This download is no longer on this device."
                return@LaunchedEffect
            }
            exo.setMediaSource(OfflineDownloads.mediaSource(d.request))
            val params = exo.trackSelectionParameters.buildUpon()
            val m = offlineMeta
            if (m != null && !m.subtitle.isNullOrBlank() && !m.subtitle.equals("Off", true)) {
                val lang = m.textLanguage.takeIf { it.isNotBlank() }
                if (lang != null) params.setPreferredTextLanguage(lang)
                else params.setSelectUndeterminedTextLanguage(true)
                params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            } else {
                params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            }
            exo.trackSelectionParameters = params.build()
            exo.prepare()
            exo.playWhenReady = true
            return@LaunchedEffect
        }
        try {
            val sources = withContext(Dispatchers.IO) { HsSite.sources(playId) }
            val master = sources.firstOrNull { it.label.equals("Auto", ignoreCase = true) } ?: sources.first()
            exo.setMediaItem(
                MediaItem.Builder()
                    .setUri(master.url)
                    .setMimeType(MimeTypes.APPLICATION_M3U8)
                    .build(),
            )
            exo.prepare()
            exo.playWhenReady = true
        } catch (e: Exception) {
            if (e is HsSite.SiteException && e.code == HsSite.CODE_ABUSE && !warmedOnce) {
                // NetMirror answered with its "STOP Abuse" placeholder because
                // the site session went stale (or the network was flagged):
                // refresh the visitor cookie in an invisible WebView and resolve
                // once more — the clip itself is never shown.
                warmedOnce = true
                state.buffering = false
                sessionWarmup = true
            } else {
                state.buffering = false
                failure = e.message?.takeIf { it.isNotBlank() } ?: "Couldn't start this video."
            }
        }
    }

    // Live state + track lists folded from the player. 200 ms keeps the seek
    // bar smooth without pushing a new Compose state every frame.
    val audioGroups = remember { mutableStateListOf<TrackGroup>() }
    val textGroups = remember { mutableStateListOf<TrackGroup>() }
    LaunchedEffect(exo) {
        while (true) {
            state.position = exo.currentPosition.coerceAtLeast(0L) / 1000f
            val dur = exo.duration
            if (dur > 0L) state.duration = dur / 1000f
            state.playing = exo.isPlaying
            state.buffering = exo.playbackState == Player.STATE_BUFFERING
            state.ready = state.duration > 0f || exo.playbackState == Player.STATE_READY
            val audio = ArrayList<Track>()
            val aGroups = ArrayList<TrackGroup>()
            var curA = -1
            val text = ArrayList<Track>()
            val tGroups = ArrayList<TrackGroup>()
            var curT = 0
            for (group in exo.currentTracks.groups) {
                if (group.length == 0) continue
                val f = group.getTrackFormat(0)
                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> {
                        val idx = audio.size
                        audio += Track(idx, hsTrackName(f), f.language.orEmpty())
                        aGroups += group.mediaTrackGroup
                        if (group.isSelected) curA = idx
                    }
                    C.TRACK_TYPE_TEXT -> {
                        tGroups += group.mediaTrackGroup
                        text += Track(tGroups.size, hsTrackName(f), f.language.orEmpty())
                        if (group.isSelected) curT = tGroups.size
                    }
                }
            }
            val textWithOff = ArrayList<Track>(text.size + 1)
            textWithOff += Track(0, "Off", "")
            textWithOff += text
            if (state.audio != audio) state.audio = audio
            if (state.text != textWithOff) state.text = textWithOff
            if (state.curAudio != curA) state.curAudio = curA
            if (state.curText != curT) state.curText = curT
            if (audioGroups != aGroups) {
                audioGroups.clear()
                audioGroups.addAll(aGroups)
            }
            if (textGroups != tGroups) {
                textGroups.clear()
                textGroups.addAll(tGroups)
            }
            delay(200)
        }
    }

    // Fullscreen rotates the activity to landscape and back, hiding the system
    // bars while fullscreen (the app's fullscreen player is immersive).
    DisposableEffect(fullscreen) {
        activity?.requestedOrientation = if (fullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        val window = activity?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        if (fullscreen) {
            bars?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            bars?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(controls, settings) {
        if (controls && !settings) {
            delay(3500)
            controls = false
        }
    }

    BackHandler {
        when {
            settings -> settings = false
            fullscreen -> fullscreen = false
            else -> onExit()
        }
    }

    val togglePlay: () -> Unit = {
        if (exo.isPlaying) {
            exo.pause()
        } else {
            if (exo.playbackState == Player.STATE_ENDED) exo.seekTo(0)
            exo.play()
        }
    }
    val scrub: (Float) -> Unit = { sec ->
        exo.seekTo((sec.coerceAtLeast(0f) * 1000f).toLong())
    }
    val applySpeed: (Int) -> Unit = { idx ->
        speedIndex = idx
        val value = SpeedValues[idx.coerceIn(0, SpeedValues.size - 1)]
        exo.setPlaybackSpeed(value)
    }
    val applyQuality: (Int) -> Unit = { idx ->
        quality = idx
        val b = exo.trackSelectionParameters.buildUpon()
            .clearVideoSizeConstraints()
            .setMaxVideoBitrate(Integer.MAX_VALUE)
        when (idx) {
            1 -> {
                b.setMaxVideoSize(1920, 1080)
                b.setMaxVideoBitrate(12_000_000)
            }
            2 -> {
                b.setMaxVideoSize(1280, 720)
                b.setMaxVideoBitrate(2_500_000)
            }
            3 -> {
                b.setMaxVideoSize(854, 480)
                b.setMaxVideoBitrate(1_200_000)
            }
        }
        exo.trackSelectionParameters = b.build()
    }
    val applyAudio: (Int) -> Unit = { idx ->
        val group = audioGroups.getOrNull(idx)
        if (group != null) {
            val params = exo.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .addOverride(TrackSelectionOverride(group, 0))
            exo.trackSelectionParameters = params.build()
            state.curAudio = idx
        }
    }
    val applyText: (Int) -> Unit = { idx ->
        val params = exo.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        if (idx <= 0) {
            params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            state.curText = 0
        } else {
            val group = textGroups.getOrNull(idx - 1)
            if (group != null) {
                params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .addOverride(TrackSelectionOverride(group, 0))
                state.curText = idx
            }
        }
        exo.trackSelectionParameters = params.build()
    }

    val currentEpisode = sheetEpisodes.firstOrNull { it.id == playId }
    // Tapping a "More Like This" card starts that title: series on their
    // newest episode, movies on their own id — the same rule the title page uses.
    val openRelated: (String) -> Unit = { rid ->
        scope.launch {
            val loaded = HsRepo.detail(rid)
            val pid = loaded?.takeIf { it.isSeries }?.episodes?.firstOrNull()?.id ?: rid
            onPlayTitle(HsTitle(rid, loaded?.title.orEmpty()), pid)
        }
    }

    // Download state for the sheet: the play id resolving ("Starting") and the
    // play id whose options sheet is open. Movie Download sits in the action
    // row, series episodes carry their own button — both start straight in the
    // default quality, as the app does, then open the Pause / Cancel / View All
    // (or Watch Now / Delete / View All) sheet on the next tap.
    var startingDl by remember { mutableStateOf<String?>(null) }
    var dlOptions by remember { mutableStateOf<Triple<String, String, HsEpisode?>?>(null) }
    fun beginDownload(playId: String, episode: HsEpisode?) {
        if (startingDl != null || HsDownloads.status(playId) != null) return
        startingDl = playId
        scope.launch {
            HsDownloads.start(
                item = item,
                playId = playId,
                episode = episode,
                qualityIndex = HsDownloads.defaultQuality(context),
                showTitle = sheetShow?.title?.takeIf { it.isNotBlank() } ?: item.title,
                runtime = sheetShow?.runtime.orEmpty(),
            ) { res ->
                startingDl = null
                res.onFailure {
                    Toast.makeText(context, it.message ?: "Couldn't start the download", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // ------------------------------------------------------- continue watching
    // Pick up where the title was left off: once the player reports a duration,
    // seek to the stored position (ignoring the first/last few seconds).
    val resumeAt = remember(playId, startFromBeginning) {
        if (startFromBeginning) 0f else ContinueStore.resumeFor(playId)
    }
    var resumed by remember(playId) { mutableStateOf(false) }
    LaunchedEffect(state.ready, state.duration) {
        if (resumed || state.duration <= 0f) return@LaunchedEffect
        resumed = true
        if (resumeAt > 5f && resumeAt < state.duration - 15f) scrub(resumeAt)
    }

    // Keep the entry fresh while playing and write it on the way out.
    val saveProgress: () -> Unit = {
        val dur = state.duration
        if (dur > 0f) {
            val ep = sheetEpisodes.firstOrNull { it.id == playId }
            val tag = if (ep == null) Regex("S(\\d+)\\s*E(\\d+)").find(offlineMeta?.episode.orEmpty()) else null
            ContinueStore.record(
                itemId = item.id,
                title = sheetShow?.title?.takeIf { it.isNotBlank() } ?: item.title,
                playId = playId,
                season = ep?.season ?: tag?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0,
                episode = ep?.number ?: tag?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0,
                date = ep?.date.orEmpty(),
                position = state.position,
                duration = dur,
            )
        }
    }
    val saveLatest by rememberUpdatedState(saveProgress)
    LaunchedEffect(playId) {
        while (true) {
            delay(4000)
            saveLatest()
        }
    }
    DisposableEffect(playId) {
        onDispose { saveLatest() }
    }

    val videoModifier = if (fullscreen) {
        Modifier.fillMaxSize()
    } else {
        Modifier.fillMaxWidth().statusBarsPadding().aspectRatio(16f / 9f)
    }

    Box(Modifier.fillMaxSize().background(PlayerBg)) {
        if (sessionWarmup) {
            NetMirrorSessionWarmup {
                sessionWarmup = false
                warmedOnce = true
                state.buffering = true
                resolveTick++
            }
        }
        Column(Modifier.fillMaxSize()) {
            // ---------------------------------------------------------- video
            // One PlayerView slot for the whole session: portrait <-> fullscreen
            // only changes its bounds, the surface is never re-created.
            Box(videoModifier.background(Color.Black)) {
                if (!fullscreen) {
                    AsyncImage(
                        model = item.wide(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        alpha = 0.35f,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                            subtitleView?.setApplyEmbeddedStyles(false)
                            subtitleView?.setApplyEmbeddedFontSizes(false)
                            subtitleView?.setStyle(
                                CaptionStyleCompat(
                                    android.graphics.Color.WHITE,
                                    android.graphics.Color.TRANSPARENT,
                                    android.graphics.Color.TRANSPARENT,
                                    CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                    android.graphics.Color.BLACK,
                                    null,
                                ),
                            )
                            subtitleView?.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                            player = exo
                        }
                    },
                    update = { view ->
                        view.player = exo
                    },
                )
                Box(
                    Modifier.fillMaxSize()
                        .pointerInput(fullscreen) {
                            if (!fullscreen) return@pointerInput
                            // Swipe up/down on the left half for brightness, right
                            // half for volume — the app's fullscreen gesture.
                            detectVerticalDragGestures { change, dragAmount ->
                                change.consume()
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val delta = -dragAmount / h * 1.4f
                                if (change.position.x > w * 0.5f) {
                                    applyVolume(volume + delta)
                                } else {
                                    applyBrightness(brightness + delta)
                                }
                            }
                        }
                        .pointerInput(fullscreen) {
                            detectTapGestures(
                                onTap = { controls = !controls },
                                onDoubleTap = { off ->
                                    // Double tap left half = -10 s, right half = +10 s,
                                    // the original player's seek gesture.
                                    val forward = off.x >= size.width / 2f
                                    if (state.duration > 0f) {
                                        scrub((state.position + if (forward) 10f else -10f).coerceIn(0f, state.duration))
                                    }
                                    seekPulse = if (forward) 1 else -1
                                    seekPulseTick++
                                },
                            )
                        },
                )
                if (seekPulse != 0) {
                    Box(
                        Modifier.align(if (seekPulse < 0) Alignment.CenterStart else Alignment.CenterEnd)
                            .padding(horizontal = if (fullscreen) 110.dp else 26.dp)
                            .size(64.dp).clip(CircleShape).background(Color(0x66000000)),
                        contentAlignment = Alignment.Center,
                    ) {
                        SkipChevrons(left = seekPulse < 0, modifier = Modifier.size(36.dp), onClick = {})
                    }
                }
                if (state.buffering && failure == null) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.align(Alignment.Center).size(34.dp),
                    )
                }
                failure?.let { msg ->
                    Text(
                        msg,
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.align(Alignment.Center)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x99000000))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
                if (fullscreen) {
                    if (controls && !settings) {
                        FullscreenChrome(
                            item = item,
                            playing = state.playing,
                            onTogglePlay = togglePlay,
                            position = state.position,
                            duration = state.duration,
                            onScrub = scrub,
                            onOpenSettings = { settings = true },
                            onExitFullscreen = { fullscreen = false },
                            onBack = onExit,
                            speedIndex = speedIndex,
                        )
                    }
                    if (!settings) {
                        // Brightness / volume overlays: brightness rides with the
                        // chrome (or a left-half swipe); volume flashes up on any
                        // volume change, even while controls are hidden.
                        if (controls || brightnessShown) {
                            Column(
                                Modifier.align(Alignment.CenterStart).offset(y = (-22).dp)
                                    .padding(start = 66.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    Icons.Outlined.LightMode,
                                    "Brightness",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.height(5.dp))
                                Canvas(
                                    Modifier.width(16.dp).height(90.dp)
                                        .pointerInput(Unit) {
                                            detectTapGestures { off ->
                                                applyBrightness(1f - off.y / size.height)
                                            }
                                        }
                                        .pointerInput(Unit) {
                                            detectVerticalDragGestures { change, _ ->
                                                change.consume()
                                                applyBrightness(1f - change.position.y / size.height)
                                            }
                                        },
                                ) {
                                    val x = size.width / 2f
                                    val stroke = 2.dp.toPx()
                                    val cap = stroke / 2f
                                    val frac = brightness.coerceIn(0f, 1f)
                                    drawLine(
                                        Color(0x33FFFFFF),
                                        Offset(x, cap), Offset(x, size.height - cap),
                                        stroke, StrokeCap.Round,
                                    )
                                    val top = (size.height * (1f - frac)).coerceIn(cap, size.height - cap)
                                    drawLine(Color.White, Offset(x, top), Offset(x, size.height - cap), stroke, StrokeCap.Round)
                                }
                            }
                        }
                        if (volumeShown) {
                            Column(
                                Modifier.align(Alignment.CenterEnd).offset(y = (-22).dp)
                                    .padding(end = 66.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    Icons.Outlined.VolumeUp,
                                    "Volume",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.height(5.dp))
                                Canvas(Modifier.width(16.dp).height(90.dp)) {
                                    val x = size.width / 2f
                                    val stroke = 2.dp.toPx()
                                    val cap = stroke / 2f
                                    val frac = volume.coerceIn(0f, 1f)
                                    drawLine(
                                        Color(0x33FFFFFF),
                                        Offset(x, cap), Offset(x, size.height - cap),
                                        stroke, StrokeCap.Round,
                                    )
                                    val top = (size.height * (1f - frac)).coerceIn(cap, size.height - cap)
                                    drawLine(Color.White, Offset(x, top), Offset(x, size.height - cap), stroke, StrokeCap.Round)
                                }
                            }
                        }
                    }
                } else {
                    if (controls && !settings) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                AppIcons.Back,
                                "Back",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp).clip(CircleShape)
                                    .clickable(onClick = onExit).padding(2.dp),
                            )
                            Spacer(Modifier.weight(1f))
                            HotstarCastGlyph(Modifier.size(width = 20.dp, height = 18.dp))
                            Spacer(Modifier.width(22.dp))
                            Icon(
                                Icons.Outlined.Settings,
                                "Player Settings",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp).clickable { settings = true },
                            )
                            Spacer(Modifier.width(22.dp))
                            FullscreenIcon(Modifier.size(20.dp).clickable { fullscreen = true })
                        }

                        Row(
                            Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SkipChevrons(left = true, modifier = Modifier.size(40.dp)) {
                                scrub((state.position - 10f).coerceAtLeast(0f))
                            }
                            Spacer(Modifier.width(56.dp))
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).clickable { togglePlay() },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (state.playing) PauseGlyph(Modifier.size(38.dp)) else PlayGlyph(Modifier.size(38.dp))
                            }
                            Spacer(Modifier.width(56.dp))
                            SkipChevrons(left = false, modifier = Modifier.size(40.dp)) {
                                scrub((state.position + 10f).coerceAtMost(if (state.duration > 0f) state.duration else state.position + 10f))
                            }
                        }

                        Text(
                            formatTime(if (state.duration > 0f) state.duration else state.position),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
                        )
                    }

                    // Scrub bar: tap or drag anywhere on it to seek.
                    ScrubBar(
                        fraction = if (state.duration > 0f) (state.position / state.duration).coerceIn(0f, 1f) else 0f,
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                        height = 30.dp,
                        onSeek = { f -> if (state.duration > 0f) scrub(f * state.duration) },
                    )
                }
            }

            // ------------------------------------------------------ more sheet
            // Stays up while the video plays: only the controls over the video
            // fade out, the info + episode list under it never leaves the screen.
            if (!fullscreen) {
                val info = sheetShow
                val sheetTitle = if (offline) {
                    offlineMeta?.title?.takeIf { it.isNotBlank() } ?: item.title.ifBlank { "Downloaded" }
                } else {
                    info?.title?.takeIf { it.isNotBlank() } ?: item.title
                }
                val sheetMeta = if (offline) {
                    val om = offlineMeta
                    listOfNotNull(
                        om?.episode?.takeIf { it.isNotBlank() },
                        om?.resolution?.takeIf { it.isNotBlank() }?.let { "Downloaded · $it" },
                        om?.audio?.takeIf { it.isNotBlank() && it != "Default" },
                    ).joinToString(" · ").ifBlank { "Downloaded" }
                } else info?.let { s ->
                    listOfNotNull(
                        s.year.takeIf { it > 0 }?.toString(),
                        s.ua.takeIf { it.isNotBlank() },
                        s.runtime.takeIf { it.isNotBlank() },
                        when {
                            s.languages.size > 1 -> "${s.languages.size} Languages"
                            s.languages.isNotEmpty() -> nativeLanguage(s.languages.first())
                            else -> null
                        },
                    ).joinToString(" · ")
                }.orEmpty().ifBlank { currentEpisode?.meta ?: item.meta.ifBlank { "Episode 1" } }
                val related = if (offline) emptyList() else info?.suggest.orEmpty()
                Column(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        .background(Color(0xFF15171C))
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                ) {
                    Spacer(Modifier.height(14.dp))
                    Text(sheetTitle, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(sheetMeta, color = PlayerDim, fontSize = 14.sp)
                    // Title actions, same row as the title page: movies carry
                    // Download, series only Watchlist / Share / Rate (episode
                    // rows in the sheet keep their own download buttons).
                    val isSeriesSheet = if (offline) false else sheetShow?.isSeries ?: sheetEpisodes.isNotEmpty()
                    TitleActions(
                        id = item.id,
                        coming = { Toast.makeText(context, "Coming soon.", Toast.LENGTH_SHORT).show() },
                        modifier = Modifier.padding(top = 2.dp, bottom = 0.dp),
                        downloadFirst = true,
                        showDownload = if (offline) false else !isSeriesSheet,
                        downloadSlot = if (!offline && !isSeriesSheet) {
                            { m ->
                                HsDownloadAction(
                                    playId = item.id,
                                    starting = startingDl == item.id,
                                    onClick = {
                                        if (startingDl != item.id) {
                                            if (HsDownloads.status(item.id) == null) {
                                                beginDownload(item.id, null)
                                            } else {
                                                dlOptions = Triple(item.id, sheetTitle, null)
                                            }
                                        }
                                    },
                                    modifier = m,
                                )
                            }
                        } else {
                            null
                        },
                    )
                    val synopsis = info?.desc.orEmpty()
                    if (synopsis.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            synopsis,
                            color = Color(0xFFC6CBD6),
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                        )
                    }
                    val genres = info?.genres.orEmpty()
                    if (genres.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            genres.forEachIndexed { i, g ->
                                if (i > 0) Text("  |  ", color = Color(0xFF6E7383), fontSize = 13.sp)
                                Text(g, color = Color(0xFFDDE1EA), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    if (sheetEpisodes.isNotEmpty()) {
                        Spacer(Modifier.height(18.dp))
                        Text("Episodes", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            sheetEpisodes.firstOrNull()?.let { "Season ${it.season}" } ?: "Season 1",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.width(64.dp).height(2.dp).background(Color.White))
                        Spacer(Modifier.height(6.dp))
                        Column(Modifier.fillMaxWidth()) {
                            sheetEpisodes.forEach { ep ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clickable { onPlayEpisode(ep.id) }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(Modifier.width(92.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(6.dp))) {
                                        AsyncImage(
                                            model = HsSite.episode(ep.id),
                                            contentDescription = ep.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        Icon(
                                            AppIcons.Play,
                                            null,
                                            tint = Color.White,
                                            modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).size(14.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            ep.title,
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 2,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(ep.meta, color = PlayerDim, fontSize = 11.sp)
                                    }
                                    HsEpisodeDownload(
                                        playId = ep.id,
                                        starting = startingDl == ep.id,
                                        onClick = {
                                            val st = HsDownloads.status(ep.id)
                                            when {
                                                startingDl == ep.id -> {}
                                                st == null -> beginDownload(ep.id, ep)
                                                else -> dlOptions = Triple(ep.id, ep.title, ep)
                                            }
                                        },
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                Modifier.fillMaxWidth().padding(bottom = 26.dp),
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Row(
                                    Modifier.height(40.dp).clip(CircleShape)
                                        .background(Color(0xFF24262D))
                                        .padding(horizontal = 18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Filled.KeyboardArrowUp,
                                        null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("View More", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                    // A movie has no episode list; this rail is what fills the
                    // sheet under the title, and it also trails a series' episodes.
                    if (related.isNotEmpty()) {
                        Spacer(Modifier.height(if (sheetEpisodes.isNotEmpty()) 10.dp else 22.dp))
                        Text("More Like This", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(related, key = { it }) { rid ->
                                Box(
                                    Modifier.width(110.dp).aspectRatio(0.72f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF1B1E25))
                                        .clickable { openRelated(rid) },
                                ) {
                                    AsyncImage(
                                        model = HsTitle(rid, "").poster(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(28.dp))
                    }
                }
            }
        }

        if (settings) {
            if (fullscreen) {
                // The app's fullscreen settings page: one translucent scrim over
                // the live video (video stays visible at the app's level — no
                // extra dimming layer under the panel), tabs across the top,
                // content laid out underneath.
                FullscreenSettingsPanel(
                    modifier = Modifier.fillMaxSize(),
                    onClose = { settings = false },
                    quality = quality,
                    onQuality = applyQuality,
                    speedIndex = speedIndex,
                    onSpeed = applySpeed,
                    audio = state.audio,
                    text = state.text,
                    curAudio = state.curAudio,
                    curText = state.curText,
                    onAudio = applyAudio,
                    onText = applyText,
                )
            } else {
                Box(
                    Modifier.fillMaxSize().background(Color(0x99000000)).clickable { settings = false },
                )
                SettingsSheet(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    quality = quality,
                    onQuality = applyQuality,
                    speedIndex = speedIndex,
                    onSpeed = applySpeed,
                    audio = state.audio,
                    text = state.text,
                    curAudio = state.curAudio,
                    curText = state.curText,
                    onAudio = applyAudio,
                    onText = applyText,
                    onClose = { settings = false },
                )
            }
        }
    }

    // Download options sheet (Pause/Resume or Watch Now · Delete · View All).
    dlOptions?.let { (pid, t, ep) ->
        HsDownloadOptionsSheet(
            title = t,
            playId = pid,
            onDismiss = { dlOptions = null },
            onWatchNow = { if (ep != null) onPlayEpisode(ep.id) else togglePlay() },
            onViewAll = {
                dlOptions = null
                onOpenDownloads()
            },
        )
    }
}

/**
 * Seek bar: plain track + blue played part + white knob, no chapter ticks.
 * Tap or drag anywhere along it; the knob follows the finger while dragging
 * and the seek lands on release.
 */
@Composable
private fun ScrubBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    height: Dp = 30.dp,
    onSeek: (Float) -> Unit,
) {
    var drag by remember { mutableStateOf<Float?>(null) }
    // The gesture lambdas are built once with pointerInput(Unit); route the
    // seek through rememberUpdatedState so a fresh duration is always used.
    val seek by rememberUpdatedState(onSeek)
    val shown = (drag ?: fraction).coerceIn(0f, 1f)
    Canvas(
        modifier
            .height(height)
            .pointerInput(Unit) {
                detectTapGestures { off ->
                    if (size.width > 0) seek((off.x / size.width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { off ->
                        drag = if (size.width > 0) (off.x / size.width).coerceIn(0f, 1f) else 0f
                    },
                    onDragEnd = {
                        drag?.let(seek)
                        drag = null
                    },
                    onDragCancel = { drag = null },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        if (size.width > 0) drag = (change.position.x / size.width).coerceIn(0f, 1f)
                    },
                )
            },
    ) {
        val y = size.height / 2f
        drawLine(Color(0x66FFFFFF), Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
        drawLine(Color(0xFF2F8BFF), Offset(0f, y), Offset(size.width * shown, y), 2.5.dp.toPx())
        drawCircle(Color.White, 7.dp.toPx(), Offset(size.width * shown, y))
    }
}

@Composable
private fun SettingsSheet(
    modifier: Modifier = Modifier,
    quality: Int,
    onQuality: (Int) -> Unit,
    speedIndex: Int,
    onSpeed: (Int) -> Unit,
    audio: List<Track>,
    text: List<Track>,
    curAudio: Int,
    curText: Int,
    onAudio: (Int) -> Unit,
    onText: (Int) -> Unit,
    onClose: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Quality", "Audio Language", "Subtitles", "Speed")
    val qualityOptions = listOf(
        "Auto" to "Recommended for best experience",
        "Full HD" to "Up to 1080p",
        "HD" to "Up to 720p",
        "Data Saver" to "",
    )
    val audioOptions: List<Pair<String, String>> = if (audio.isNotEmpty()) {
        // Names only — the JW language codes (tam, hin, …) are not shown.
        audio.map { it.name to "" }
    } else listOf("Original" to "")
    val textOptions: List<Pair<String, String>> = if (text.isNotEmpty()) {
        text.map { it.name to "" }
    } else listOf("Off" to "", "English" to "")
    val speedOptions = SpeedLabels.mapIndexed { i, label -> label to if (i == 2) "Normal" else "" }

    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(Color(0xFF14161C)).navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Settings", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text(
                "Report an Issue",
                color = Color(0xFFC3C8D4),
                fontSize = 14.sp,
                modifier = Modifier.clickable(onClick = onClose),
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            tabs.forEachIndexed { i, label ->
                Column(Modifier.clickable { tab = i }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        label,
                        color = if (i == tab) Color.White else Color(0xFF9AA3B5),
                        fontSize = 14.sp,
                        fontWeight = if (i == tab) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier.width(60.dp).height(2.dp)
                            .background(if (i == tab) Color.White else Color.Transparent),
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        val options: List<Pair<String, String>> = when (tab) {
            0 -> qualityOptions
            1 -> audioOptions
            2 -> textOptions
            else -> speedOptions
        }
        val selected = when (tab) {
            0 -> quality
            1 -> if (audio.isEmpty()) 0 else curAudio
            2 -> if (text.isEmpty()) 0 else curText
            else -> speedIndex
        }
        options.forEachIndexed { i, (title, desc) ->
            Row(
                Modifier.fillMaxWidth().clickable {
                    when (tab) {
                        0 -> onQuality(i)
                        1 -> onAudio(i)
                        2 -> onText(i)
                        3 -> onSpeed(i)
                    }
                }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(24.dp)) {
                    if (i == selected) CheckGlyph()
                }
                Text(
                    title,
                    color = if (i == selected) Color.White else Color(0xFFB9C0CE),
                    fontSize = 16.sp,
                    fontWeight = if (i == selected) FontWeight.Medium else FontWeight.Normal,
                )
                if (desc.isNotBlank()) {
                    Spacer(Modifier.width(12.dp))
                    Text(desc, color = Color(0xFF9AA3B5), fontSize = 14.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

/** Language name in its own script for the sheet's meta line (e.g. Tamil → தமிழ்). */
private fun nativeLanguage(name: String): String = when (name.trim().lowercase()) {
    "hindi" -> "हिन्दी"
    "tamil" -> "தமிழ்"
    "telugu" -> "తెలుగు"
    "malayalam" -> "മലയാളം"
    "kannada" -> "ಕನ್ನಡ"
    "marathi" -> "मराठी"
    "bengali" -> "বাংলা"
    "gujarati" -> "ગુજરાતી"
    "punjabi" -> "ਪੰਜਾਬੀ"
    "bhojpuri" -> "भोजपुरी"
    "english" -> "English"
    else -> name
}

// ------------------------------------------------------------ fullscreen player

@Composable
private fun BoxScope.FullscreenChrome(
    item: HsTitle,
    playing: Boolean,
    onTogglePlay: () -> Unit,
    position: Float,
    duration: Float,
    onScrub: (Float) -> Unit,
    onOpenSettings: () -> Unit,
    onExitFullscreen: () -> Unit,
    onBack: () -> Unit,
    speedIndex: Int,
) {
        Row(
            Modifier.align(Alignment.TopStart).padding(horizontal = 18.dp, vertical = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                AppIcons.Back,
                "Back",
                tint = Color.White,
                modifier = Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onBack).padding(2.dp),
            )
            Spacer(Modifier.width(14.dp))
            Text(item.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(
            Modifier.align(Alignment.TopEnd).padding(horizontal = 18.dp, vertical = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            HotstarCastGlyph(Modifier.size(width = 18.dp, height = 16.2.dp))
            Icon(Icons.Outlined.Lock, "Lock", tint = Color.White, modifier = Modifier.size(24.dp))
            Icon(
                Icons.Outlined.Settings,
                "Settings",
                tint = Color.White,
                modifier = Modifier.size(24.dp).clickable(onClick = onOpenSettings),
            )
            FullscreenIcon(Modifier.size(18.dp).clickable(onClick = onExitFullscreen))
        }
        Row(
            Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkipChevrons(left = true, modifier = Modifier.size(48.dp)) {
                onScrub((position - 10f).coerceAtLeast(0f))
            }
            Spacer(Modifier.width(56.dp))
            Box(
                Modifier.size(64.dp).clip(CircleShape).clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center,
            ) {
                if (playing) PauseGlyph(Modifier.size(44.dp)) else PlayGlyph(Modifier.size(44.dp))
            }
            Spacer(Modifier.width(56.dp))
            SkipChevrons(left = false, modifier = Modifier.size(48.dp)) {
                onScrub((position + 10f).coerceAtMost(if (duration > 0f) duration else position + 10f))
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 26.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScrubBar(
                    fraction = if (duration > 0f) (position / duration).coerceIn(0f, 1f) else 0f,
                    modifier = Modifier.weight(1f),
                    height = 30.dp,
                    onSeek = { f -> if (duration > 0f) onScrub(f * duration) },
                )
                Spacer(Modifier.width(16.dp))
                Text(formatTime(if (duration > 0f) duration else position), color = Color.White, fontSize = 14.sp)
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                Icon(Icons.Filled.Speed, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Speed", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(8.dp))
                Text(SpeedLabels[speedIndex.coerceIn(0, SpeedLabels.size - 1)], color = Color(0xFFB9BCC4), fontSize = 14.sp)
                Spacer(Modifier.width(28.dp))
                Icon(Icons.Outlined.FavoriteBorder, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Rate", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
        }
    
}

// ------------------------------------------------- fullscreen player settings

/**
 * The app's landscape settings page: full-screen dark panel under the video,
 * header with the three tabs on the left (white bold + underline on the active
 * one) and "Report an Issue" + close on the right, hairline under the header,
 * then the selected tab's content on black — the same layout as the original
 * JioHotstar fullscreen player.
 */
@Composable
private fun FullscreenSettingsPanel(
    modifier: Modifier = Modifier,
    onClose: () -> Unit,
    quality: Int,
    onQuality: (Int) -> Unit,
    speedIndex: Int,
    onSpeed: (Int) -> Unit,
    audio: List<Track>,
    text: List<Track>,
    curAudio: Int,
    curText: Int,
    onAudio: (Int) -> Unit,
    onText: (Int) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Quality", "Audio & Subtitles", "Playback Speed")
    val grey = Color(0xFF999999)
    val ink = Color(0xFFE1E6F0)

    // Same scrim level as the original app's fullscreen settings: a single
    // 90% black veil over the video (frame behind stays just visible — the
    // original's measured level is ~10% video luminance).
    Column(modifier.background(Color(0xE6000000))) {
        // ------------------------------------------------------------- header
        Box(Modifier.fillMaxWidth().height(61.dp)) {
            Box(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 50.dp)
                    .height(1.5.dp).background(Color(0xFF141414)),
            )
            Row(
                Modifier.matchParentSize().padding(start = 50.dp, end = 40.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Spacer(Modifier.width(52.dp))
                tabs.forEachIndexed { i, label ->
                    // width(IntrinsicSize.Max): the column is exactly as wide as
                    // its full label, so the underline (fillMaxWidth) matches the
                    // text instead of stretching across the rest of the row.
                    Column(
                        Modifier.width(IntrinsicSize.Max).fillMaxHeight().clickable { tab = i },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(Modifier.weight(1f))
                        Text(
                            label,
                            color = if (tab == i) ink else Color(0xFF95989E),
                            fontSize = 15.sp,
                            fontWeight = if (tab == i) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Spacer(Modifier.height(10.dp))
                        Box(
                            Modifier.fillMaxWidth().height(1.5.dp)
                                .background(if (tab == i) ink else Color.Transparent),
                        )
                    }
                    Spacer(Modifier.width(24.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "Report an Issue",
                    color = Color(0xFF95989E),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 16.dp).clickable(onClick = onClose),
                )
                Spacer(Modifier.width(18.dp))
                Box(
                    Modifier.size(48.dp).clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.Close, "Close", tint = ink, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(40.dp))
            }
        }

        // ------------------------------------------------------------ content
        when (tab) {
            0 -> {
                val opts = listOf(
                    "Auto" to "Recommended for best experience",
                    "Full HD" to "Up to 1080p",
                    "HD" to "Up to 720p",
                    "Data Saver" to "",
                )
                Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    opts.forEachIndexed { i, (label, desc) ->
                        FullscreenOptionRow(
                            selected = i == quality,
                            label = label,
                            desc = desc,
                            startPad = 50.dp,
                            onClick = { onQuality(i) },
                        )
                    }
                }
            }
            1 -> {
                // JW names carry the site's "1. " prefix; the app's rows show the
                // plain language, the current (original) track first with its
                // "Original" sub-line, then the rest in stream order.
                val audioRows: List<Triple<Int, String, Boolean>> = if (audio.isNotEmpty()) {
                    audio.mapIndexed { i, tr ->
                        Triple(i, cleanTrackName(tr.name), i == curAudio)
                    }.sortedBy { if (it.third) 0 else 1 }
                } else {
                    listOf("Tamil", "Hindi", "Malayalam", "Telugu", "Kannada")
                        .mapIndexed { i, n -> Triple(i, n, i == 0) }
                }
                val textOpts: List<String> =
                    if (text.isNotEmpty()) text.map { it.name } else listOf("Off", "English")
                val textSel = if (text.isNotEmpty()) curText else 0
                Row(
                    Modifier.fillMaxWidth().weight(1f)
                        .padding(start = 50.dp, end = 50.dp, bottom = 64.dp),
                ) {
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Spacer(Modifier.height(22.dp))
                        Text(
                            "AUDIO",
                            color = grey,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.4.sp,
                            modifier = Modifier.padding(start = 53.dp),
                        )
                        Spacer(Modifier.height(17.dp))
                        audioRows.forEach { (idx, name, isCurrent) ->
                            FullscreenOptionRow(
                                selected = isCurrent,
                                label = name,
                                desc = "",
                                sub = if (isCurrent) "Original" else "",
                                startPad = 16.dp,
                                onClick = { onAudio(idx) },
                            )
                        }
                    }
                    Box(Modifier.width(1.dp).fillMaxHeight().background(Color(0xFF141414)))
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Spacer(Modifier.height(22.dp))
                        Text(
                            "SUBTITLES",
                            color = grey,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.4.sp,
                            modifier = Modifier.padding(start = 53.dp),
                        )
                        Spacer(Modifier.height(17.dp))
                        textOpts.forEachIndexed { i, label ->
                            FullscreenOptionRow(
                                selected = i == textSel,
                                label = label,
                                desc = "",
                                startPad = 16.dp,
                                onClick = { onText(i) },
                            )
                        }
                    }
                }
            }
            else -> {
                Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    SpeedLabels.forEachIndexed { i, label ->
                        FullscreenOptionRow(
                            selected = i == speedIndex,
                            label = label,
                            desc = if (i == 2) "Normal" else "",
                            startPad = 50.dp,
                            onClick = { onSpeed(i) },
                        )
                    }
                }
            }
        }
    }
}

/** "4. Tamil" → "Tamil": drops the JW/site track number prefix. */
private fun cleanTrackName(name: String): String =
    name.replace(Regex("^\\s*\\d+\\.\\s*"), "").trim().ifBlank { name }

/**
 * One settings row on the fullscreen page: blue check in a 26dp slot at the
 * left when selected, 18sp label (white bold when selected, grey otherwise),
 * optional grey description on the same line, optional small grey sub-line
 * under the label (the audio track's "Original" mark).
 */
@Composable
private fun FullscreenOptionRow(
    selected: Boolean,
    label: String,
    desc: String = "",
    sub: String = "",
    startPad: Dp = 50.dp,
    onClick: () -> Unit,
) {
    val grey = Color(0xFF999999)
    Row(
        Modifier.fillMaxWidth()
            .defaultMinSize(minHeight = if (sub.isNotBlank()) 48.dp else 44.dp)
            .clickable(onClick = onClick)
            .padding(start = startPad, end = 50.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(16.dp))
        Box(Modifier.width(26.dp), contentAlignment = Alignment.Center) {
            if (selected) CheckGlyph()
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.padding(vertical = if (sub.isNotBlank()) 7.dp else 0.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    color = if (selected) Color.White else grey,
                    fontSize = 15.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
                if (desc.isNotBlank()) {
                    Spacer(Modifier.width(10.dp))
                    Text(desc, color = grey, fontSize = 13.sp)
                }
            }
            if (sub.isNotBlank()) {
                Text(sub, color = grey, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun CheckGlyph() {
    Canvas(Modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.12f, h * 0.52f)
            lineTo(w * 0.40f, h * 0.80f)
            lineTo(w * 0.90f, h * 0.20f)
        }
        drawPath(
            p,
            Color(0xFF148DF7),
            style = Stroke(
                2.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            ),
        )
    }
}

// -------------------------------------------------------------------- glyphs

@Composable
private fun PauseGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val bar = w * 0.16f
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.24f, size.height * 0.12f),
            size = androidx.compose.ui.geometry.Size(bar, size.height * 0.76f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(bar * 0.3f),
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.60f, size.height * 0.12f),
            size = androidx.compose.ui.geometry.Size(bar, size.height * 0.76f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(bar * 0.3f),
        )
    }
}

@Composable
private fun PlayGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val p = Path().apply {
            moveTo(size.width * 0.30f, size.height * 0.14f)
            lineTo(size.width * 0.80f, size.height * 0.50f)
            lineTo(size.width * 0.30f, size.height * 0.86f)
            close()
        }
        drawPath(p, Color.White)
    }
}

@Composable
private fun SkipChevrons(left: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Canvas(modifier.clickable(onClick = onClick)) {
        val w = size.width
        val h = size.height
        val stroke = 4.dp.toPx()
        val dir = if (left) -1f else 1f
        val cx = w * 0.5f
        listOf(-0.16f, 0.10f).forEach { off ->
            val x = cx + dir * w * off
            val path = Path().apply {
                moveTo(x - dir * w * 0.12f, h * 0.22f)
                lineTo(x + dir * w * 0.12f, h * 0.5f)
                lineTo(x - dir * w * 0.12f, h * 0.78f)
            }
            drawPath(
                path,
                Color.White,
                style = Stroke(
                    stroke,
                    cap = StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round,
                ),
            )
        }
    }
}

@Composable
private fun FullscreenIcon(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val c = 6.dp.toPx()
        val s = 1.5.dp.toPx()
        val col = Color.White
        drawLine(col, Offset(0f, 0f), Offset(c, 0f), s, StrokeCap.Round)
        drawLine(col, Offset(0f, 0f), Offset(0f, c), s, StrokeCap.Round)
        drawLine(col, Offset(w, 0f), Offset(w - c, 0f), s, StrokeCap.Round)
        drawLine(col, Offset(w, 0f), Offset(w, c), s, StrokeCap.Round)
        drawLine(col, Offset(0f, h), Offset(c, h), s, StrokeCap.Round)
        drawLine(col, Offset(0f, h), Offset(0f, h - c), s, StrokeCap.Round)
        drawLine(col, Offset(w, h), Offset(w - c, h), s, StrokeCap.Round)
        drawLine(col, Offset(w, h), Offset(w, h - c), s, StrokeCap.Round)
    }
}

private fun formatTime(seconds: Float): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}
