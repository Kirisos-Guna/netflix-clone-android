package com.netflix.app.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.offline.Download
import androidx.media3.ui.PlayerView
import com.netflix.app.data.AppState
import com.netflix.app.data.DownloadMeta
import com.netflix.app.data.OfflineDownloads
import com.netflix.app.ui.Nav
import com.netflix.app.ui.components.AppIcons
import com.netflix.app.ui.components.NfIcons
import com.netflix.app.ui.components.NetflixBufferingSpinner
import com.netflix.app.ui.components.NetflixPlayPauseIcon
import com.netflix.app.ui.theme.NetflixWidthScale
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.netflix.app.ui.components.PlayerBottomAction
import com.netflix.app.ui.components.PlayerOverlay
import com.netflix.app.ui.components.PlayerQualityChip
import com.netflix.app.ui.components.PlayerSeekBar
import com.netflix.app.ui.components.PlayerSheetOption
import com.netflix.app.ui.components.formatPlayerSpeed
import com.netflix.app.ui.components.formatPlayerTime
import com.netflix.app.ui.theme.FxColors
import kotlinx.coroutines.delay

private data class OfflineTrack(
    val group: TrackGroup,
    val label: String,
    val language: String,
    val selected: Boolean,
)

/** Plays a completed Download with the same chrome as the online player. */
@OptIn(UnstableApi::class)
@Composable
fun OfflinePlayerScreen(downloadId: String, nav: Nav) {
    NetflixWidthScale { OfflinePlayerScreenBody(downloadId, nav) }
}

@Composable
private fun OfflinePlayerScreenBody(downloadId: String, nav: Nav) {
    val context = LocalContext.current
    val activity = context as Activity
    var download by remember(downloadId) { mutableStateOf(OfflineDownloads.get(downloadId)) }
    LaunchedEffect(downloadId) {
        OfflineDownloads.refresh()
        download = OfflineDownloads.get(downloadId)
    }

    BackHandler { nav.back() }

    DisposableEffect(Unit) {
        val window = activity.window
        val ctrl = WindowCompat.getInsetsController(window, window.decorView)
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        ctrl.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            ctrl.show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    val current = download
    if (current == null || current.state != Download.STATE_COMPLETED) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Text(
                if (current == null) "Download not found." else "This download isn't complete yet.",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        return
    }

    val meta = remember(current.request.id) {
        DownloadMeta.from(current.request.data.toString(Charsets.UTF_8))
    }
    val player = remember(current.request.id) {
        ExoPlayer.Builder(context).build().apply {
            setMediaSource(OfflineDownloads.mediaSource(current.request))
            val params = trackSelectionParameters.buildUpon()
            if (!meta?.subtitle.isNullOrBlank() && !meta.subtitle.equals("Off", true)) {
                val lang = meta.textLanguage.takeIf { it.isNotBlank() }
                if (lang != null) params.setPreferredTextLanguage(lang)
                else params.setSelectUndeterminedTextLanguage(true)
            } else {
                params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            }
            trackSelectionParameters = params.build()
            prepare()
            playWhenReady = true
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var buffered by remember { mutableLongStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var brightness by remember { mutableFloatStateOf(0.5f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var speedSheet by remember { mutableStateOf(false) }
    var tracksSheet by remember { mutableStateOf(false) }
    var qualitySheet by remember { mutableStateOf(false) }
    var audioTracks by remember { mutableStateOf<List<OfflineTrack>>(emptyList()) }
    var textTracks by remember { mutableStateOf<List<OfflineTrack>>(emptyList()) }
    var seekFlash by remember { mutableStateOf<String?>(null) }
    var seekFlashVisible by remember { mutableStateOf(false) }
    var seekFlashTick by remember { mutableIntStateOf(0) }
    var lastSaveAt by remember { mutableLongStateOf(0L) }

    fun saveProgress() {
        val m = meta ?: return
        if (duration <= 5_000L || position <= 0L || m.titleId.isBlank()) return
        val fraction = (position.toFloat() / duration).coerceIn(0f, 1f)
        if (fraction >= 0.95f) AppState.clearProgress(m.titleId)
        else if (fraction > 0f) AppState.setProgress(m.titleId, m.playId, fraction.coerceAtLeast(0.001f))
    }

    DisposableEffect(player) {
        onDispose {
            saveProgress()
            player.release()
        }
    }

    fun flashSeek(label: String) {
        seekFlash = label
        seekFlashVisible = true
        seekFlashTick++
    }

    LaunchedEffect(seekFlashTick) {
        if (seekFlashTick > 0) {
            delay(700)
            seekFlashVisible = false
        }
    }

    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.coerceAtLeast(0L)
            buffered = player.bufferedPosition.coerceAtLeast(0L)
            isPlaying = player.isPlaying
            buffering = player.playbackState == ExoPlayer.STATE_BUFFERING
            val audio = ArrayList<OfflineTrack>()
            val text = ArrayList<OfflineTrack>()
            for (group in player.currentTracks.groups) {
                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> audio += group.toTrack()
                    C.TRACK_TYPE_TEXT -> text += group.toTrack()
                }
            }
            if (audio != audioTracks) audioTracks = audio
            if (text != textTracks) textTracks = text
            val now = System.currentTimeMillis()
            if (now - lastSaveAt >= 5_000L && duration > 5_000L && position > 0L) {
                saveProgress()
                lastSaveAt = now
            }
            delay(500)
        }
    }

    LaunchedEffect(controlsVisible, isPlaying, locked, speedSheet, tracksSheet, qualitySheet) {
        if (controlsVisible && isPlaying && !locked && !speedSheet && !tracksSheet && !qualitySheet) {
            delay(4_000)
            controlsVisible = false
        }
    }

    fun togglePlay() {
        if (player.isPlaying) player.pause() else player.play()
        controlsVisible = true
    }

    fun seekBy(deltaMs: Long) {
        player.seekTo((player.currentPosition + deltaMs).coerceIn(0L, duration.coerceAtLeast(0L)))
        controlsVisible = true
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                }
            },
        )

        Row(Modifier.fillMaxSize()) {
            listOf(-1, 1).forEach { dir ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().pointerInput(locked) {
                        detectTapGestures(
                            onTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = {
                                if (!locked) {
                                    if (dir < 0) { seekBy(-10_000); flashSeek("-10") }
                                    else { seekBy(10_000); flashSeek("+10") }
                                }
                            },
                        )
                    },
                )
            }
        }

        if (buffering && !controlsVisible) {
            NetflixBufferingSpinner(modifier = Modifier.align(Alignment.Center), box = 48.dp)
        }

        val flashLabel = seekFlash
        AnimatedVisibility(
            visible = seekFlashVisible && flashLabel != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (flashLabel?.startsWith("-") == true) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 56.dp),
        ) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.62f)).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (flashLabel?.startsWith("-") == true) NfIcons.NfRewind10 else NfIcons.NfForward10,
                    null, tint = Color.White, modifier = Modifier.size(34.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("${flashLabel.orEmpty().drop(1)} s", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }

        AnimatedVisibility(controlsVisible && !locked, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
                val playerHeader = meta?.episode?.takeIf { it.isNotBlank() } ?: meta?.title ?: "Download"
                Row(
                    Modifier.align(Alignment.TopStart).padding(start = 19.dp, top = 13.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        NfIcons.NfPlayerBack, "Back", tint = Color.White,
                        modifier = Modifier.size(24.dp).clickable { nav.back() },
                    )
                    Spacer(Modifier.width(17.dp))
                    Text(
                        playerHeader, color = Color.White,
                        fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 225.dp),
                    )
                }
                val titleId = meta?.titleId
                if (!titleId.isNullOrBlank()) {
                    Row(
                        Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(
                            Triple(-1, NfIcons.NfThumbDown, 24.dp),
                            Triple(1, NfIcons.NfThumbUp, 24.dp),
                            Triple(2, NfIcons.NfDoubleThumb, 28.dp),
                        ).forEach { (value, icon, box) ->
                            val selected = AppState.liked[titleId] == value
                            Box(
                                Modifier.size(48.dp).clip(CircleShape)
                                    .background(if (selected) Color(0xFF4D4D4D) else Color(0xFF333333))
                                    .clickable { AppState.rate(titleId, if (selected) null else value) },
                                contentAlignment = Alignment.Center,
                            ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(box)) }
                        }
                    }
                }
                Row(
                    Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(NfIcons.NfPlayerCast, "Cast", tint = Color.White, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(30.dp))
                    Icon(
                        NfIcons.NfPlayerLock, "Lock playback controls", tint = Color.White,
                        modifier = Modifier.size(24.dp).clickable { locked = true; controlsVisible = true },
                    )
                }
                Column(
                    Modifier.align(Alignment.TopStart).padding(start = 11.dp, top = 86.dp).width(44.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(NfIcons.NfSun, "Brightness", tint = Color.White, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier.width(44.dp).height(112.dp)
                            .pointerInput(Unit) {
                                detectTapGestures { pos ->
                                    brightness = (1f - pos.y / size.height).coerceIn(0f, 1f)
                                    runCatching {
                                        val attrs = activity.window.attributes
                                        attrs.screenBrightness = brightness.coerceIn(0.01f, 1f)
                                        activity.window.attributes = attrs
                                    }
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    brightness = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                                    runCatching {
                                        val attrs = activity.window.attributes
                                        attrs.screenBrightness = brightness.coerceIn(0.01f, 1f)
                                        activity.window.attributes = attrs
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(Modifier.width(6.dp).fillMaxHeight()) {
                            val r = CornerRadius(size.width / 2f)
                            drawRoundRect(Color(0xFF595959), cornerRadius = r)
                            val fh = size.height * brightness.coerceIn(0f, 1f)
                            if (fh > 0f) {
                                drawRoundRect(
                                    color = Color.White,
                                    topLeft = Offset(0f, size.height - fh),
                                    size = Size(size.width, fh),
                                    cornerRadius = r,
                                )
                            }
                        }
                    }
                }
                Row(
                    Modifier.align(Alignment.Center).padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(102.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(84.dp).clickable { seekBy(-10_000); flashSeek("-10") },
                        contentAlignment = Alignment.Center,
                    ) { Icon(NfIcons.NfRewind10, "Back 10", tint = Color.White, modifier = Modifier.size(40.dp)) }
                    Box(
                        Modifier.size(84.dp).clickable { togglePlay() },
                        contentAlignment = Alignment.Center,
                    ) { NetflixPlayPauseIcon(isPlaying = isPlaying, box = 62.dp) }
                    Box(
                        Modifier.size(84.dp).clickable { seekBy(10_000); flashSeek("+10") },
                        contentAlignment = Alignment.Center,
                    ) { Icon(NfIcons.NfForward10, "Forward 10", tint = Color.White, modifier = Modifier.size(40.dp)) }
                }
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .padding(horizontal = 25.dp).padding(bottom = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PlayerSeekBar(
                            fraction = if (duration > 0) position.toFloat() / duration else 0f,
                            buffered = if (duration > 0) buffered.toFloat() / duration else 0f,
                            onSeek = { v ->
                                player.seekTo((v * duration).toLong())
                                position = (v * duration).toLong()
                                controlsVisible = true
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            formatPlayerTime((duration - position).coerceAtLeast(0)),
                            color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerBottomAction(NfIcons.NfClipIcon, "Clip") {
                            android.widget.Toast.makeText(context, "Clip", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        PlayerBottomAction(NfIcons.NfSpeedIcon, "Speed (${formatPlayerSpeed(speed)}x)") { speedSheet = true }
                        PlayerBottomAction(NfIcons.NfSubtitlesIcon, "Audio & Subtitles") { tracksSheet = true }
                        PlayerBottomAction(NfIcons.NfSpeedIcon, "Quality") { qualitySheet = true }
                    }
                }
            }
        }

        if (locked) {
            AnimatedVisibility(controlsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
                Column(Modifier.padding(bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(52.dp).clip(CircleShape).border(1.5.dp, Color.White, CircleShape).clickable { locked = false },
                        contentAlignment = Alignment.Center,
                    ) { Icon(NfIcons.NfPlayerLock, "Unlock", tint = Color.White, modifier = Modifier.size(26.dp)) }
                    Text("Screen Locked", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    Text("Tap to unlock", color = FxColors.TextSecondary, fontSize = 11.sp)
                }
            }
        }

        if (speedSheet) {
            PlayerOverlay({ speedSheet = false }) {
                Text("Playback Speed", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(28.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(36.dp)) {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f).forEach { s ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                speed = s
                                player.setPlaybackSpeed(s)
                                speedSheet = false
                            },
                        ) {
                            Box(Modifier.size(if (s == speed) 22.dp else 14.dp).clip(CircleShape).background(if (s == speed) Color.White else Color(0xFF808080)))
                            Text(
                                "${formatPlayerSpeed(s)}x" + if (s == 1f) " (Normal)" else "",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = if (s == speed) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(top = 10.dp),
                            )
                        }
                    }
                }
            }
        }

        if (qualitySheet) {
            PlayerOverlay({ qualitySheet = false }) {
                Text("Video Quality", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                PlayerSheetOption(meta?.resolution?.takeIf { it.isNotBlank() } ?: "Downloaded quality", true) {}
                Text(
                    "This is the resolution stored in the offline copy. To use another resolution, download the title again.",
                    color = FxColors.TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                )
                Text(
                    "Done",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color.White)
                        .clickable { qualitySheet = false }.padding(horizontal = 32.dp, vertical = 10.dp),
                )
            }
        }

        if (tracksSheet) {
            PlayerOverlay({ tracksSheet = false }) {
                Row(horizontalArrangement = Arrangement.spacedBy(48.dp)) {
                    Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                        Text("Audio", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        if (audioTracks.isEmpty()) {
                            Text(meta?.audio?.ifBlank { "Default" } ?: "Default", color = FxColors.TextSecondary, fontSize = 15.sp, modifier = Modifier.padding(top = 14.dp))
                        }
                        audioTracks.forEach { track ->
                            PlayerSheetOption(
                                track.label + if (track.language.isNotBlank()) " (${track.language})" else "",
                                track.selected,
                            ) {
                                val params = player.trackSelectionParameters.buildUpon()
                                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                                    .addOverride(TrackSelectionOverride(track.group, 0))
                                player.trackSelectionParameters = params.build()
                            }
                        }
                    }
                    Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                        Text("Subtitles", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        PlayerSheetOption("Off", textTracks.none { it.selected }) {
                            val params = player.trackSelectionParameters.buildUpon()
                                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            player.trackSelectionParameters = params.build()
                        }
                        textTracks.forEach { track ->
                            PlayerSheetOption(
                                track.label + if (track.language.isNotBlank()) " (${track.language})" else "",
                                track.selected,
                            ) {
                                val params = player.trackSelectionParameters.buildUpon()
                                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .addOverride(TrackSelectionOverride(track.group, 0))
                                player.trackSelectionParameters = params.build()
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                PlayerQualityChip("Quality (${meta?.resolution?.takeIf { it.isNotBlank() } ?: "Downloaded"})", false) {
                    tracksSheet = false
                    qualitySheet = true
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "Done",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color.White)
                        .clickable { tracksSheet = false }.padding(horizontal = 32.dp, vertical = 10.dp),
                )
            }
        }
    }
}

private fun androidx.media3.common.Tracks.Group.toTrack(): OfflineTrack {
    val format: Format = getTrackFormat(0)
    val label = format.label?.takeIf { it.isNotBlank() }
        ?: format.language?.takeIf { it.isNotBlank() }
        ?: if (type == C.TRACK_TYPE_AUDIO) "Audio" else "Subtitles"
    return OfflineTrack(
        group = mediaTrackGroup,
        label = label,
        language = format.language.orEmpty(),
        selected = isTrackSelected(0),
    )
}
