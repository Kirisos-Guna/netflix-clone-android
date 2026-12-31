@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.netflix.app.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.min
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.netflix.app.data.AppState
import com.netflix.app.data.DownloadMeta
import com.netflix.app.data.OfflineDownloads
import com.netflix.app.data.Episode
import com.netflix.app.data.Repository
import com.netflix.app.data.Season
import com.netflix.app.data.Title
import com.netflix.app.data.TitleType
import com.netflix.app.ui.Nav
import com.netflix.app.ui.components.*
import com.netflix.app.ui.theme.FxColors
import com.netflix.app.ui.theme.NetflixWidthScale
import com.netflix.app.util.runCatchingCancellable
import androidx.media3.exoplayer.offline.Download
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private data class QueuedEpisode(val episode: Episode, val seasonNumber: Int, val batch: Boolean = false)

private enum class DetailTab(val label: String) {
    EPISODES("Episodes"),
    MORE("More Like This"),
}

@Composable
fun DetailScreen(id: String, nav: Nav, autoDownload: Boolean = false) {
    NetflixWidthScale { DetailScreenBody(id, nav, autoDownload) }
}

@Composable
private fun DetailScreenBody(id: String, nav: Nav, autoDownload: Boolean = false) {
    var title by remember(id) { mutableStateOf(Repository.byId(id)) }
    var similar by remember(id) { mutableStateOf<List<Title>>(emptyList()) }
    var episodes by remember(id) { mutableStateOf<List<Episode>>(emptyList()) }
    var loading by remember(id) { mutableStateOf(true) }
    var error by remember(id) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var episodesLoading by remember(id) { mutableStateOf(false) }
    var episodesError by remember(id) { mutableStateOf(false) }
    var episodeRetry by remember(id) { mutableIntStateOf(0) }
    var similarLoading by remember(id) { mutableStateOf(false) }
    var similarError by remember(id) { mutableStateOf(false) }
    var similarRetry by remember(id) { mutableIntStateOf(0) }
    var tab by remember { mutableStateOf(DetailTab.MORE) }
    var season by remember { mutableIntStateOf(0) }
    var seasonPicker by remember { mutableStateOf(false) }
    var rateOpen by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    // Real Netflix series behaviour: the top Download button reports the last
    // episode whose download control was touched ("Downloading S2:E3", etc.).
    var focusEpisodeId by remember { mutableStateOf<String?>(null) }
    var episodeMenuId by remember { mutableStateOf<String?>(null) }
    var episodeMenuAnchor by remember { mutableStateOf<Rect?>(null) }
    val episodeAnchors = remember { mutableStateMapOf<String, Rect>() }

    BackHandler { nav.back() }

    LaunchedEffect(Unit) {
        while (true) {
            OfflineDownloads.refresh()
            delay(1_000)
        }
    }

    LaunchedEffect(id, retry) {
        loading = true
        error = null
        runCatchingCancellable { Repository.detail(id) }
            .onSuccess { t ->
                title = t
                if (t.type == TitleType.SERIES) {
                    // Original Netflix series detail: open on the season of the
                    // episode being watched (Resume S1:E1 → Season 1, even when
                    // the site marks Season 3 as its default); with no watch mark,
                    // start from Season 1 — never the site's latest season.
                    val ordered = t.seasons.sortedBy { it.number }
                    val resumeId = AppState.resumePlayId(t.id)
                    var chosen: Season? = null
                    var chosenEps: List<Episode> = emptyList()
                    if (resumeId != null) {
                        val loaded = ordered.firstOrNull { s -> s.episodes.any { it.id == resumeId } }
                        if (loaded != null) {
                            chosen = loaded
                            chosenEps = loaded.episodes
                        } else {
                            val remembered = AppState.seasonOf(t.id)
                            for (s in ordered.sortedBy { if (it.number == remembered) 0 else 1 }) {
                                val eps = if (s.episodes.isNotEmpty()) {
                                    s.episodes
                                } else {
                                    runCatchingCancellable { Repository.seasonEpisodes(t.id, s.id) }
                                        .getOrNull().orEmpty()
                                }
                                if (eps.any { it.id == resumeId }) {
                                    chosen = s
                                    chosenEps = eps
                                    break
                                }
                            }
                        }
                    }
                    if (chosen == null) {
                        val first = ordered.firstOrNull()
                        val eps = when {
                            first == null -> emptyList()
                            first.episodes.isNotEmpty() -> first.episodes
                            else -> runCatchingCancellable { Repository.seasonEpisodes(t.id, first.id) }
                                .getOrNull().orEmpty()
                        }
                        chosen = first
                        chosenEps = eps
                    }
                    if (chosen != null) {
                        // seasonEpisodes parks the fetched list in the cache copy;
                        // point the local title at it so the season effect below
                        // sees the episodes and keeps them (no loading flash).
                        title = Repository.byId(t.id) ?: t
                        season = chosen.number
                        episodes = chosenEps
                        tab = DetailTab.EPISODES
                    } else {
                        tab = DetailTab.MORE
                    }
                } else {
                    tab = DetailTab.MORE
                }
                loading = false
            }
            .onFailure {
                error = "Couldn't load this title. Tap Retry."
                loading = false
            }
    }

    LaunchedEffect(tab, title?.id, similarRetry) {
        val t = title ?: return@LaunchedEffect
        if (tab != DetailTab.MORE || similar.isNotEmpty()) return@LaunchedEffect
        similarLoading = true
        similarError = false
        runCatchingCancellable { Repository.related(t.id) }
            .onSuccess { similar = it }
            .onFailure { similarError = true }
        similarLoading = false
    }

    LaunchedEffect(season, title?.id, episodeRetry) {
        val t = title ?: return@LaunchedEffect
        if (t.type != TitleType.SERIES || season <= 0) return@LaunchedEffect
        val target = t.seasons.firstOrNull { it.number == season } ?: return@LaunchedEffect
        if (target.episodes.isNotEmpty()) {
            episodes = target.episodes
            episodesLoading = false
            episodesError = false
            return@LaunchedEffect
        }
        episodes = emptyList()
        episodesLoading = true
        episodesError = false
        runCatchingCancellable { Repository.seasonEpisodes(t.id, target.id) }
            .onSuccess { episodes = it }
            .onFailure { episodes = emptyList(); episodesError = true }
        episodesLoading = false
    }

    val t = title
    if (loading && t == null) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = FxColors.Red)
        }
        return
    }
    if (t == null) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(error ?: "Title unavailable", color = Color.White, fontSize = 16.sp)
                Spacer(Modifier.height(16.dp))
                Text(
                    "Retry",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color.White)
                        .clickable { retry++ }
                        .padding(horizontal = 28.dp, vertical = 10.dp),
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val profileId = AppState.profile.value?.id ?: Repository.profiles.firstOrNull()?.id.orEmpty()
    val tabs = if (t.type == TitleType.SERIES) listOf(DetailTab.EPISODES, DetailTab.MORE) else listOf(DetailTab.MORE)
    val inList = t.id in AppState.myList
    val progress = AppState.progress[t.id]?.coerceIn(0f, 1f)
    val displaySeason = if (season > 0) season else t.defaultSeason
    val resumeEpisode = if (t.type == TitleType.SERIES) {
        AppState.resumePlayId(t.id) ?: episodes.firstOrNull()?.id
    } else null
    val downloadEpisode = episodes.firstOrNull { it.id == resumeEpisode } ?: episodes.firstOrNull()
    val focusEpisode = if (t.type == TitleType.SERIES) {
        episodes.firstOrNull { it.id == focusEpisodeId } ?: downloadEpisode
    } else downloadEpisode
    // A movie has no episode list: its play id is the title id, the same id the
    // player and the download enqueue use. Without this the button could never
    // see its own download state and stayed on "Download" through the whole run.
    val mainEpisodeId = when {
        t.type == TitleType.MOVIE -> t.id
        else -> focusEpisode?.id ?: resumeEpisode
    }
    val mainStatus = mainEpisodeId?.let { OfflineDownloads.statusForPlay(it, profileId) }

    // Download without entering the player: a hidden WebView resolves the stream
    // here on the details page, then the episode is queued with default tracks.
    var pendingDownloadId by remember { mutableStateOf<String?>(null) }
    var pendingEpisode by remember { mutableStateOf<Episode?>(null) }
    var pendingSeason by remember { mutableIntStateOf(0) }
    var pendingSeasonBatch by remember { mutableStateOf(false) }
    // Real "Download Season N": one tap queues every episode of the season, so
    // the resolver walks a list of episodes instead of a single id.
    var resolveQueue by remember { mutableStateOf<List<QueuedEpisode>>(emptyList()) }
    var seasonBatch by remember { mutableStateOf(false) }
    var downloadMenuOpen by remember { mutableStateOf(false) }
    var downloadAnchor by remember { mutableStateOf<Rect?>(null) }
    var seasonMenuOpen by remember { mutableStateOf(false) }
    var seasonAnchor by remember { mutableStateOf<Rect?>(null) }
    var rootWidthPx by remember { mutableIntStateOf(0) }
    var rootHeightPx by remember { mutableIntStateOf(0) }
    var downloadBusy by remember { mutableStateOf(false) }
    var downloadResolved by remember { mutableStateOf(false) }

    /** Moves the hidden resolver on to the next queued episode, or clears it. */
    fun advanceResolve() {
        val next = resolveQueue.firstOrNull()
        if (next == null) {
            pendingDownloadId = null
            pendingEpisode = null
            pendingSeasonBatch = false
            downloadResolved = false
            downloadBusy = false
            seasonBatch = false
        } else {
            resolveQueue = resolveQueue.drop(1)
            pendingEpisode = next.episode
            pendingSeason = next.seasonNumber
            pendingSeasonBatch = next.batch
            pendingDownloadId = next.episode.id
            downloadResolved = false
            downloadBusy = true
        }
    }

    fun startDownload(episodeId: String? = null) {
        if (downloadBusy) return
        // Movies have no episode list: their play id is the title id, exactly what
        // the player passes to the site player.
        if (episodeId != null) focusEpisodeId = episodeId
        val ep = episodeId ?: focusEpisode?.id ?: downloadEpisode?.id ?: resumeEpisode
            ?: if (t.type == TitleType.MOVIE) t.id else null
        if (ep == null) {
            Toast.makeText(context, "No episode to download yet.", Toast.LENGTH_SHORT).show()
            return
        }
        val owner = AppState.profile.value?.id ?: Repository.profiles.firstOrNull()?.id.orEmpty()
        // A queued or running copy is not "already downloaded": route the tap to
        // pause/resume instead of telling the operator it is finished.
        var existing = ep?.let { OfflineDownloads.statusForPlay(it, owner) }
        // A failed copy from an earlier attempt must be cleared before retrying;
        // otherwise the enqueue would collide with the stale failed record.
        if (existing?.failed == true) {
            OfflineDownloads.delete(existing.id)
            existing = null
        }
        if (existing != null) {
            when {
                existing.completed -> Toast.makeText(context, "Already downloaded", Toast.LENGTH_SHORT).show()
                existing.paused -> OfflineDownloads.resume(existing.id)
                else -> Toast.makeText(context, "Download in progress", Toast.LENGTH_SHORT).show()
            }
            return
        }
        pendingEpisode = if (t.type == TitleType.SERIES) episodes.firstOrNull { it.id == ep } else null
        pendingSeason = displaySeason
        pendingSeasonBatch = false
        downloadBusy = true
        downloadResolved = false
        pendingDownloadId = ep
    }

    /** Real "Download\nSeason N" tap: every episode of the shown season that is
     *  not downloaded yet joins the resolver queue; the ExoPlayer queue then
     *  downloads three at a time while the rest wait on the preparing spinner. */
    fun startSeasonDownload() {
        val current = episodes
        if (current.isEmpty()) {
            Toast.makeText(context, "Episodes are still loading.", Toast.LENGTH_SHORT).show()
            return
        }
        val queuedIds = resolveQueue.map { it.episode.id }.toSet() + listOfNotNull(pendingDownloadId)
        val targets = current.mapNotNull { e ->
            if (e.id in queuedIds) return@mapNotNull null
            val st = OfflineDownloads.statusForPlay(e.id, profileId)
            when {
                st == null -> QueuedEpisode(e, displaySeason, batch = true)
                st.failed -> {
                    OfflineDownloads.delete(st.id)
                    QueuedEpisode(e, displaySeason, batch = true)
                }
                else -> null
            }
        }
        if (targets.isEmpty()) return
        resolveQueue = resolveQueue + targets
        seasonBatch = true
        if (pendingDownloadId == null) advanceResolve()
    }

    /** Cancels/deletes one episode's download (menu "Cancel Download" / "Delete Download"). */
    fun cancelEpisodeDownload(episodeId: String) {
        val st = OfflineDownloads.statusForPlay(episodeId, profileId)
        if (st != null) OfflineDownloads.delete(st.id)
        resolveQueue = resolveQueue.filterNot { it.episode.id == episodeId }
        if (pendingDownloadId == episodeId) {
            downloadResolved = false
            advanceResolve()
        }
        OfflineDownloads.refresh()
    }

    /** Season menu "Cancel Downloads": stops the season's in-progress copies and
     *  drops unresolved episodes; completed episodes stay on the device. */
    fun cancelSeasonDownloads() {
        val ids = episodes.map { it.id }.toSet()
        if (ids.isEmpty()) return
        resolveQueue = resolveQueue.filterNot { it.episode.id in ids }
        if (pendingDownloadId?.let { it in ids } == true) {
            downloadResolved = false
            advanceResolve()
        }
        episodes.forEach { e ->
            val st = OfflineDownloads.statusForPlay(e.id, profileId)
            if (st != null && !st.completed) OfflineDownloads.delete(st.id)
        }
        OfflineDownloads.refresh()
    }

    /** Season menu "Delete Downloads": removes every copy for the season. */
    fun deleteSeasonDownloads() {
        val ids = episodes.map { it.id }.toSet()
        if (ids.isEmpty()) return
        resolveQueue = resolveQueue.filterNot { it.episode.id in ids }
        if (pendingDownloadId?.let { it in ids } == true) {
            downloadResolved = false
            advanceResolve()
        }
        episodes.forEach { e ->
            val st = OfflineDownloads.statusForPlay(e.id, profileId)
            if (st != null) OfflineDownloads.delete(st.id)
        }
        OfflineDownloads.refresh()
    }

    /** Download button behaviour, matching the phone: idle starts the download,
     *  an active / paused / preparing / completed copy opens the options popup,
     *  and a failed one clears and retries. */
    fun onDownloadTap() {
        val st = mainStatus
        when {
            st == null && !downloadBusy -> startDownload()
            st?.failed == true -> {
                OfflineDownloads.delete(st.id)
                Toast.makeText(context, "Retrying download…", Toast.LENGTH_SHORT).show()
                startDownload()
            }
            else -> {
                episodeMenuId = null
                seasonMenuOpen = false
                downloadMenuOpen = true
            }
        }
    }

    var autoDownloadDone by remember { mutableStateOf(false) }
    LaunchedEffect(autoDownload, t.id, episodes.size, downloadBusy) {
        if (autoDownload && !autoDownloadDone && !downloadBusy && (t.type != TitleType.SERIES || episodes.isNotEmpty())) {
            autoDownloadDone = true
            startDownload()
        }
    }

    fun finishDownload(url: String, epId: String) {
        val epForMeta = pendingEpisode
            ?: episodes.firstOrNull { it.id == epId }
            ?: focusEpisode
            ?: downloadEpisode
        val seasonNo = if (pendingSeason > 0) pendingSeason else displaySeason
        val meta = DownloadMeta(
            titleId = t.id,
            playId = epId,
            title = t.name,
            episode = if (t.type == TitleType.SERIES && epForMeta != null) {
                "S${seasonNo}:E${epForMeta.number} \"${epForMeta.title}\""
            } else "",
            poster = t.poster,
            audio = "Default",
            subtitle = "Off",
            audioLanguage = "",
            textLanguage = "",
            resolution = "720p",
            profileId = AppState.profile.value?.id ?: Repository.profiles.firstOrNull()?.id.orEmpty(),
            episodeTitle = epForMeta?.title.orEmpty(),
            episodeMeta = if (t.type == TitleType.SERIES && epForMeta != null) "${epForMeta.durationMin}m" else "",
            backdrop = t.backdrop,
            still = epForMeta?.still.orEmpty(),
            seasonBatch = pendingSeasonBatch,
        )
        OfflineDownloads.enqueue(url, meta, "", "", 720) { result ->
            // One tap on "Download Season N" resolves many episodes silently.
            if (!seasonBatch) {
                result.onSuccess {
                    Toast.makeText(context, "Download started", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Download failed: ${it.message ?: "unknown error"}", Toast.LENGTH_LONG).show()
                }
            }
            advanceResolve()
        }
    }

    // Season action-row summary, mirroring the phone: idle -> double-line arrow
    // "Download\nSeason N"; any active/queued -> ring+pie "Downloading\nSeason N";
    // all paused -> dashed ring+pie "Paused\nSeason N"; every episode complete ->
    // check mark "Season N\nDownloaded". The ring is the mean episode percent.
    val seasonPendingIds = buildSet {
        pendingDownloadId?.let { add(it) }
        resolveQueue.forEach { add(it.episode.id) }
    }
    val seasonEpisodeIds = episodes.map { it.id }.toSet()
    val seasonStatusList = episodes.map { it to OfflineDownloads.statusForPlay(it.id, profileId) }
    val seasonActiveCount = seasonStatusList.count { (e, st) ->
        e.id in seasonPendingIds ||
            (st != null && !st.completed && !st.failed && !st.paused)
    }
    val seasonPausedCount = seasonStatusList.count { (_, st) -> st != null && !st.completed && st.paused }
    val seasonAllCompleted = episodes.isNotEmpty() && seasonStatusList.all { it.second?.completed == true }
    // Real phone: the season row switches to Downloading/Paused only while a
    // season batch exists (born from tapping it); episodes downloaded one by one
    // from their own row icons leave the idle arrow + "Download Season N".
    val seasonBatchPresent = seasonStatusList.any { (_, st) ->
        st != null && OfflineDownloads.downloads[st.id]?.let { d ->
            DownloadMeta.from(d.request.data.toString(Charsets.UTF_8))?.seasonBatch == true
        } == true
    } || (resolveQueue.any { it.batch && it.episode.id in seasonEpisodeIds }) ||
        (pendingDownloadId?.let { it in seasonEpisodeIds } == true && pendingSeasonBatch)
    val seasonPercent = if (episodes.isEmpty()) 0 else {
        val sum = seasonStatusList.sumOf { (_, st) ->
            when {
                st?.completed == true -> 100
                st != null -> st.percent.coerceIn(0, 100)
                else -> 0
            }
        }
        (sum / episodes.size).coerceIn(0, 100)
    }
    val seasonDownloading = seasonBatchPresent && seasonActiveCount > 0
    val seasonPaused = seasonBatchPresent && !seasonDownloading && seasonPausedCount > 0
    val seasonCompleted = !seasonDownloading && !seasonPaused && seasonAllCompleted

    fun onSeasonActionTap() {
        when {
            seasonDownloading || seasonPaused || seasonCompleted -> {
                downloadMenuOpen = false
                episodeMenuId = null
                seasonMenuOpen = true
            }
            else -> {
                downloadMenuOpen = false
                episodeMenuId = null
                startSeasonDownload()
            }
        }
    }

    val statusTopDp = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .onGloballyPositioned {
                rootWidthPx = it.size.width
                rootHeightPx = it.size.height
            },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            // Real detail layout: the 16:9 hero starts under the fixed bar
            // (status inset + 52 dp = 86.3 dp on the phone, video top at 259 px).
            contentPadding = PaddingValues(top = statusTopDp + 52.dp, bottom = 110.dp),
        ) {
            item {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                        .clickable { nav.play(t.id, resumeEpisode) },
                ) {
                    Poster(t.backdrop, Modifier.fillMaxSize(), 0.dp)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to Color.Black)))
                    Box(
                        Modifier.align(Alignment.Center).size(58.dp).clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.22f)).border(2.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(NfIcons.NfPlaySmall, null, tint = Color.White, modifier = Modifier.size(34.dp)) }
                }
            }
            item {
                val resumeEpObj = episodes.firstOrNull { it.id == resumeEpisode } ?: downloadEpisode
                Column(Modifier.padding(horizontal = 10.dp)) {
                    Text(t.name, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (t.year > 0) Text("${t.year}", color = FxColors.TextSecondary, fontSize = 14.sp)
                        if (t.maturity.isNotBlank()) MaturityBadge(t.maturity)
                        if (t.meta.isNotBlank()) Text(t.meta, color = FxColors.TextSecondary, fontSize = 14.sp)
                        HdBadge()
                        Icon(AppIcons.Subtitles, "Subtitles", tint = FxColors.TextSecondary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    NetflixResumeButton(
                        label = if (progress != null) "Resume" else "Play",
                        onClick = { nav.play(t.id, resumeEpisode) },
                    )
                    Spacer(Modifier.height(8.dp))
                    val dl = mainStatus
                    val dlCompleted = dl?.completed == true
                    val dlPaused = dl?.paused == true
                    val dlFailed = dl?.failed == true
                    val dlPercent = dl?.percent ?: 0
                    // Preparing (hidden WebView resolving, or queued at 0%) keeps
                    // the idle label with the 8-dash spinner; once bytes land the
                    // label flips to Downloading and the pie tracks percent.
                    val dlQueued = dl != null && !dlCompleted && !dlPaused && !dlFailed && dl.queued
                    val dlPreparing = downloadBusy || dlQueued
                    val dlActive = dl != null && !dlCompleted && !dlPaused && !dlFailed &&
                        !dlPreparing && dlPercent > 0
                    val epSuffix = if (t.type == TitleType.SERIES && focusEpisode != null) {
                        " S${displaySeason}:E${focusEpisode.number}"
                    } else ""
                    val baseDownloadLabel = "Download$epSuffix"
                    val downloadLabel = when {
                        dlCompleted -> "Downloaded$epSuffix"
                        dlPaused -> "Paused$epSuffix"
                        dlActive -> "Downloading$epSuffix"
                        else -> baseDownloadLabel
                    }
                    NetflixDownloadButton(
                        label = downloadLabel,
                        completed = dlCompleted,
                        paused = dlPaused,
                        queued = dlPreparing,
                        failed = dlFailed,
                        onClick = { onDownloadTap() },
                        modifier = Modifier.onGloballyPositioned { c ->
                            val p = c.positionInRoot()
                            downloadAnchor = Rect(p.x, p.y, p.x + c.size.width, p.y + c.size.height)
                        },
                        enabled = !downloadBusy,
                        percent = dlPercent,
                    )
                    if (progress != null) {
                        val durMin = if (t.type == TitleType.SERIES) resumeEpObj?.durationMin ?: 0 else t.durationMin
                        val remaining = if (durMin > 0) {
                            ((1f - progress) * durMin).roundToInt().coerceAtLeast(1)
                        } else 0
                        val epLine = if (t.type == TitleType.SERIES && resumeEpObj != null) {
                            "S${displaySeason}:E${resumeEpObj.number} \"${resumeEpObj.title}\""
                        } else null
                        Spacer(Modifier.height(10.dp))
                        NetflixResumeProgress(
                            progress = progress,
                            remainingMinutes = remaining,
                            episodeLine = epLine,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        t.synopsis,
                        color = Color.White,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        maxLines = if (expanded) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { expanded = !expanded },
                    )
                    Spacer(Modifier.height(8.dp))
                    if (t.cast.isNotEmpty()) {
                        Text(
                            "Starring: ${t.cast.joinToString(", ")}",
                            color = FxColors.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        "more",
                        color = FxColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp).clickable { showDetails = true },
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        IconActionCustom("My List", onClick = { AppState.toggleMyList(t.id) }) {
                            NetflixMyListIcon(inList = inList, box = 24.dp)
                        }
                        IconActionCustom("Rate", onClick = { rateOpen = true }) {
                            val likedValue = AppState.liked[t.id]
                            val rateIcon = when (likedValue) {
                                1 -> NfIcons.NfThumbUp
                                2 -> NfIcons.NfDoubleThumb
                                -1 -> NfIcons.NfThumbDown
                                else -> NfIcons.NfThumbUp
                            }
                            Icon(
                                rateIcon, null, tint = Color.White,
                                modifier = Modifier.size(if (likedValue == 2) 28.dp else 24.dp),
                            )
                        }
                        IconActionCustom("Share", onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "Watch ${t.name} — ${t.synopsis.take(120)}")
                                        },
                                        "Share ${t.name}",
                                    ),
                                )
                            }
                        }) {
                            Icon(NfIcons.NfActionShare, null, tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                        if (t.type == TitleType.SERIES) {
                            // Real season action: one tap downloads the whole
                            // season; label/icon track downloading, paused and
                            // downloaded states measured from the phone.
                            val seasonLabel = when {
                                seasonCompleted -> "Season $displaySeason\nDownloaded"
                                seasonDownloading -> "Downloading\nSeason $displaySeason"
                                seasonPaused -> "Paused\nSeason $displaySeason"
                                else -> "Download\nSeason $displaySeason"
                            }
                            IconActionCustom(
                                label = seasonLabel,
                                onClick = { onSeasonActionTap() },
                                modifier = Modifier.onGloballyPositioned { c ->
                                    val p = c.positionInRoot()
                                    seasonAnchor = Rect(p.x, p.y, p.x + c.size.width, p.y + c.size.height)
                                },
                            ) {
                                Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                                    when {
                                        seasonCompleted -> NetflixDownloadedCheck(box = 28.dp)
                                        seasonDownloading -> NetflixDownloadProgressPie(
                                            percent = seasonPercent,
                                            paused = false,
                                            box = 28.dp,
                                        )
                                        seasonPaused -> NetflixDownloadProgressPie(
                                            percent = seasonPercent,
                                            paused = true,
                                            box = 28.dp,
                                        )
                                        else -> Icon(
                                            NfIcons.NfDownloadSeason, "Download Season $displaySeason",
                                            tint = Color.White, modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(FxColors.Divider))
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                    tabs.forEach { d ->
                        Column(Modifier.noRippleClick { tab = d }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.height(4.dp).width(IntrinsicSizeWidth(d.label)).background(if (tab == d) FxColors.Red else Color.Transparent))
                            Text(
                                d.label,
                                color = if (tab == d) Color.White else FxColors.TextSecondary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    }
                }
            }
            when (tab) {
                DetailTab.EPISODES -> {
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF2A2A2A))
                                    .clickable(enabled = t.seasons.size > 1) { seasonPicker = true }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Season $displaySeason", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                if (t.seasons.size > 1) Icon(AppIcons.ChevronDown, null, tint = Color.White)
                            }
                            Spacer(Modifier.weight(1f))
                            Icon(
                                AppIcons.Info,
                                "More details",
                                tint = Color.White,
                                modifier = Modifier.size(38.dp).clip(CircleShape).clickable { showDetails = true }.padding(8.dp),
                            )
                        }
                    }
                    if (episodesLoading) {
                        item { Text("Loading episodes…", color = FxColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(16.dp)) }
                    } else if (episodesError) {
                        item {
                            Column(Modifier.padding(16.dp)) {
                                Text("Couldn't load episodes.", color = FxColors.TextSecondary, fontSize = 13.sp)
                                Text(
                                    "Retry",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFF2A2A2A)).clickable { episodeRetry++ }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                    } else if (episodes.isEmpty()) {
                        item { Text("No episodes available.", color = FxColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(16.dp)) }
                    }
                    items(episodes, key = { it.id }) { e ->
                        val rowStatus = OfflineDownloads.statusForPlay(e.id, profileId)
                        val rowRaw = rowStatus?.let { OfflineDownloads.downloads[it.id] }
                        val rowPaused = rowStatus?.paused == true
                        val rowCompleted = rowStatus?.completed == true
                        val rowFailed = rowStatus?.failed == true
                        val rowPercent = rowStatus?.percent ?: 0
                        val pendingThis = pendingDownloadId == e.id || resolveQueue.any { it.episode.id == e.id }
                        // Real series rows: queued/preparing (or paused before any
                        // byte) keeps the duration text with the dashed ring+square;
                        // downloading swaps to blue "Downloading - N%"; paused swaps
                        // to blue "Paused" + grey "Ready to Play".
                        val rowWaiting = pendingThis || (rowStatus != null && !rowCompleted && !rowFailed &&
                            (rowRaw?.state == Download.STATE_QUEUED || (rowPaused && rowPercent <= 0)))
                        val rowDownloading = rowStatus != null && !rowCompleted && !rowFailed && !rowPaused && !rowWaiting
                        Column(Modifier.fillMaxWidth().clickable {
                            // Remember which season this episode belongs to so the
                            // player's season walk and the next detail open follow
                            // it even if a season fetch fails mid-session.
                            AppState.rememberSeason(t.id, season)
                            nav.play(t.id, e.id)
                        }) {
                            Row(
                                Modifier.fillMaxWidth().height(80.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    Modifier.width(130.dp).height(80.dp).clip(RoundedCornerShape(2.dp)),
                                ) {
                                    Poster(e.still, Modifier.fillMaxSize(), 2.dp)
                                    Box(
                                        Modifier.align(Alignment.Center).size(32.dp).clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.5f)).border(1.dp, Color.White, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(AppIcons.Play, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                                    // Real Netflix episode row: the partially watched
                                    // episode carries the red progress bar on the
                                    // bottom edge of its still — 2 dp tall, red
                                    // #E50914 over the #2A2A2A track, full still width.
                                    val epFraction = if (AppState.resumePlayId(t.id) == e.id) {
                                        AppState.progress[t.id]
                                    } else null
                                    if (epFraction != null && epFraction > 0f) {
                                        Box(
                                            Modifier.align(Alignment.BottomCenter)
                                                .fillMaxWidth().height(2.dp)
                                                .background(Color(0xFF2A2A2A)),
                                        ) {
                                            Box(
                                                Modifier
                                                    .fillMaxWidth(epFraction.coerceIn(0f, 1f))
                                                    .fillMaxHeight()
                                                    .background(FxColors.Red),
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${e.number}. ${e.title}",
                                        color = Color(0xFFE6E6E6),
                                        fontSize = 14.sp,
                                        lineHeight = 21.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    when {
                                        rowWaiting || rowCompleted || rowStatus == null -> {
                                            if (e.durationMin > 0) {
                                                Text(
                                                    "${e.durationMin}m",
                                                    color = Color(0xFF8C8C8C),
                                                    fontSize = 12.5.sp,
                                                    lineHeight = 16.sp,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            }
                                        }
                                        rowFailed -> Text(
                                            "Download failed",
                                            color = Color(0xFFD89D31),
                                            fontSize = 9.5.sp,
                                            lineHeight = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        rowPaused -> {
                                            Text(
                                                "Paused",
                                                color = FxColors.Blue,
                                                fontSize = 9.5.sp,
                                                lineHeight = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                "Ready to Play",
                                                color = FxColors.TextSecondary,
                                                fontSize = 12.5.sp,
                                                lineHeight = 16.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                        rowDownloading -> {
                                            Text(
                                                "Downloading - $rowPercent%",
                                                color = FxColors.Blue,
                                                fontSize = 9.5.sp,
                                                lineHeight = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            // Real phone flips on the grey second line as soon
                                            // as enough of the episode is on disk (seen at 7%).
                                            if (rowPercent >= 7) {
                                                Text(
                                                    "Ready to Play",
                                                    color = FxColors.TextSecondary,
                                                    fontSize = 12.5.sp,
                                                    lineHeight = 16.sp,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            }
                                        }
                                    }
                                }
                                Box(
                                    Modifier.width(60.dp).height(80.dp)
                                        .onGloballyPositioned { c ->
                                            val p = c.positionInRoot()
                                            episodeAnchors[e.id] = Rect(p.x, p.y, p.x + c.size.width, p.y + c.size.height)
                                        }
                                        .noRippleClick {
                                            focusEpisodeId = e.id
                                            val stNow = OfflineDownloads.statusForPlay(e.id, profileId)
                                            val pendingNow = pendingDownloadId == e.id ||
                                                resolveQueue.any { it.episode.id == e.id }
                                            if (stNow == null && !pendingNow && !downloadBusy) {
                                                episodeMenuId = null
                                                seasonMenuOpen = false
                                                startDownload(e.id)
                                            } else {
                                                downloadMenuOpen = false
                                                seasonMenuOpen = false
                                                episodeMenuAnchor = episodeAnchors[e.id]
                                                episodeMenuId = e.id
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    when {
                                        rowWaiting -> NetflixDownloadSpinner(box = 28.dp)
                                        rowCompleted -> NetflixDownloadedCheck(box = 28.dp)
                                        rowFailed -> NetflixDownloadErrorIcon(box = 28.dp)
                                        rowStatus != null -> NetflixDownloadProgressPie(
                                            percent = rowPercent,
                                            paused = rowPaused,
                                            box = 28.dp,
                                        )
                                        else -> Icon(
                                            NfIcons.NfDownloadLine, "Download episode",
                                            tint = Color.White, modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                e.synopsis,
                                color = FxColors.TextSecondary,
                                fontSize = 14.sp,
                                lineHeight = 17.sp,
                                modifier = Modifier.padding(horizontal = 10.dp),
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
                DetailTab.MORE -> {
                    if (similarLoading) {
                        item { Text("Loading more titles…", color = FxColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(16.dp)) }
                    } else if (similarError) {
                        item {
                            Column(Modifier.padding(16.dp)) {
                                Text("Couldn't load related titles.", color = FxColors.TextSecondary, fontSize = 13.sp)
                                Text(
                                    "Retry",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFF2A2A2A)).clickable { similarRetry++ }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                    } else if (similar.isEmpty()) {
                        item { Text("No related titles.", color = FxColors.TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(16.dp)) }
                    }
                    items(similar.chunked(3)) { rowItems ->
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowItems.forEach { s -> Box(Modifier.weight(1f)) { PosterCard(s, width = 200.dp) { nav.detail(s.id) } } }
                            repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        // Real detail top (measured on the phone): an opaque black bar, status
        // inset + 52 dp, fixed over the page at all times — the page is clipped
        // under its bottom edge (86.3 dp) while scrolling. Flat white icons, no
        // scrim: back ink 16 dp centred 32 dp from the left, cast ink 20 x 16 dp
        // centred 24 dp from the right, both centred in the 52 dp band.
        Box(
            Modifier.align(Alignment.TopStart).fillMaxWidth().background(Color.Black).noRippleClick { },
        ) {
            Box(Modifier.fillMaxWidth().statusBarsPadding().height(52.dp)) {
                Box(
                    Modifier.align(Alignment.CenterStart).padding(start = 10.dp)
                        .size(44.dp).clip(CircleShape).clickable { nav.back() },
                    contentAlignment = Alignment.Center,
                ) { Icon(AppIcons.NfBack, "Back", tint = Color.White, modifier = Modifier.size(24.dp)) }
                Box(
                    Modifier.align(Alignment.CenterEnd).padding(end = 2.dp)
                        .size(44.dp).clip(CircleShape).clickable {},
                    contentAlignment = Alignment.Center,
                ) { Icon(AppIcons.NfCast, "Cast", tint = Color.White, modifier = Modifier.size(24.dp)) }
            }
        }

        if (downloadMenuOpen) {
            // Real phone popup: anchored flush under the Download button, left
            // aligned, 196 dp wide, #303030, 48 dp rows, 14 sp mono labels
            // (completed -> Delete Download / View My Downloads; paused ->
            // Resume All; active -> Pause All). Tap outside to dismiss.
            Box(Modifier.fillMaxSize().noRippleClick { downloadMenuOpen = false })
            val anchor = downloadAnchor
            if (anchor != null) {
                val mainPaused = mainStatus?.paused == true
                val mainCompleted = mainStatus?.completed == true
                val menuItems: List<Pair<String, () -> Unit>> = when {
                    mainCompleted -> listOf(
                        "Delete Download" to {
                            downloadMenuOpen = false
                            mainStatus?.id?.let { OfflineDownloads.delete(it) }
                            OfflineDownloads.refresh()
                        },
                        "View My Downloads" to {
                            downloadMenuOpen = false
                            nav.downloads()
                        },
                    )
                    mainPaused -> listOf(
                        "Resume All" to {
                            downloadMenuOpen = false
                            OfflineDownloads.resumeAll(profileId)
                        },
                        "Cancel Download" to {
                            downloadMenuOpen = false
                            mainEpisodeId?.let { cancelEpisodeDownload(it) }
                        },
                        "View My Downloads" to {
                            downloadMenuOpen = false
                            nav.downloads()
                        },
                    )
                    else -> listOf(
                        "Pause All" to {
                            downloadMenuOpen = false
                            OfflineDownloads.pauseAll(profileId)
                        },
                        "Cancel Download" to {
                            downloadMenuOpen = false
                            mainEpisodeId?.let { cancelEpisodeDownload(it) }
                        },
                        "View My Downloads" to {
                            downloadMenuOpen = false
                            nav.downloads()
                        },
                    )
                }
                val density = LocalDensity.current
                val menuHeightPx = with(density) { (menuItems.size * 48).dp.roundToPx() }
                val menuWidthPx = with(density) { 196.dp.roundToPx() }
                val x = anchor.left.roundToInt().coerceAtMost((rootWidthPx - menuWidthPx).coerceAtLeast(0))
                val below = anchor.bottom.roundToInt()
                val y = if (rootHeightPx > 0 && below + menuHeightPx > rootHeightPx) {
                    (anchor.top.roundToInt() - menuHeightPx).coerceAtLeast(0)
                } else below
                NetflixDownloadMenuList(
                    items = menuItems,
                    fontSize = 14.sp,
                    modifier = Modifier.offset { IntOffset(x, y) },
                )
            }
        }

        // Real episode-row popup: 196 dp wide, right aligned to the screen edge,
        // 48 dp rows, 16 sp mono labels, anchored to the episode's 80 dp media
        // block — below it when it fits, otherwise flipped directly above it.
        val epMenuEpisode = episodeMenuId?.let { menuId -> episodes.firstOrNull { it.id == menuId } }
        if (epMenuEpisode != null) {
            Box(Modifier.fillMaxSize().noRippleClick { episodeMenuId = null })
            val anchor = episodeMenuAnchor
            if (anchor != null) {
                val st = OfflineDownloads.statusForPlay(epMenuEpisode.id, profileId)
                val raw = st?.let { OfflineDownloads.downloads[it.id] }
                val pendingThis = pendingDownloadId == epMenuEpisode.id
                val waiting = pendingThis || (st != null && !st.completed && !st.failed &&
                    (raw?.state == Download.STATE_QUEUED || (st.paused && st.percent <= 0)))
                val paused = st?.paused == true
                val completed = st?.completed == true
                val failed = st?.failed == true
                val menuItems: List<Pair<String, () -> Unit>> = when {
                    completed || failed -> listOf(
                        "Delete Download" to {
                            episodeMenuId = null
                            st?.id?.let { OfflineDownloads.delete(it) }
                            OfflineDownloads.refresh()
                        },
                        "View My Downloads" to {
                            episodeMenuId = null
                            nav.downloads()
                        },
                    )
                    paused && !waiting -> listOf(
                        "Resume All" to {
                            episodeMenuId = null
                            OfflineDownloads.resumeAll(profileId)
                        },
                        "Cancel Download" to {
                            episodeMenuId = null
                            cancelEpisodeDownload(epMenuEpisode.id)
                        },
                        "View My Downloads" to {
                            episodeMenuId = null
                            nav.downloads()
                        },
                    )
                    paused && waiting -> listOf(
                        "Resume All" to {
                            episodeMenuId = null
                            OfflineDownloads.resumeAll(profileId)
                        },
                        "Cancel Download" to {
                            episodeMenuId = null
                            cancelEpisodeDownload(epMenuEpisode.id)
                        },
                        "View My Downloads" to {
                            episodeMenuId = null
                            nav.downloads()
                        },
                    )
                    else -> listOf(
                        "Pause All" to {
                            episodeMenuId = null
                            OfflineDownloads.pauseAll(profileId)
                        },
                        "Cancel Download" to {
                            episodeMenuId = null
                            cancelEpisodeDownload(epMenuEpisode.id)
                        },
                        "View My Downloads" to {
                            episodeMenuId = null
                            nav.downloads()
                        },
                    )
                }
                val density = LocalDensity.current
                val menuHeightPx = with(density) { (menuItems.size * 48).dp.roundToPx() }
                val menuWidthPx = with(density) { 196.dp.roundToPx() }
                val x = (rootWidthPx - menuWidthPx).coerceAtLeast(0)
                val below = anchor.bottom.roundToInt()
                val y = if (rootHeightPx > 0 && below + menuHeightPx <= rootHeightPx) {
                    below
                } else {
                    (anchor.top.roundToInt() - menuHeightPx).coerceAtLeast(0)
                }
                NetflixDownloadMenuList(
                    items = menuItems,
                    fontSize = 16.sp,
                    modifier = Modifier.offset { IntOffset(x, y) },
                )
            }
        }

        // Real season-action popup: the same 196 dp, 16 sp right-aligned mono
        // column as the episode rows, anchored to the Download Season cell.
        // Downloading -> Pause All / Cancel Downloads / View My Downloads;
        // paused -> Resume All / Cancel Downloads / View My Downloads;
        // downloaded -> Delete Downloads / View My Downloads.
        if (seasonMenuOpen) {
            Box(Modifier.fillMaxSize().noRippleClick { seasonMenuOpen = false })
            val anchor = seasonAnchor
            if (anchor != null) {
                val menuItems: List<Pair<String, () -> Unit>> = when {
                    seasonCompleted -> listOf(
                        "Delete Downloads" to {
                            seasonMenuOpen = false
                            deleteSeasonDownloads()
                        },
                        "View My Downloads" to {
                            seasonMenuOpen = false
                            nav.downloads()
                        },
                    )
                    seasonPaused -> listOf(
                        "Resume All" to {
                            seasonMenuOpen = false
                            OfflineDownloads.resumeAll(profileId)
                        },
                        "Cancel Downloads" to {
                            seasonMenuOpen = false
                            cancelSeasonDownloads()
                        },
                        "View My Downloads" to {
                            seasonMenuOpen = false
                            nav.downloads()
                        },
                    )
                    else -> listOf(
                        "Pause All" to {
                            seasonMenuOpen = false
                            OfflineDownloads.pauseAll(profileId)
                        },
                        "Cancel Downloads" to {
                            seasonMenuOpen = false
                            cancelSeasonDownloads()
                        },
                        "View My Downloads" to {
                            seasonMenuOpen = false
                            nav.downloads()
                        },
                    )
                }
                val density = LocalDensity.current
                val menuHeightPx = with(density) { (menuItems.size * 48).dp.roundToPx() }
                val menuWidthPx = with(density) { 196.dp.roundToPx() }
                val x = (rootWidthPx - menuWidthPx).coerceAtLeast(0)
                val below = anchor.bottom.roundToInt()
                val y = if (rootHeightPx > 0 && below + menuHeightPx <= rootHeightPx) {
                    below
                } else {
                    (anchor.top.roundToInt() - menuHeightPx).coerceAtLeast(0)
                }
                NetflixDownloadMenuList(
                    items = menuItems,
                    fontSize = 16.sp,
                    modifier = Modifier.offset { IntOffset(x, y) },
                )
            }
        }

        pendingDownloadId?.let { epId ->
            Box(Modifier.size(1.dp)) {
                // Keyed per episode: the WebView mints one play token per page
                // load, so each queued episode needs its own fresh instance.
                key(epId) {
                    HiddenPlayer(
                        playId = epId,
                        onState = {},
                        onLoginRequired = {
                            if (pendingDownloadId == epId) {
                                if (!seasonBatch) {
                                    Toast.makeText(context, "Sign in to download.", Toast.LENGTH_SHORT).show()
                                }
                                advanceResolve()
                            }
                        },
                        onTimeout = {
                            if (!downloadResolved && pendingDownloadId == epId) {
                                if (!seasonBatch) {
                                    Toast.makeText(context, "Couldn't prepare the download. Try again.", Toast.LENGTH_SHORT).show()
                                }
                                advanceResolve()
                            }
                        },
                        onWebView = {},
                        background = true,
                        onStream = { url ->
                            val isPlaylist = url.contains(".m3u8", true) || url.contains("master", true)
                            if (!downloadResolved && isPlaylist && pendingDownloadId == epId) {
                                downloadResolved = true
                                finishDownload(url, epId)
                            }
                        },
                    )
                }
            }
        }
    }

    if (seasonPicker) {
        Dialog(onDismissRequest = { seasonPicker = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.88f)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    t.seasons.forEach { s ->
                        Text(
                            "Season ${s.number}",
                            color = if (s.number == displaySeason) Color.White else FxColors.TextSecondary,
                            fontSize = if (s.number == displaySeason) 22.sp else 18.sp,
                            fontWeight = if (s.number == displaySeason) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(14.dp).clickable {
                                if (season != s.number) {
                                    season = s.number
                                    episodes = emptyList()
                                    focusEpisodeId = null
                                    episodeMenuId = null
                                    seasonMenuOpen = false
                                }
                                seasonPicker = false
                            },
                        )
                    }
                    Spacer(Modifier.height(40.dp))
                    Box(
                        Modifier.size(60.dp).clip(CircleShape).background(Color.White).clickable { seasonPicker = false },
                        contentAlignment = Alignment.Center,
                    ) { Icon(AppIcons.Close, "Close", tint = Color.Black, modifier = Modifier.size(30.dp)) }
                }
            }
        }
    }

    if (rateOpen) RateDialog(t) { rateOpen = false }
    if (showDetails) DetailsDialog(t) { showDetails = false }
}

/** Netflix's downloaded mark: rounded outlined square with a check, drawn to match. */
@Composable
fun DownloadedBadge(size: androidx.compose.ui.unit.Dp) {
    androidx.compose.foundation.Canvas(
        Modifier.size(size).semantics { contentDescription = "Downloaded" },
    ) {
        val s = this.size.minDimension
        val border = s * 0.072f
        val radius = s * 0.26f
        drawRoundRect(
            color = Color.White,
            topLeft = androidx.compose.ui.geometry.Offset(border / 2f, border / 2f),
            size = androidx.compose.ui.geometry.Size(s - border, s - border),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = border),
        )
        val check = androidx.compose.ui.graphics.Path().apply {
            moveTo(s * 0.30f, s * 0.52f)
            lineTo(s * 0.44f, s * 0.66f)
            lineTo(s * 0.72f, s * 0.36f)
        }
        drawPath(
            path = check,
            color = Color.White,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = s * 0.085f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            ),
        )
    }
}

/** Netflix's download indicator: a white disc with the remaining share cut out. */
@Composable
fun DownloadRing(percent: Int, size: androidx.compose.ui.unit.Dp) {
    androidx.compose.foundation.Canvas(
        Modifier.size(size).semantics { contentDescription = "Downloading $percent%" },
    ) {
        val s = this.size.minDimension
        val done = percent.coerceIn(0, 100) / 100f
        drawCircle(color = Color.White, radius = s / 2f, center = center)
        val remaining = 1f - done
        if (remaining > 0f) {
            drawArc(
                color = Color.Black,
                startAngle = -90f,
                sweepAngle = 360f * remaining,
                useCenter = true,
                topLeft = androidx.compose.ui.geometry.Offset.Zero,
                size = androidx.compose.ui.geometry.Size(s, s),
            )
        }
    }
}

/** Netflix's queued mark: dashed circle with a square in the middle. */
@Composable
fun WaitingBadge(size: androidx.compose.ui.unit.Dp) {
    androidx.compose.foundation.Canvas(
        Modifier.size(size).semantics { contentDescription = "Waiting to download" },
    ) {
        val s = this.size.minDimension
        val stroke = s * 0.075f
        drawCircle(
            color = Color.White,
            radius = s / 2f - stroke / 2f,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = stroke,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(s * 0.10f, s * 0.08f), 0f),
            ),
        )
        drawRect(
            color = Color.White,
            topLeft = androidx.compose.ui.geometry.Offset(s * 0.40f, s * 0.40f),
            size = androidx.compose.ui.geometry.Size(s * 0.20f, s * 0.20f),
        )
    }
}

@Composable
private fun RateDialog(t: Title, onDismiss: () -> Unit) {
    // Real Netflix rating sheet: dimmed detail scrim, bottom pill with
    // Not for me / I like this / Love this + round close button underneath.
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
                    .clickable(onClick = onDismiss),
            )
            Column(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 104.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    Modifier.clip(RoundedCornerShape(38.dp)).background(Color(0xFF2D2D2D))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    data class RateOpt(val v: Int, val icon: ImageVector, val box: Dp, val label: String)
                    listOf(
                        RateOpt(-1, NfIcons.NfThumbDown, 24.dp, "Not for me"),
                        RateOpt(1, NfIcons.NfThumbUp, 24.dp, "I like this"),
                        RateOpt(2, NfIcons.NfDoubleThumb, 28.dp, "Love this"),
                    ).forEach { opt ->
                        Column(
                            Modifier.clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    AppState.rate(t.id, if (AppState.liked[t.id] == opt.v) null else opt.v)
                                    onDismiss()
                                }
                                .padding(horizontal = 13.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.height(34.dp), contentAlignment = Alignment.Center) {
                                Icon(opt.icon, opt.label, tint = Color.White, modifier = Modifier.size(opt.box))
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                opt.label,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF2D2D2D))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.Close, "Cancel", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
fun WideButton(text: String, icon: ImageVector, bg: Color, fg: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(6.dp)).background(bg).clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = fg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

private fun detailOf(t: Title, vararg keys: String): String? =
    t.details.entries.firstOrNull { (k, _) -> keys.any { k.equals(it, ignoreCase = true) } }?.value

private fun aboutRows(t: Title): List<Pair<String, String>> {
    val out = LinkedHashMap<String, String>()
    fun add(label: String, value: String?) {
        if (!value.isNullOrBlank()) out[label] = value
    }
    add("Genres", detailOf(t, "Genre") ?: t.genres.takeIf { it.isNotEmpty() }?.joinToString(", "))
    add("Cast", detailOf(t, "Cast") ?: t.cast.takeIf { it.isNotEmpty() }?.joinToString(", "))
    add("Director", detailOf(t, "Director"))
    add("Creator", detailOf(t, "Creator"))
    add("Writer", detailOf(t, "Writer"))
    if (!out.containsKey("Creator")) add("Creator", t.creators)
    add("Maturity rating", t.maturity)
    add("Type", if (t.type == TitleType.SERIES) "TV Show" else "Movie")
    add("Runtime", t.meta)
    add("Audio", detailOf(t, "Audio", "Audio Languages", "Languages"))
    add("Subtitles", detailOf(t, "Subtitles", "Subtitle"))
    add("This show is", t.tags.takeIf { it.isNotEmpty() }?.joinToString(", "))
    val consumed = setOf(
        "genre", "cast", "director", "creator", "writer",
        "audio", "audio languages", "languages", "subtitles", "subtitle",
        "this movie is", "this show is",
    )
    t.details.forEach { (k, v) ->
        if (k.lowercase() !in consumed && v.isNotBlank() && !out.containsKey(k)) out[k] = v
    }
    return out.entries.map { it.key to it.value }
}

@Composable
private fun DetailsBody(t: Title) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        aboutRows(t).forEach { (label, value) ->
            Text(
                label,
                color = FxColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 14.dp),
            )
            Text(value, color = Color.White, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun DetailsDialog(t: Title, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(t.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Icon(
                        AppIcons.Close, "Close", tint = Color.White,
                        modifier = Modifier.size(36.dp).clickable(onClick = onDismiss).padding(6.dp),
                    )
                }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    DetailsBody(t)
                    Text(
                        "Audio and subtitle tracks are selectable in the player.",
                        color = FxColors.TextMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

private fun IntrinsicSizeWidth(label: String) = (label.length * 8.2f).dp
