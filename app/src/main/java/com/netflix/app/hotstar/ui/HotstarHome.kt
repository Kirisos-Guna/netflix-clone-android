package com.netflix.app.hotstar.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.netflix.app.R
import com.netflix.app.data.DownloadMeta
import com.netflix.app.data.OfflineDownloads
import com.netflix.app.hotstar.data.ContinueEntry
import com.netflix.app.hotstar.data.ContinueStore
import com.netflix.app.hotstar.data.HsRepo
import com.netflix.app.hotstar.data.HsRow
import com.netflix.app.hotstar.data.HsTitle
import com.netflix.app.ui.components.AppIcons
import com.netflix.app.ui.components.ProfileAvatar
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val BgBase = Color(0xFF0F1014)
private val TopBlue = Color(0xFF0E2C4B)
private val TopPlum = Color(0xFF2E1731)
private val TopInk = Color(0xFF121116)
private val TextDim = Color(0xFFAEB4C7)
private val ChipStroke = Color(0xFF2A2F45)
private val NavTint = Color(0xFF8991AA)
private val HsHeading = Color(0xFFE1E6F0)
// Top 10 rail metrics, measured off the original app (1080 px @ 420 dpi ->
// 2.625 px/dp): cell 387 px = 59 px number zone + 328 x 438 px poster, 11 px
// gap, poster radius 10 px; heading/chip rhythm below.
private val Top10Languages = listOf("Tamil", "Korean", "English", "Hindi", "Telugu", "Malayalam")
private val TopCellW = 147.4.dp      // 387 px
private val TopPosterW = 125.dp      // 328 px
private val TopPosterH = 166.86.dp   // 438 px
private val TopPosterRadius = 3.8.dp // 10 px
private val TopCellGap = 4.2.dp      // 11 px
private val RankGradientColors = intArrayOf(
    0xFFF6F6F7.toInt(), 0xFFF7F7F8.toInt(), 0xFFF5F5F6.toInt(), 0xFFECEDEE.toInt(),
    0xFFE1E3E5.toInt(), 0xFFD5D7DB.toInt(), 0xFFC6C8CD.toInt(), 0xFFB8BBC1.toInt(),
    0xFFA8ABB2.toInt(), 0xFF9CA0A8.toInt(), 0xFF9397A0.toInt(),
)
private val RankGradientStops = floatArrayOf(
    0f, 0.136f, 0.232f, 0.328f, 0.424f, 0.52f, 0.616f, 0.712f, 0.808f, 0.904f, 1f,
)

/**
 * JioHotstar front end. Mirrors the app's home: the two brand pills, the
 * auto-advancing hero with peeking neighbours, the rails, the floating
 * TV / Movies / Sports switcher and the four-tab bar.
 *
 * Frontend pass: artwork and copy are a fixed sample, and every action is a
 * no-op toast until the data + playback pass.
 */
@Composable
fun HotstarHome(onExit: () -> Unit, onPlayOffline: (String) -> Unit = {}) {
    val context = LocalContext.current
    val coming = {
        Toast.makeText(context, "Coming soon.", Toast.LENGTH_SHORT).show()
    }
    var tab by remember { mutableIntStateOf(0) }
    var detail by remember { mutableStateOf<HsTitle?>(null) }
    var settings by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf<Pair<HsTitle, String>?>(null) }
    // Offline playback stays inside the Hotstar front end: the request id opens
    // Hotstar's own player on the cached copy instead of the Netflix-styled
    // offline player.
    var offlinePlay by remember { mutableStateOf<String?>(null) }
    var continueMenu by remember { mutableStateOf<ContinueEntry?>(null) }
    var downloadsOpen by remember { mutableStateOf(false) }
    var downloadsSeries by remember { mutableStateOf<Pair<String, String>?>(null) }
    var playFromStart by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        ContinueStore.init(context)
        HsRepo.init(context)
        HsRepo.load()
        // Live download progress: Media3's manager updates percent in memory
        // between state callbacks; fold it into the shared state map twice a second.
        while (true) {
            delay(500)
            com.netflix.app.data.OfflineDownloads.refreshLive()
        }
    }

    BackHandler {
        when {
            offlinePlay != null -> offlinePlay = null
            playing != null -> playing = null
            downloadsSeries != null -> downloadsSeries = null
            downloadsOpen -> downloadsOpen = false
            detail != null -> detail = null
            settings -> settings = false
            tab != 0 -> tab = 0
            else -> onExit()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(BgBase)) {
        // Hero geometry measured off the updated JioHotstar hero capture
        // (646 px -> 360 dp): active card 294.8 x 374.8 dp, 20.6 dp left inset.
        val u = maxWidth / 360f
        val cardWidth = u * 294.8f
        val heroHeight = u * 374.8f

        Box(Modifier.fillMaxSize()) {
            val scope = rememberCoroutineScope()
            val open: (HsTitle) -> Unit = { detail = it }
            val play: (HsTitle, String) -> Unit = { item, playId ->
                playFromStart = false
                playing = item to playId
            }
            // "Watch from Beginning": same play id, player told to ignore the
            // saved position and the site's own resume cookie for it.
            val playStart: (HsTitle, String) -> Unit = { item, playId ->
                playFromStart = true
                playing = item to playId
            }
            // Hero "Watch Now" carries the post id; series play the latest
            // episode id from post.php, movies are their own play id.
            val playHero: (HsTitle, String) -> Unit = { item, _ ->
                scope.launch {
                    val show = HsRepo.detail(item.id)
                    val pid = show?.takeIf { it.isSeries }?.episodes?.firstOrNull()?.id ?: item.id
                    playFromStart = false
                    playing = item to pid
                }
            }
            when {
                downloadsSeries != null -> {
                    val (tid, ttitle) = downloadsSeries!!
                    HotstarSeriesDownloadsScreen(
                        titleId = tid,
                        title = ttitle,
                        onBack = { downloadsSeries = null },
                        onPlayOffline = { req -> offlinePlay = req },
                    )
                }
                downloadsOpen -> HotstarDownloadsScreen(
                    onBack = { downloadsOpen = false },
                    onOpenSeries = { tid, ttitle -> downloadsSeries = tid to ttitle },
                    onPlayOffline = onPlayOffline,
                )
                detail != null -> {
                    val d = detail!!
                    // key(id): a related title opens its own page at the top.
                    key(d.id) {
                        DetailScreen(
                            item = d,
                            onBack = { detail = null },
                            onOpen = { detail = it },
                            onPlay = { playId -> play(d, playId) },
                            onPlayFromBeginning = { playId -> playStart(d, playId) },
                            onOpenDownloads = { downloadsOpen = true },
                            coming = coming,
                        )
                    }
                }
                settings -> SettingsScreen(onBack = { settings = false }, coming)
                tab == 2 -> SearchTab(onOpen = open, onPlay = play, coming)
                tab == 3 -> SpaceTab(
                    onOpen = open,
                    onSettings = { settings = true },
                    onOpenDownloads = { downloadsOpen = true },
                    coming = coming,
                )
                else -> HomeContent(cardWidth, heroHeight, open, playHero, { continueMenu = it }, coming)
            }

            // The Downloads pages are pushed full-screen, no tab bar (as on the app).
            if (!downloadsOpen && downloadsSeries == null) {
                Column(Modifier.align(Alignment.BottomCenter)) {
                    // The tab bar stays on the title page, like the app; the
                    // TV/Movies/Sports switcher belongs to the home feed only.
                    if (tab == 0 && detail == null && !settings) {
                        FloatingSwitcher(coming)
                        Spacer(Modifier.height(10.dp))
                    }
                    BottomBar(tab) { newTab ->
                        if (newTab == 1) coming() else {
                            tab = newTab
                            detail = null
                            settings = false
                        }
                    }
                }
            }

            // Continue Watching's ⋮ sheet: dim scrim + bottom dialog over everything.
            continueMenu?.let { entry ->
                ContinueSheet(
                    entry = entry,
                    onDismiss = { continueMenu = null },
                    onDetails = {
                        continueMenu = null
                        detail = HsTitle(entry.itemId, entry.title)
                    },
                    onRemove = {
                        ContinueStore.remove(entry.itemId)
                        continueMenu = null
                    },
                )
            }

            playing?.let { (item, playId) ->
                // key(playId): switching episode restarts the player with a fresh
                // WebView, so the site page reloads for the new play id.
                key(playId) {
                    HotstarPlayer(
                        item = item,
                        playId = playId,
                        episodes = HsRepo.cached(item.id)?.episodes.orEmpty(),
                        startFromBeginning = playFromStart,
                        onPlayEpisode = { next ->
                            playFromStart = false
                            playing = item to next
                        },
                        onPlayTitle = { next, nextId ->
                            playFromStart = false
                            playing = next to nextId
                        },
                        onExit = { playing = null },
                        onOpenDownloads = {
                            playing = null
                            downloadsOpen = true
                        },
                    )
                }
            }

            offlinePlay?.let { req ->
                val meta = remember(req) {
                    val d = OfflineDownloads.get(req) ?: run {
                        OfflineDownloads.refresh()
                        OfflineDownloads.get(req)
                    }
                    d?.let { DownloadMeta.from(it.request.data.toString(Charsets.UTF_8)) }
                }
                if (meta != null) {
                    key(req) {
                        HotstarPlayer(
                            item = HsTitle(meta.titleId.ifBlank { meta.playId }, meta.title.ifBlank { "Downloaded" }),
                            playId = meta.playId,
                            offlineRequestId = req,
                            onExit = { offlinePlay = null },
                            onOpenDownloads = { offlinePlay = null },
                        )
                    }
                } else {
                    LaunchedEffect(req) { offlinePlay = null }
                }
            }
        }
    }
}

@Composable
private fun HomeContent(
    cardWidth: Dp,
    heroHeight: Dp,
    onOpen: (HsTitle) -> Unit,
    onPlay: (HsTitle, String) -> Unit,
    onContinueMenu: (ContinueEntry) -> Unit,
    coming: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val loading = HsRepo.loading.value
    val error = HsRepo.error.value
    val hero = HsRepo.hero
    val rows = HsRepo.rows
    val top = HsRepo.topSearches
    val watching = ContinueStore.entries
    val profileName = com.netflix.app.data.AppState.profile.value?.name
        ?: com.netflix.app.data.Repository.profiles.firstOrNull()?.name
        ?: "You"

    Box(Modifier.fillMaxSize()) {
        // The app's header glow: blue at the left edge, plum in the middle,
        // near-black at the right, faded into the base colour by ~230 dp.
        Box(
            Modifier.fillMaxWidth().height(230.dp).background(
                Brush.horizontalGradient(
                    0f to TopBlue,
                    0.42f to TopPlum,
                    0.72f to Color(0xFF1A1220),
                    1f to TopInk,
                ),
            ),
        )
        Box(
            Modifier.fillMaxWidth().height(230.dp).background(
                Brush.verticalGradient(
                    0f to Color(0x000F1014),
                    0.40f to Color(0x000F1014),
                    1f to BgBase,
                ),
            ),
        )

        if (hero.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(top = 260.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (loading) {
                    CircularProgressIndicator(color = Color(0xFF2E7BFF))
                } else {
                    Text(error ?: "Couldn't load Hotstar", color = TextDim, fontSize = 15.sp)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Retry",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .clickable { scope.launch { HsRepo.load(true) } }
                            .padding(horizontal = 26.dp, vertical = 10.dp),
                    )
                }
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 168.dp),
            ) {
                item {
                    Spacer(Modifier.statusBarsPadding().height(2.dp))
                    BrandPills(coming)
                }
                item { ForYouHeader(coming) }
                item { HeroDeck(hero, cardWidth, heroHeight, onOpen, onPlay) }
                if (watching.isNotEmpty()) {
                    item(key = "continue") {
                        ContinueWatchingSection(
                            profileName = profileName,
                            entries = watching,
                            onPlay = { e -> onPlay(HsTitle(e.itemId, e.title), e.playId) },
                            onMenu = onContinueMenu,
                        )
                    }
                }
                rows.firstOrNull()?.let { first ->
                    item { Rail(first.title, first.items, onOpen) }
                }
                val featured = top.getOrNull(6) ?: top.lastOrNull()
                if (featured != null) item { WideBanner(featured, onOpen) }
                if (top.isNotEmpty()) item { Top10Rail(top.take(10), onOpen) }
                items(rows.drop(1)) { row ->
                    Rail(row.title, row.items, onOpen)
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }

        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(78.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xE60B0A1E), Color(0x990B0A1E), Color(0x000B0A1E)),
                    ),
                ),
        )
    }
}

// ------------------------------------------------------------------ brand pills

@Composable
private fun BrandPills(onClick: () -> Unit) {
    // Traced from the real app (1080 px @ 420 dpi): 54 dp pills, 12 dp side
    // margins, 12 dp gap, 16 dp corner radius. Wordmarks and stars are the
    // real outlines (HotstarGlyphs.kt), not font text.
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.weight(1f).height(54.dp).clip(shape).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                // Fill: mid-row gradient sampled across the real pill (blue ->
                // violet -> magenta), then darkened toward the top/bottom edges.
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to Color(0xFF0B5098),
                        0.14f to Color(0xFF0C56A0),
                        0.30f to Color(0xFF2047A0),
                        0.46f to Color(0xFF413397),
                        0.63f to Color(0xFF5B248A),
                        0.79f to Color(0xFF6E1A7E),
                        0.88f to Color(0xFF761577),
                        1f to Color(0xFF5F1660),
                    ),
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color(0x290A0620),
                        0.32f to Color(0x000A0620),
                        0.62f to Color(0x000A0620),
                        1f to Color(0x330A0620),
                    ),
                )
                // Border hairline: cyan-blue -> violet -> pink. Inset by half the
                // stroke so the clip does not eat the outer half of the line.
                val hair = 1.15.dp.toPx()
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        0f to Color(0xFF1390FC),
                        0.18f to Color(0xFF1080EA),
                        0.42f to Color(0xFF0A68CD),
                        0.55f to Color(0xFF1D57BC),
                        0.67f to Color(0xFF5440A5),
                        0.79f to Color(0xFF8C298E),
                        0.91f to Color(0xFFC31177),
                        1f to Color(0xFFE1056B),
                    ),
                    topLeft = Offset(hair / 2f, hair / 2f),
                    size = Size(w - hair, h - hair),
                    cornerRadius = CornerRadius(16.dp.toPx() - hair / 2f),
                    style = Stroke(width = hair),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandShape(BrandArt.StarLeft, Modifier.size(width = 28.6.dp, height = 25.2.dp))
                Spacer(Modifier.width(0.4.dp))
                BrandShape(BrandArt.WordJioHotstar, Modifier.size(width = 93.3.dp, height = 15.2.dp))
            }
        }

        Box(
            Modifier.weight(1f).height(54.dp).clip(shape).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.matchParentSize()) {
                // Pink -> red -> orange -> amber -> lime, sampled across the real pill.
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to Color(0xFFFE006B),
                        0.10f to Color(0xFFFF0058),
                        0.23f to Color(0xFFFF001B),
                        0.33f to Color(0xFFFF1400),
                        0.46f to Color(0xFFFF4100),
                        0.58f to Color(0xFFFE6100),
                        0.70f to Color(0xFFFF7D00),
                        0.83f to Color(0xFFFD9900),
                        0.93f to Color(0xFFFFB400),
                        0.97f to Color(0xFFF5C300),
                        0.985f to Color(0xFFB5DA00),
                        1f to Color(0xFF5BF100),
                    ),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                BrandShape(BrandArt.StarRight, Modifier.size(width = 28.6.dp, height = 25.2.dp))
                Spacer(Modifier.width(3.dp))
                BrandShape(BrandArt.WordTadka, Modifier.size(width = 76.2.dp, height = 17.5.dp))
            }
        }
    }
}

@Composable
private fun ForYouHeader(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("For You", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        BrandShape(
            SoulIcons.ChromecastLine,
            Modifier.size(width = 26.dp, height = 20.dp).clickable(onClick = onClick),
            tint = Color(0xFFD8DCE8),
        )
    }
}

// --------------------------------------------------------------------- hero deck

/**
 * Slot geometry for the fanned hero deck. Depths -2..3 in baseline dp on a
 * 360 dp screen, measured from the updated JioHotstar capture:
 * active card [20.6..315.4] x [0..374.8] dp with 22 dp corners; two cards fan
 * behind on the right (heights 353.5 / 333.4 dp, 16 dp corners, right edges
 * 328.2 / 342.5 dp) and the previous card peeks 7.2 dp on the left.
 */
private data class DeckLayer(
    val item: Int,
    val d: Int,
    val xPx: Int,
    val yPx: Int,
    val w: Dp,
    val h: Dp,
    val corner: Dp,
    val chrome: Float,
    val score: Float,
)

private val HeroDeckLeft = floatArrayOf(-273.7f, -272.1f, 20.6f, 50.15f, 80.25f, 125.4f)
private val HeroDeckTop = floatArrayOf(15.9f, 5.9f, 0f, 10.65f, 20.7f, 30.65f)
private val HeroDeckW = floatArrayOf(269.7f, 285.5f, 294.8f, 278.05f, 262.25f, 246.6f)
private val HeroDeckH = floatArrayOf(343.0f, 363.0f, 374.8f, 353.5f, 333.4f, 313.5f)
private val HeroDeckR = floatArrayOf(16f, 11.2f, 22f, 15.6f, 16f, 16f)

/** Linear interpolation across the measured depth slots (index 0 = depth -2). */
private fun heroSlot(depth: Float, values: FloatArray): Float {
    val d = depth.coerceIn(-2f, 3f)
    val i0 = kotlin.math.floor(d.toDouble()).toInt().coerceIn(-2, 2)
    val t = d - i0
    return values[i0 + 2] + (values[i0 + 3] - values[i0 + 2]) * t
}

/**
 * The hero is a deck, not a rail: the active card sits on top with the next
 * cards fanned behind it and the previous card peeking from the left. Dragging
 * (or the 6 s timer) eases the whole fan one slot forward; slots interpolate
 * continuously so geometry morphs between the measured positions.
 */
@Composable
private fun HeroDeck(pages: List<HsTitle>, cardWidth: Dp, heroHeight: Dp, onOpen: (HsTitle) -> Unit, onPlay: (HsTitle, String) -> Unit) {
    val density = LocalDensity.current
    val widthPx = with(density) { cardWidth.toPx() }
    val u = cardWidth.value / 294.8f
    val scope = rememberCoroutineScope()

    var index by remember { mutableIntStateOf(0) }
    var drag by remember { mutableFloatStateOf(0f) }   // -1..1, negative = forward
    var dragging by remember { mutableStateOf(false) }
    var animating by remember { mutableStateOf(false) }

    suspend fun settle(target: Float) {
        animating = true
        val auto = abs(target) >= 1f && !dragging
        androidx.compose.animation.core.animate(
            initialValue = drag,
            targetValue = target,
            animationSpec = tween(if (auto) 800 else 380, easing = FastOutSlowInEasing),
        ) { value, _ -> drag = value }
        if (target != 0f) {
            index = (index - target.toInt() + pages.size) % pages.size
            drag = 0f
        }
        animating = false
    }

    // Hold 6 s, glide 800 ms; a touch restarts the clock.
    LaunchedEffect(index, dragging) {
        if (dragging) return@LaunchedEffect
        delay(6_000)
        if (!dragging && !animating) scope.launch { settle(-1f) }
    }

    Box(
        Modifier
            .fillMaxWidth()
            .height(heroHeight)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = {
                        dragging = false
                        val target = when {
                            drag < -0.16f -> -1f
                            drag > 0.16f -> 1f
                            else -> 0f
                        }
                        scope.launch { settle(target) }
                    },
                    onDragCancel = {
                        dragging = false
                        scope.launch { settle(0f) }
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        drag = (drag + amount / widthPx).coerceIn(-1f, 1f)
                    },
                )
            },
    ) {
        val n = pages.size
        val layers = ArrayList<DeckLayer>(6)
        for (d in -2..3) {
            if (n < 6 && abs(d) >= n) continue
            val item = ((index + d) % n + n) % n
            val depth = d + drag
            val x = heroSlot(depth, HeroDeckLeft) * u
            val y = heroSlot(depth, HeroDeckTop) * u
            val w = heroSlot(depth, HeroDeckW) * u
            val h = heroSlot(depth, HeroDeckH) * u
            val r = heroSlot(depth, HeroDeckR) * u
            layers += DeckLayer(
                item = item,
                d = d,
                xPx = with(density) { x.dp.roundToPx() },
                yPx = with(density) { y.dp.roundToPx() },
                w = w.dp,
                h = h.dp,
                corner = r.dp,
                chrome = (1f - abs(depth)).coerceIn(0f, 1f),
                score = abs(depth),
            )
        }
        // Farthest layers first; on a tie the outgoing card keeps the top edge.
        layers.sortWith(compareByDescending<DeckLayer> { it.score }.thenByDescending { it.d })
        layers.forEach { layer ->
            Box(
                Modifier
                    .offset { IntOffset(layer.xPx, layer.yPx) }
                    .width(layer.w)
                    .height(layer.h),
            ) {
                HeroCard(
                    pages[layer.item],
                    corner = layer.corner,
                    chromeAlpha = layer.chrome,
                    onClick = { onOpen(pages[layer.item]) },
                    onPlay = { onPlay(pages[layer.item], pages[layer.item].id) },
                )
            }
        }
    }
}

@Composable
private fun HeroCard(
    item: HsTitle,
    corner: Dp = 24.dp,
    chromeAlpha: Float = 1f,
    onClick: () -> Unit,
    onPlay: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize()
            .clip(RoundedCornerShape(corner))
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = item.poster(),
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0x00000000),
                    0.52f to Color(0x1A000000),
                    0.78f to Color(0xB305050C),
                    1f to Color(0xFF05050C),
                ),
            ),
        )
        item.badge?.let { badge ->
            Row(
                Modifier.align(Alignment.TopStart).padding(14.dp).alpha(chromeAlpha)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x99000000))
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(14.dp).clip(CircleShape)
                        .background(Color(0xFFE5B96A)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("?", color = Color(0xFF2A1B00), fontSize = 9.sp)
                }
                Spacer(Modifier.width(7.dp))
                Text(badge, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }

        // Updated JioHotstar hero chrome, measured from the real app capture:
        // meta line bottom-left; bottom-right stacks two 40 dp frosted-glass
        // circles with a 7 dp gap — watchlist (white check when saved, plus
        // otherwise) above play (milky white glass, dark rounded triangle).
        Text(
            item.meta,
            color = Color(0xFFD5D9E6),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 64.dp, bottom = 13.dp)
                .alpha(chromeAlpha),
        )
        val inList = HsRepo.watchlisted(item.id)
        Column(
            Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 7.dp).alpha(chromeAlpha),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(Color(0x17FFFFFF), Color(0x2BFFFFFF))))
                    .border(
                        1.dp,
                        Brush.verticalGradient(listOf(Color(0x8CFFFFFF), Color(0x33FFFFFF), Color(0x14FFFFFF))),
                        CircleShape,
                    )
                    .clickable { HsRepo.toggleWatchlist(item.id) },
                contentAlignment = Alignment.Center,
            ) {
                if (inList) HeroCheckGlyph(Modifier.size(width = 12.dp, height = 10.dp))
                else HeroPlusGlyph(Modifier.size(14.dp))
            }
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x99E6ECF7), Color(0xB0E8EDF8), Color(0xC9E8EDF8)),
                        ),
                    )
                    .border(
                        1.dp,
                        Brush.verticalGradient(listOf(Color(0xD9FFFFFF), Color(0x80FFFFFF))),
                        CircleShape,
                    )
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center,
            ) {
                HeroPlayGlyph(Modifier.size(40.dp))
            }
        }
    }
}

/** White rounded check mark for the hero's watchlist glass circle (traced 10 x 7.4 dp ink). */
@Composable
private fun HeroCheckGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.9.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.12f, h * 0.55f)
            lineTo(w * 0.38f, h * 0.82f)
            lineTo(w * 0.86f, h * 0.16f)
        }
        drawPath(p, Color.White, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** White plus for the hero's watchlist glass circle when the title is not saved. */
@Composable
private fun HeroPlusGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 2.dp.toPx()
        drawLine(Color.White, Offset(w * 0.5f, h * 0.1f), Offset(w * 0.5f, h * 0.9f), stroke, StrokeCap.Round)
        drawLine(Color.White, Offset(w * 0.1f, h * 0.5f), Offset(w * 0.9f, h * 0.5f), stroke, StrokeCap.Round)
    }
}

/** Dark rounded play triangle inside the hero's frosted play circle (9 x 10.6 dp ink, +1 dp right). */
@Composable
private fun HeroPlayGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val u = s / 40f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val tri = Path().apply {
            moveTo(cx - 3.3f * u, cy - 4.8f * u)
            lineTo(cx + 5.6f * u, cy + 0.4f * u)
            lineTo(cx - 3.3f * u, cy + 5.6f * u)
            close()
        }
        val ink = Color(0xFF0D0E13)
        drawPath(tri, ink)
        drawPath(tri, ink, style = Stroke(width = 2.0f * u, join = StrokeJoin.Round))
    }
}

// ------------------------------------------------------------------------- rails

@Composable
private fun Rail(
    title: String,
    items: List<HsTitle>,
    onOpen: (HsTitle) -> Unit,
    cardWidthDp: Dp = 142.dp,
    ratio: Float = 0.72f,
    showHeader: Boolean = true,
) {
    if (showHeader) {
        // Real section heading: Inter SemiBold, 34 px cap height (17.7 sp),
        // #E1E6F0, ink starting 32 px in; 90 px below the previous card row and
        // 36 px above this row's cards.
        Text(
            title,
            color = HsHeading,
            fontSize = 17.7.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = HsInter,
            modifier = Modifier.padding(start = 12.2.dp, top = 28.8.dp, bottom = 8.2.dp),
        )
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(items, key = { it.id }) { item ->
            Box(
                Modifier.width(cardWidthDp).aspectRatio(ratio)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF12162A))
                    .clickable { onOpen(item) },
            ) {
                AsyncImage(
                    model = item.poster(),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun Top10Rail(items: List<HsTitle>, onOpen: (HsTitle) -> Unit) {
    // Title row: Inter SemiBold 17.7 sp #E1E6F0 — 476 px ink width and 34 px cap
    // height on the original — plus the thin right chevron (17 x 31 px ink,
    // 54 px from the right edge). Cap top sits 80 px above the chips, chips
    // 42 px above the posters.
    Row(
        Modifier.fillMaxWidth().padding(start = 12.2.dp, end = 20.2.dp, top = 10.4.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Top 10 in India Today",
            color = HsHeading,
            fontSize = 17.7.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = HsInter,
            letterSpacing = 0.3.sp,
        )
        Spacer(Modifier.weight(1f))
        Canvas(Modifier.size(width = 6.9.dp, height = 11.8.dp)) {
            val st = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val inset = 0.8.dp.toPx()
            val p = Path().apply {
                moveTo(inset, inset)
                lineTo(size.width - inset, size.height / 2f)
                lineTo(inset, size.height - inset)
            }
            drawPath(p, HsHeading, style = st)
        }
    }
    ChipRow(Top10Languages)
    Spacer(Modifier.height(16.dp))
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.2.dp),
        horizontalArrangement = Arrangement.spacedBy(TopCellGap),
    ) {
        itemsIndexed(items, key = { _, it -> it.id }) { index, item ->
            TopRankCell(index + 1, item, onOpen)
        }
    }
}

/**
 * One Top 10 card: 125 x 166.86 dp poster (3.8 dp radius) with a 22.5 dp number
 * zone to its left (cell 147.4 dp). The rank numeral is drawn OVER the poster's
 * bottom-left corner — Inter SemiBold ~63 sp with a 1.7 dp embolden stroke (the
 * app ships no bold face) and the measured #F7F7F8 -> #9397A0 vertical gradient.
 * Ink targets from the original: single digits start 19 px into the cell,
 * "10" has '1' ink at 0 px and '0' ink at 67 px; the digits stand on the
 * poster's bottom edge.
 */
@Composable
private fun TopRankCell(rank: Int, item: HsTitle, onOpen: (HsTitle) -> Unit) {
    val context = LocalContext.current
    Box(
        Modifier.width(TopCellW).height(TopPosterH).clickable { onOpen(item) },
    ) {
        Box(
            Modifier.align(Alignment.TopEnd).width(TopPosterW).height(TopPosterH)
                .clip(RoundedCornerShape(TopPosterRadius)).background(Color(0xFF12162A)),
        ) {
            AsyncImage(
                model = item.poster(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Canvas(Modifier.matchParentSize()) {
            val label = rank.toString()
            val inkBottom = size.height - 0.76.dp.toPx() // ink ends 2 px above the poster edge
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                typeface = context.resources.getFont(R.font.inter_semibold)
                textSize = 63.7.sp.toPx()
                style = android.graphics.Paint.Style.FILL_AND_STROKE
                strokeWidth = 1.7.dp.toPx()
                strokeJoin = android.graphics.Paint.Join.ROUND
                shader = android.graphics.LinearGradient(
                    0f, inkBottom - 47.6.dp.toPx(), 0f, inkBottom,
                    RankGradientColors, RankGradientStops,
                    android.graphics.Shader.TileMode.CLAMP,
                )
            }
            val half = paint.strokeWidth / 2f
            val bounds = android.graphics.Rect()
            val targets = if (label.length == 1) {
                floatArrayOf(7.05.dp.toPx())                       // ink starts 19 px into the cell
            } else {
                floatArrayOf(0f, 25.14.dp.toPx())                  // '1' at 0 px, '0' ink at 67 px
            }
            val native = drawContext.canvas.nativeCanvas
            // Shared baseline: flat digits ('1', '2') stand on inkBottom, round
            // digits ('0', '3', '6', '8', '9') keep their natural overshoot.
            val baseline = inkBottom - half
            for (i in label.indices) {
                val ch = label.substring(i, i + 1)
                paint.getTextBounds(ch, 0, 1, bounds)
                // getTextBounds is the glyph outline; the centred embolden stroke
                // adds half its width on every side.
                val x = targets[i] - bounds.left + half
                native.drawText(ch, x, baseline, paint)
            }
        }
    }
}

@Composable
private fun WideBanner(item: HsTitle, onOpen: (HsTitle) -> Unit) {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp)
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onOpen(item) },
    ) {
        AsyncImage(
            model = item.wide(),
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.4f to Color(0x00000000),
                    1f to Color(0xCC05050C),
                ),
            ),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
            Text(
                "JioHotstar Specials",
                color = Color(0xFFE7C97E),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
            )
            Text(
                item.title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(item.meta, color = TextDim, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ChipRow(labels: List<String>, topPadding: Dp = 0.dp) {
    // Real language chips: 95 px tall (36.2 dp), 16 px radius (6.1 dp), 21 px
    // gap (8 dp), 32 px left inset (12.2 dp), 35 px side padding (13.3 dp),
    // 3 px border (1.14 dp). Selected: #222326 fill / #707A94 border / #E1E6F0
    // text; rest: #16181F / #202228 / #8F98B2. Inter Medium 35 px (13.3 sp).
    var selected by remember { mutableIntStateOf(0) }
    LazyRow(
        modifier = Modifier.padding(top = topPadding),
        contentPadding = PaddingValues(start = 12.2.dp, end = 12.2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(labels) { index, label ->
            val active = index == selected
            val shape = RoundedCornerShape(6.1.dp)
            Box(
                Modifier.height(36.2.dp)
                    .clip(shape)
                    .background(if (active) Color(0xFF222326) else Color(0xFF16181F))
                    .border(1.14.dp, if (active) Color(0xFF707A94) else Color(0xFF202228), shape)
                    .clickable { selected = index }
                    .padding(horizontal = 12.3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (active) HsHeading else Color(0xFF8F98B2),
                    fontSize = 14.0.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = HsInter,
                )
            }
        }
    }
}

// --------------------------------------------------------------- bottom chrome

@Composable
private fun FloatingSwitcher(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.height(46.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF1C2545), Color(0xFF343569), Color(0xFF6E2F6B)),
                    ),
                )
                .border(1.dp, Color(0x1FFFFFFF), CircleShape)
                .clickable(onClick = onClick)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("TV", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            SwitchDivider()
            Text("Movies", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            SwitchDivider()
            Text("Sports", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Filled.KeyboardArrowUp, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.size(46.dp).clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0C4378), Color(0xFF2A4A96), Color(0xFF7A2A78)),
                    ),
                )
                .border(1.dp, Color(0x22FFFFFF), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.Mic, "Voice", tint = Color.White, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun SwitchDivider() {
    Box(
        Modifier.padding(horizontal = 12.dp).width(1.dp).height(16.dp)
            .background(Color(0x33FFFFFF)),
    )
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val profile = com.netflix.app.data.AppState.profile.value
        ?: com.netflix.app.data.Repository.profiles.firstOrNull()
    // The bright segment of the top hairline follows the selected tab.
    val highlight by animateFloatAsState(
        targetValue = selected.toFloat(),
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "navHighlight",
    )
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth()) {
        // The bar's top edge is a shallow arch. The hairline's bright cyan-blue
        // segment sits over the selected tab and slides there when the tab
        // changes; the rest of the stroke stays a dim navy baseline.
        Box(Modifier.fillMaxWidth().height(20.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                // One continuous scrim: 44 dp lead above the bar plus the arch's
                // own head, ending in solid BgBase at the arch base. Drawn outside
                // the 20 dp box upward (composables don't clip by default) so the
                // layout height stays the same; previously a separate 44 dp fade
                // stopped at the box top and left the arch head transparent — the
                // bright poster strip / seam across the bar when content scrolled
                // behind it.
                val lead = 44.dp.toPx()
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color(0x000F1014),
                            0.4125f to Color(0x990F1014),
                            0.6875f to BgBase,
                            1f to BgBase,
                        ),
                        startY = -lead,
                        endY = h,
                    ),
                    topLeft = Offset(0f, -lead),
                    size = Size(w, lead + h),
                )
                val edgeY = h - 2.dp.toPx()
                val rise = 6.dp.toPx()
                val ctrlY = edgeY - rise / 0.75f
                val curve = Path().apply {
                    moveTo(0f, edgeY)
                    cubicTo(w * 0.32f, ctrlY, w * 0.80f, ctrlY, w, edgeY)
                }
                val fill = Path().apply {
                    addPath(curve)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(fill, BgBase)
                // Slot centres mirror the 26 dp-inset, equal-weight tab row.
                val pad = 26.dp.toPx()
                val slot = (w - 2f * pad) / 4f
                val cx = pad + (highlight + 0.5f) * slot
                val sigma = w * 0.162f
                val steps = 24
                val lineStops = Array(steps + 1) { i ->
                    val f = i / steps.toFloat()
                    val d = (f * w - cx) / sigma
                    val a = kotlin.math.exp(-d * d).toFloat()
                    f to lerp(Color(0xFF0F1D2C), Color(0xFF1389F0), a)
                }
                val glowStops = Array(steps + 1) { i ->
                    val f = i / steps.toFloat()
                    val d = (f * w - cx) / sigma
                    val a = kotlin.math.exp(-d * d).toFloat()
                    f to lerp(Color(0x000F1D2C), Color(0x1F1389F0), a)
                }
                // Soft halo under the bright segment, then the hairline itself.
                drawPath(
                    path = curve,
                    brush = Brush.horizontalGradient(colorStops = glowStops, startX = 0f, endX = w),
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                )
                drawPath(
                    path = curve,
                    brush = Brush.horizontalGradient(colorStops = lineStops, startX = 0f, endX = w),
                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
        Row(
            // 26 dp side insets: the four slots sit at ~70 / 160 / 250 / 340 dp,
            // the spacing the app's tab bar uses.
            Modifier.fillMaxWidth().background(BgBase).navigationBarsPadding()
                .padding(start = 26.dp, end = 26.dp, top = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavSlot(0, selected, "Home", onSelect, Modifier.weight(1f)) { active ->
                BrandShape(
                    BrandArt.StarNav,
                    Modifier.size(width = 24.dp, height = 21.7.dp),
                    tint = if (active) Color.White else NavTint,
                )
            }
            NavSlot(1, selected, "Flips", onSelect, Modifier.weight(1f)) { active ->
                BrandShape(
                    if (active) SoulIcons.FlipsFill else SoulIcons.FlipsLine,
                    Modifier.size(width = 13.5.dp, height = 19.8.dp),
                    tint = if (active) Color.White else NavTint,
                )
            }
            NavSlot(2, selected, "Search", onSelect, Modifier.weight(1f)) { active ->
                BrandShape(
                    SoulIcons.HsSearchLine,
                    Modifier.size(19.dp),
                    tint = if (active) Color.White else NavTint,
                )
            }
            NavSlot(3, selected, "My Space", onSelect, Modifier.weight(1f)) {
                if (profile != null) {
                    com.netflix.app.ui.components.ProfileAvatar(profile, 23.dp, corner = 11.5.dp)
                } else {
                    Icon(Icons.Outlined.Person, "My Space", tint = NavTint, modifier = Modifier.size(24.dp))
                }
            }
        }
        }
    }
}

@Composable
private fun NavSlot(
    index: Int,
    selected: Int,
    label: String,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Boolean) -> Unit,
) {
    val active = selected == index
    // Fixed-height slot so the four icons share one baseline; the selected
    // icon rides slightly higher with its label tucked underneath, as on the app.
    Box(
        modifier.clickable { onSelect(index) }.height(50.dp),
    ) {
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(30.dp)
                .offset(y = if (active) (-2.5).dp else 3.4.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (active) {
                // Soft blue halo behind the selected icon, as on the real tabs.
                Box(
                    Modifier.offset(y = 2.dp).size(width = 66.dp, height = 46.dp).background(
                        Brush.radialGradient(
                            colorStops = arrayOf(
                                0f to Color(0xFF213A54),
                                0.42f to Color(0xFF1B3046),
                                0.70f to Color(0xFF131D2A),
                                1f to Color(0x000F1014),
                            ),
                        ),
                    ),
                )
            }
            icon(active)
        }
        if (active) {
            Text(
                label,
                color = Color.White,
                fontSize = 11.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.TopCenter).offset(y = 28.5.dp),
            )
        }
    }
}

// ------------------------------------------------------------ continue watching

@Composable
private fun ContinueWatchingSection(
    profileName: String,
    entries: List<ContinueEntry>,
    onPlay: (ContinueEntry) -> Unit,
    onMenu: (ContinueEntry) -> Unit,
) {
    Text(
        "Continue Watching for $profileName",
        color = Color.White,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 12.dp, top = 22.dp, bottom = 12.dp),
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        items(entries, key = { it.itemId }) { entry ->
            ContinueCard(entry, onClick = { onPlay(entry) }, onMenu = { onMenu(entry) })
        }
    }
}

@Composable
private fun ContinueCard(entry: ContinueEntry, onClick: () -> Unit, onMenu: () -> Unit) {
    // The app's Continue Watching card: 190 dp wide (16:9 art), ~5 dp between cards.
    Column(Modifier.width(190.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF15161A))
                .clickable(onClick = onClick),
        ) {
            AsyncImage(
                model = HsTitle(entry.itemId, entry.title).hover(),
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Icon(
                AppIcons.Play,
                null,
                tint = Color.White,
                modifier = Modifier.align(Alignment.BottomStart)
                    .padding(start = 10.dp, bottom = 14.dp).size(20.dp),
            )
            // Played-so-far bar along the bottom edge of the art.
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp)
                    .background(Color(0x66FFFFFF)),
            ) {
                Box(Modifier.fillMaxWidth(entry.fraction).height(4.dp).background(Color(0xFF2F8BFF)))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(
                    continueTitle(entry),
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    timeLeft(entry.duration - entry.position),
                    color = TextDim,
                    fontSize = 13.sp,
                )
            }
            Box(
                Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onMenu),
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcons.More, "Options", tint = Color(0xFFC3C8D4), modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun BoxScope.ContinueSheet(
    entry: ContinueEntry,
    onDismiss: () -> Unit,
    onDetails: () -> Unit,
    onRemove: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color(0x99000000)).clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
        ) { onDismiss() },
    )
    Column(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(Color(0xFF16181E))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {}
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 20.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                entry.title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                AppIcons.Close,
                "Close",
                tint = Color(0xFFC3C8D4),
                modifier = Modifier.size(24.dp).clip(CircleShape).clickable(onClick = onDismiss).padding(2.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF262932)))
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onDetails)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.Info, null, tint = Color.White, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(16.dp))
            Text("View More Details", color = Color.White, fontSize = 16.sp)
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onRemove)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.Close, null, tint = Color.White, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(16.dp))
            Text("Remove from Continue Watching", color = Color.White, fontSize = 16.sp)
        }
        Spacer(Modifier.height(18.dp))
    }
}

/** Card title line: the movie's name, or `S1 E5 · 18 Dec` for an episode. */
private fun continueTitle(entry: ContinueEntry): String {
    if (entry.season <= 0) return entry.title
    val day = shortDate(entry.date)
    return "S${entry.season} E${entry.episode}" + (if (day.isNotBlank()) " · $day" else "")
}

/** "6 Sep 2026" → "6 Sep" as the Continue Watching card shows it. */
private fun shortDate(date: String): String =
    date.trim().split(' ').filter { it.isNotBlank() }.take(2).joinToString(" ")

private fun timeLeft(seconds: Float): String {
    val mins = kotlin.math.ceil((seconds.coerceAtLeast(0f) / 60f).toDouble()).toInt().coerceAtLeast(1)
    val h = mins / 60
    val m = mins % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m left"
        h > 0 -> "${h}h left"
        else -> "${m}m left"
    }
}
