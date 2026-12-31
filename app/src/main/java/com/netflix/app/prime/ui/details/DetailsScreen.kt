package com.netflix.app.prime.ui.details

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.netflix.app.prime.data.AppState
import com.netflix.app.prime.data.Catalog
import com.netflix.app.prime.data.DlStatus
import com.netflix.app.prime.data.Episode
import com.netflix.app.prime.data.Kind
import com.netflix.app.prime.data.PrimeDownloads
import com.netflix.app.prime.data.PrimeRepo
import com.netflix.app.prime.data.PrimeSite
import com.netflix.app.prime.data.Title
import com.netflix.app.prime.ui.components.BadgeRankRow
import com.netflix.app.prime.ui.components.BannerArt
import com.netflix.app.prime.ui.components.BrandMark
import com.netflix.app.prime.ui.components.DownloadIndicator
import com.netflix.app.prime.ui.components.PersonAvatar
import com.netflix.app.prime.ui.components.PortraitCard
import com.netflix.app.prime.ui.theme.SB
import kotlinx.coroutines.launch

// Palette sampled from the real Prime Video details page (1080 px @ 420 dpi):
// cards/buttons/badges/dividers #33373D, muted text #999999, soft text #B3B3B3,
// tab hairline #979797, selected-tab underline #006FED, page background #00050D.
private val PbBorder = Color(0xFF33373D)
private val PbMuted = Color(0xFF999999)
private val PbSoft = Color(0xFFB3B3B3)
private val PbTabGrey = Color(0xFF979797)
private val PbBlue = Color(0xFF006FED)
private val PbIncludedBlue = Color(0xFF0051AF)

@Composable
fun DetailsScreen(
    id: String,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onPlay: (String, Int, Int) -> Unit,
    onRestart: (String) -> Unit = {},
) {
    // The rail card only carries an id and its artwork. The full record (plot,
    // cast, episodes, every season) comes from the site's post.php on open.
    var t by remember(id) { mutableStateOf(PrimeRepo.byId(id)) }
    var loading by remember(id) { mutableStateOf(t == null) }
    // Related is ranked from genre/franchise similarity once details land.
    var related by remember(id) { mutableStateOf<List<Title>>(emptyList()) }
    var relatedLoading by remember(id) { mutableStateOf(true) }
    LaunchedEffect(id) {
        val full = PrimeRepo.details(id)
        if (full != null) t = full
        loading = false
        related = PrimeRepo.related(full ?: t ?: return@LaunchedEffect)
        relatedLoading = false
    }
    val title = t
    if (title == null) {
        Box(Modifier.fillMaxSize().background(SB.Bg), contentAlignment = Alignment.Center) {
            if (loading) androidx.compose.material3.CircularProgressIndicator(color = SB.Accent)
            else Text("Couldn't load this title.", color = Color.White, fontSize = 16.sp)
        }
        return
    }
    val isSeries = title.kind == Kind.Series
    // Keep play ids + episode labels registered so any download button in the
    // Prime UI can resolve its key to a real stream.
    remember(title) { PrimeDownloads.register(title) }
    val tabs = if (isSeries) listOf("Details", "Episodes", "Related") else listOf("Details", "Related")
    var tab by rememberSaveable(id) { mutableIntStateOf(0) }
    var tabTouched by rememberSaveable(id) { mutableStateOf(false) }
    var season by rememberSaveable(id) { mutableIntStateOf(0) }
    var seasonTouched by rememberSaveable(id) { mutableStateOf(false) }
    var retryTick by remember(id) { mutableIntStateOf(0) }
    var attemptedSeason by remember(id) { mutableIntStateOf(0) }

    // A series opens on its episode list and current season once, never resetting
    // a season the user already chose when episode lists update underneath.
    LaunchedEffect(title.id, title.seasons.isNotEmpty()) {
        if (title.seasons.isNotEmpty() && !seasonTouched) {
            if (season <= 0 || title.seasons.none { it.number == season }) {
                season = title.seasons.last().number
            }
        }
        if (isSeries && !tabTouched) tab = 1
    }

    // Single owner for loading the selected season's full episode list (all pages).
    LaunchedEffect(title.id, season, retryTick, isSeries) {
        if (!isSeries || season <= 0) return@LaunchedEffect
        val cur = t?.seasons?.firstOrNull { it.number == season } ?: return@LaunchedEffect
        if (cur.complete && cur.episodes.isNotEmpty()) {
            attemptedSeason = season
            return@LaunchedEffect
        }
        PrimeRepo.loadSeason(title.id, season)?.let { updated -> t = updated }
        attemptedSeason = season
    }

    fun pickSeason(number: Int) {
        seasonTouched = true
        if (season == number) {
            retryTick++
        } else {
            season = number
        }
    }

    Box(Modifier.fillMaxSize().background(SB.Bg)) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Header(title, onBack = onBack) }
            item { Info(title, season, onPlay, onRestart) }
            if (isSeries && title.seasons.isNotEmpty()) item { SeasonRow(title, season) { pickSeason(it) } }
            item { Tabs(tabs, tab) { tab = it; tabTouched = true } }
            when (tabs[tab]) {
                "Episodes" -> {
                    val seasonEpisodes = title.seasons.firstOrNull { it.number == season }?.episodes.orEmpty()
                    if (seasonEpisodes.isEmpty()) {
                        val loadingSeason = PrimeRepo.seasonLoading["${title.id}|$season"] == true
                        val failed = attemptedSeason == season && !loadingSeason
                        item(key = "season-empty-$season-$failed") {
                            Column(
                                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (!failed) {
                                    androidx.compose.material3.CircularProgressIndicator(
                                        color = SB.Accent, strokeWidth = 2.dp,
                                        modifier = Modifier.size(28.dp),
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Text("Loading Season $season…", color = PbSoft, fontSize = 14.sp)
                                } else {
                                    Text("Couldn't load Season $season episodes.", color = PbSoft, fontSize = 14.sp)
                                    Spacer(Modifier.height(14.dp))
                                    Box(
                                        Modifier.clip(RoundedCornerShape(8.dp)).background(PbBorder)
                                            .clickable { retryTick++ }
                                            .padding(horizontal = 20.dp, vertical = 10.dp),
                                    ) {
                                        Text("Retry", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    } else {
                        items(seasonEpisodes, key = { "${it.season}-${it.number}" }) { ep ->
                            EpisodeRow(title, ep) { onPlay(title.id, ep.season, ep.number) }
                        }
                    }
                }
                "Related" -> if (related.isEmpty() && relatedLoading) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                            androidx.compose.material3.CircularProgressIndicator(
                                color = SB.Accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                } else items(related.chunked(3)) { row ->
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { r -> Box(Modifier.weight(1f)) { PortraitCard(r, width = 400.dp) { onOpen(r.id) } } }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                else -> item { DetailsTab(title) }
            }
            item { Spacer(Modifier.navigationBarsPadding()) }
        }
        // Original Prime details behaviour (verified live on com.amazon.avod on
        // this emulator at 420 dpi, 1080x2400): Back and Cast live INSIDE the
        // scrolling banner and scroll completely off-screen. Above the list is a
        // solid #00050D top strip (133 px = 50.7 dp tall from screen top) under
        // which scrolled content cleanly disappears — no pinned icons or bar.
        val density = LocalDensity.current
        val statusTopPx = WindowInsets.statusBars.getTop(density)
        val minStripPx = with(density) { 50.7.dp.toPx() }
        val topStripH = with(density) { maxOf(statusTopPx.toFloat(), minStripPx).toDp() }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(topStripH)
                .background(SB.Bg),
        )
        // Invisible tap target tracking the scrolling Back chevron inside Header.
    }
}

@Composable
private fun Header(t: Title, onBack: () -> Unit = {}) {
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9.6f)) {
        BannerArt(t, Modifier.fillMaxSize(), titleSize = 24.sp, logoHeight = 74, showTitle = false)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to SB.Bg)))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.45f), 0.25f to Color.Transparent)))
        // Title / logo sits above both scrims so it stays bright white as on the app.
        if (t.logo.isNotBlank()) {
            AsyncImage(
                model = t.logo,
                contentDescription = t.name,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomStart,
                modifier = Modifier.align(Alignment.BottomStart)
                    .padding(start = 20.dp, end = 96.dp, bottom = 16.dp)
                    .fillMaxWidth(0.68f)
                    .height(74.dp),
            )
        } else if (t.name.isNotBlank()) {
            Text(
                t.name.uppercase(), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black,
                lineHeight = 26.sp, letterSpacing = (-0.4).sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, end = 96.dp, bottom = 16.dp),
            )
        }
        BrandMark(Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 14.dp), size = 15.sp)

        // Original positions at rest (420 dpi): Back chevron ink 25x47 px centred at (84, 200) px,
        // Cast ink 51x41 px centred at (990, 200) px. Both sit inside Header so they scroll away.
        Box(
            Modifier
                .align(Alignment.TopStart)
                .offset(x = (32.dp - 20.dp), y = (76.2.dp - 20.dp))
                .size(40.dp)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = onBack,
                ),
            contentAlignment = Alignment.Center,
        ) {
            PrimeBackChevron(Modifier.size(width = 12.dp, height = 19.dp))
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = -(34.3.dp - 10.dp), y = (76.2.dp - 8.dp))
                .size(width = 20.dp, height = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            PrimeCastGlyph(Modifier.size(width = 20.dp, height = 16.dp))
        }
    }
}

/** Original Prime back chevron traced from capture: slim stroke, round cap/join, ~25x47 px ink. */
@Composable
private fun PrimeBackChevron(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.80f, h * 0.06f)
            lineTo(w * 0.18f, h * 0.50f)
            lineTo(w * 0.80f, h * 0.94f)
        }
        drawPath(
            p,
            Color.White,
            style = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/**
 * Original Prime Chromecast mark traced from the 6x capture of the app glyph:
 * rounded screen outline open at bottom-left, two thick wifi arcs and the solid
 * corner block (square ends on the arcs, rounded joins on the screen corners).
 */
@Composable
private fun PrimeCastGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = 2.25.dp.toPx()
        val outline = Path().apply {
            moveTo(w * 0.03f, h * 0.55f)
            lineTo(w * 0.03f, h * 0.18f)
            quadraticBezierTo(w * 0.03f, h * 0.07f, w * 0.14f, h * 0.07f)
            lineTo(w * 0.86f, h * 0.07f)
            quadraticBezierTo(w * 0.97f, h * 0.07f, w * 0.97f, h * 0.20f)
            lineTo(w * 0.97f, h * 0.80f)
            quadraticBezierTo(w * 0.97f, h * 0.93f, w * 0.86f, h * 0.93f)
            lineTo(w * 0.64f, h * 0.93f)
        }
        drawPath(outline, Color.White, style = Stroke(width = sw, cap = StrokeCap.Butt, join = StrokeJoin.Round))

        val style = Stroke(width = sw, cap = StrokeCap.Butt)
        // Outer arc: centre at bottom-left corner (0, h), radius 0.60 h.
        val r1 = h * 0.62f
        drawArc(
            Color.White, startAngle = -90f, sweepAngle = 90f, useCenter = false,
            topLeft = Offset(0f - r1, h - r1), size = Size(2 * r1, 2 * r1), style = style,
        )
        // Inner arc: radius 0.33 h.
        val r2 = h * 0.34f
        drawArc(
            Color.White, startAngle = -90f, sweepAngle = 90f, useCenter = false,
            topLeft = Offset(0f - r2, h - r2), size = Size(2 * r2, 2 * r2), style = style,
        )
        // Corner dot block.
        drawRect(
            Color.White,
            topLeft = Offset(0f, h - sw * 1.15f),
            size = Size(sw * 1.1f, sw * 1.15f),
        )
    }
}

/** Compact "✓ Included with Prime" line, 12 dp disc + 12 sp label as on the app. */
@Composable
private fun IncludedTagCompact() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(12.dp).clip(CircleShape).background(PbIncludedBlue),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Check, null, tint = Color(0xFF00050D), modifier = Modifier.size(8.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text("Included with Prime", color = Color.White, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Info(t: Title, season: Int, onPlay: (String, Int, Int) -> Unit, onRestart: (String) -> Unit) {
    val ctx = LocalContext.current
    val isSeries = t.kind == Kind.Series
    var expanded by remember { mutableStateOf(false) }
    var showAudioSheet by remember { mutableStateOf(false) }
    val downloadKey = if (isSeries) AppState.epKey(t.id, season, 1) else t.id
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(14.dp))
        Column(Modifier.padding(horizontal = 20.dp)) {
            BadgeRankRow(t)
            if (t.tag != null || t.rank != null) Spacer(Modifier.height(10.dp))
            IncludedTagCompact()
        }
        Spacer(Modifier.height(18.dp))

        // White Play button — 16 dp inset, 48 dp tall, 10 dp corners.
        val resume = AppState.progressFor(t.id)
        val p = resume?.fraction ?: t.progress
        val playSeason = if (resume != null && resume.season > 0) resume.season else if (isSeries) season else 0
        val playEpisode = if (resume != null && resume.episode > 0) resume.episode else if (isSeries) 1 else 0
        Box(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(48.dp)
                .clip(RoundedCornerShape(10.dp)).background(Color.White)
                .clickable { onPlay(t.id, playSeason, playEpisode) },
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.PlayArrow, null, tint = Color.Black, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(7.dp))
                Text(
                    when {
                        resume != null && isSeries -> "Resume S$playSeason E$playEpisode"
                        resume != null -> "Resume"
                        p != null && isSeries -> "Resume S$season E1"
                        p != null -> "Resume"
                        isSeries -> "Play S$season E1"
                        else -> "Play"
                    },
                    color = Color.Black, fontSize = 18.sp, lineHeight = 22.sp, maxLines = 1, softWrap = false,
                )
            }
        }
        if (p != null) {
            val episodeMinutes = t.seasons.firstOrNull { it.number == playSeason }
                ?.episodes?.firstOrNull { it.number == playEpisode }?.minutes
            val total = if (isSeries) (episodeMinutes ?: 45) else t.minutes
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(PbBorder)) {
                    Box(Modifier.fillMaxWidth(p).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White))
                }
                Spacer(Modifier.width(12.dp))
                Text("${(total * (1 - p)).toInt()}min left", color = Color.White, fontSize = 11.sp, maxLines = 1, softWrap = false)
            }
        }
        Spacer(Modifier.height(12.dp))

        // Grey Download button — 16 dp inset, 48 dp tall, #33373D fill.
        DownloadBar(
            downloadKey,
            if (isSeries) "Episode 1" else null,
            onDone = { Toast.makeText(ctx, "Downloaded. Find it in Downloads.", Toast.LENGTH_SHORT).show() },
            onStart = { showAudioSheet = true },
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(26.dp))

        // Outlined pill actions — full-bleed scroll, 16 dp start inset, clipping at the screen edge.
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (t.progress != null) Pill(Icons.Filled.Replay, "Start over") { onRestart(t.id) }
            val inList = t.id in AppState.watchlist
            Pill(if (inList) Icons.Filled.Check else Icons.Filled.Add, "Watchlist", active = inList) { AppState.toggleWatchlist(t.id) }
            val liked = t.id in AppState.liked
            Pill(if (liked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp, "Like", active = liked) { AppState.toggleLike(t.id) }
            val disliked = t.id in AppState.disliked
            Pill(if (disliked) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown, "Not for me", active = disliked) { AppState.toggleDislike(t.id) }
            Pill(Icons.Outlined.Share, "Share") { Toast.makeText(ctx, "Share sheet (demo)", Toast.LENGTH_SHORT).show() }
            Pill(Icons.Outlined.Movie, "Trailer") { onPlay(t.id, 0, 0) }
        }
        Spacer(Modifier.height(20.dp))

        // Maturity + genres — full-bleed scroll starting at the 20 dp text inset.
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (t.maturity.isNotBlank()) {
                Text(
                    t.maturity, color = Color.White, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(PbBorder).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            t.genres.forEach { Text(it, color = PbSoft, fontSize = 16.sp, maxLines = 1, softWrap = false) }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            t.synopsis + if (expanded) " Starring ${t.cast.joinToString()}. Directed by ${t.director}." else "",
            color = PbMuted, fontSize = 16.sp, lineHeight = 20.sp,
            maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp).animateContentSize().clickable { expanded = !expanded },
        )
        Spacer(Modifier.height(22.dp))

        // Stats row between hairlines — 20 dp inset, three centred columns spread across.
        Column(Modifier.padding(horizontal = 20.dp)) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(PbBorder))
            Row(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Stat("Ratings", Modifier.width(84.dp)) {
                    Icon(Icons.Filled.Star, null, tint = SB.Gold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("${"%.1f".format(t.rating / 2)}/5", color = Color.White, fontSize = 15.sp)
                }
                Stat("Releases", Modifier.width(84.dp)) { Text("${t.year}", color = Color.White, fontSize = 15.sp) }
                if (isSeries) Stat("Seasons", Modifier.width(84.dp)) { Text("${t.seasons.size}", color = Color.White, fontSize = 15.sp) }
                else Stat("Runtime", Modifier.width(84.dp)) { Text("${t.minutes / 60}h ${t.minutes % 60}m", color = Color.White, fontSize = 15.sp) }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(PbBorder))
        }
    }

    if (showAudioSheet) {
        AudioLanguageSheet(
            primaryLanguage = "Tamil",
            onDismiss = { showAudioSheet = false },
            onStart = { extra, asDefault ->
                if (asDefault) AppState.setChoice("Download audio language", extra ?: "Original language only")
                AppState.beginDownload(downloadKey, extra)
                showAudioSheet = false
            },
        )
    }
}

/** One centred stat column: 12 sp soft label over the white value. */
@Composable
private fun Stat(label: String, modifier: Modifier, value: @Composable () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = PbSoft, fontSize = 12.sp, lineHeight = 15.sp)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) { value() }
    }
}

@Composable
private fun Pill(icon: ImageVector, label: String, active: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.height(40.dp).clip(RoundedCornerShape(8.dp)).border(1.dp, PbBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick).padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            icon,
            transitionSpec = { scaleIn(spring(Spring.DampingRatioMediumBouncy)) + fadeIn() togetherWith fadeOut() },
            label = "pill",
        ) { ic -> Icon(ic, null, tint = if (active) SB.Accent else Color.White, modifier = Modifier.size(15.dp)) }
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
    }
}

/** Full-width grey download button whose background fills as the download progresses. */
@Composable
private fun DownloadBar(
    key: String,
    what: String?,
    onDone: () -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val d = AppState.downloads[key]
    val fill by animateFloatAsState(d?.progress ?: 0f, label = "fill")
    val label = when (d?.status) {
        null -> "Download" + (what?.let { " $it" } ?: "")
        DlStatus.Queued -> "Queued…"
        DlStatus.Downloading -> "Downloading  ${(d.progress * 100).toInt()}%"
        DlStatus.Paused -> "Paused · Tap to resume"
        DlStatus.Done -> "Downloaded" + (what?.let { " $it" } ?: "")
    }
    Box(
        modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(10.dp)).background(PbBorder)
            .clickable {
                when {
                    d?.status == DlStatus.Done -> onDone()
                    d == null -> onStart()
                    else -> AppState.onDownloadTap(key)
                }
            },
    ) {
        if (d != null && d.status != DlStatus.Done) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(fill)
                    .background(if (d.status == DlStatus.Paused) Color.White.copy(alpha = 0.08f) else SB.Accent.copy(alpha = 0.22f))
            )
        }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            DownloadIndicator(d, 20.dp)
            Spacer(Modifier.width(10.dp))
            AnimatedContent(label, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "dlLabel") {
                Text(it, color = Color.White, fontSize = 18.sp, lineHeight = 22.sp, maxLines = 1, softWrap = false)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeasonRow(t: Title, season: Int, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val seasonObj = t.seasons.firstOrNull { it.number == season }
    val eps = seasonObj?.episodes.orEmpty()
    val countLabel = when {
        seasonObj == null -> eps.size
        seasonObj.complete || seasonObj.expectedCount <= 0 -> eps.size
        else -> seasonObj.expectedCount
    }
    val keys = eps.map { AppState.epKey(t.id, season, it.number) }
    val states = keys.map { AppState.downloads[it] }
    val done = states.count { it?.status == DlStatus.Done }
    val busy = states.count { it != null && it.status != DlStatus.Done }

    // Dropdown on the 20 dp inset, download action pinned to the right edge.
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            Modifier.height(36.dp).clip(RoundedCornerShape(9.dp)).border(1.dp, PbBorder, RoundedCornerShape(9.dp))
                .clickable(enabled = t.seasons.isNotEmpty()) { open = true }.padding(start = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Season $season", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            Spacer(Modifier.width(4.dp))
            Text("($countLabel episodes)", color = PbSoft, fontSize = 12.sp, maxLines = 1, softWrap = false)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Filled.KeyboardArrowDown, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Row(
            Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                if (done < eps.size) AppState.downloadSeason(t.id, season, eps.size)
            }.padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val agg = when {
                eps.isNotEmpty() && done == eps.size -> com.netflix.app.prime.data.DlState(1f, DlStatus.Done, 0)
                busy > 0 -> com.netflix.app.prime.data.DlState(states.sumOf { (it?.progress ?: 0f).toDouble() }.toFloat() / eps.size, DlStatus.Downloading, 0)
                else -> null
            }
            DownloadIndicator(agg, 20.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    eps.isNotEmpty() && done == eps.size -> "Downloaded S$season"
                    busy > 0 -> "$done/${eps.size} done"
                    else -> "Download S$season"
                },
                color = Color.White, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false,
            )
        }
    }

    if (open) {
        ModalBottomSheet(
            onDismissRequest = { open = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF1E1F21),
            contentColor = Color.White,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            dragHandle = {
                Box(
                    Modifier.padding(top = 16.dp, bottom = 6.dp).size(width = 38.dp, height = 4.dp)
                        .clip(CircleShape).background(Color(0xFF6E7A86)),
                )
            },
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 26.dp)
                    .padding(bottom = 16.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Spacer(Modifier.height(19.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Select season", color = Color.White, fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF2A2C2F))
                            .clickable { open = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Close, "Close", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                t.seasons.forEach { s ->
                    val selected = s.number == season
                    val count = when {
                        s.complete || s.expectedCount <= 0 -> s.episodes.size
                        else -> s.expectedCount
                    }
                    val year = s.episodes.firstOrNull()?.airDate
                        ?.let { Regex("""\d{4}""").findAll(it).lastOrNull()?.value }.orEmpty()
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                            .clickable { onPick(s.number); open = false }
                            .padding(horizontal = 4.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Season ${s.number}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "$count episodes" + if (year.length == 4) "  ·  $year" else "",
                                color = SB.TextDim, fontSize = 14.sp,
                            )
                        }
                        if (PrimeRepo.seasonLoading["${t.id}|${s.number}"] == true) {
                            androidx.compose.material3.CircularProgressIndicator(
                                color = SB.Accent, strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        if (selected) {
                            Icon(Icons.Filled.Check, "Selected", tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                    }
                }
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun Tabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    // Original geometry, measured off the real Prime app: hairline inset 20 dp,
    // tabs run left to right from the 20 dp inset, each with 18 dp side padding
    // (the selected underline spans label + padding). Labels never wrap.
    Box(Modifier.fillMaxWidth().padding(top = 30.dp)) {
        Box(
            Modifier.align(Alignment.BottomStart).padding(horizontal = 20.dp).fillMaxWidth().height(2.dp)
                .background(PbTabGrey),
        )
        Row(Modifier.padding(start = 20.dp)) {
            tabs.forEachIndexed { i, label ->
                val on = i == selected
                Column(
                    Modifier.width(IntrinsicSize.Max).clickable { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        label, color = if (on) Color.White else PbTabGrey, fontSize = 18.sp, lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier.fillMaxWidth().height(2.dp)
                            .background(if (on) PbBlue else Color.Transparent),
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(22.dp))
}

@Composable
private fun EpisodeRow(t: Title, ep: Episode, onPlay: () -> Unit) {
    val key = AppState.epKey(t.id, ep.season, ep.number)
    val d = AppState.downloads[key]
    Column(Modifier.fillMaxWidth().clickable(onClick = onPlay).padding(horizontal = 20.dp, vertical = 9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(148.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)).background(PbBorder)) {
                // Each episode has its own still at the site's card path, keyed by
                // the episode's play id ? not the series poster.
                AsyncImage(
                    model = com.netflix.app.prime.data.PrimeSite.poster(ep.videoUrl),
                    contentDescription = ep.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${ep.number}. ${ep.title}", color = Color.White, fontSize = 15.sp, lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    if (d != null && d.status != DlStatus.Done) "${ep.minutes}min  ${com.netflix.app.prime.ui.components.dlLabel(d)}" else "${ep.minutes}min  ${ep.airDate}",
                    color = PbMuted, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (t.maturity.isNotBlank()) {
                        Text(
                            t.maturity, color = Color.White, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(3.dp)).background(PbBorder).padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Icon(Icons.Filled.ClosedCaption, "Subtitles", tint = PbSoft, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(36.dp).clip(CircleShape).clickable { AppState.onDownloadTap(key) }, contentAlignment = Alignment.Center) {
                DownloadIndicator(d, 20.dp)
            }
        }
        Spacer(Modifier.height(11.dp))
        Text(ep.synopsis, color = PbMuted, fontSize = 16.sp, lineHeight = 19.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DetailsTab(t: Title) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("Review ratings", color = SB.Header, fontSize = 16.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Column {
                BigScore("%.1f".format(t.rating / 2).removeSuffix(".0"), "5")
                Row { repeat(5) { i -> Icon(Icons.Filled.Star, null, tint = if (i < (t.rating / 2).toInt()) SB.Gold else SB.Surface2, modifier = Modifier.size(18.dp)) } }
                Text("${(t.rating * 137).toInt()} ratings", color = Color.White, fontSize = 12.sp)
            }
            Column {
                BigScore("${t.rating}", "10")
                Text("Critics score", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("${(t.rating * 24_311).toInt()} ratings", color = Color.White, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Cast", color = SB.Header, fontSize = 16.sp)
        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) { items(t.cast) { PersonAvatar(it) } }
        Spacer(Modifier.height(20.dp))
        Text("Director", color = SB.Header, fontSize = 16.sp)
        Spacer(Modifier.height(12.dp))
        PersonAvatar(t.director)
        Spacer(Modifier.height(20.dp))
        Text("Audio languages", color = SB.Header, fontSize = 13.sp)
        Text("English, Hindi, Tamil, Telugu, Malayalam, Kannada", color = Color.White, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        Text("Subtitles", color = SB.Header, fontSize = 13.sp)
        Text("English [CC], Hindi, Tamil, Telugu", color = Color.White, fontSize = 13.sp)
    }
}

@Composable
private fun BigScore(score: String, outOf: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(score, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black, lineHeight = 34.sp, softWrap = false)
        Text(" out of ", color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(bottom = 3.dp), softWrap = false)
        Text(outOf, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Black, lineHeight = 34.sp, textAlign = TextAlign.Start, softWrap = false)
    }
}
