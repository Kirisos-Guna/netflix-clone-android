package com.netflix.app.hotstar.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
private val NavTint = Color(0xFF9AA3B5)
private val HsLanguages = listOf("All", "Hindi", "English", "Tamil", "Telugu", "Malayalam")
private val HsGenres = listOf("All", "Romance", "Drama", "Thriller", "Horror", "Comedy")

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
        // 85% of the viewport, so the next card peeks about 38 dp, as on the app.
        val cardWidth = maxWidth * 0.85f
        val heroHeight = cardWidth * 1.37f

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
                        onPlayOffline = onPlayOffline,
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
                tab == 3 -> SpaceTab(onOpen = open, onSettings = { settings = true }, coming)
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
                    )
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
                    Spacer(Modifier.statusBarsPadding().height(8.dp))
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
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val shape = RoundedCornerShape(28.dp)
        Row(
            Modifier
                .weight(1f)
                .height(54.dp)
                .background(Color(0xFF0D0B22), shape)
                .border(
                    1.4.dp,
                    Brush.linearGradient(
                        listOf(Color(0xFF2E6BFF), Color(0xFF9B3BFF), Color(0xFFE5489B)),
                    ),
                    shape,
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HotstarStar(Modifier.size(22.dp))
            Spacer(Modifier.width(9.dp))
            Text("JioHotstar", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        }

        Row(
            Modifier
                .weight(1f)
                .height(54.dp)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFFFF4B2B), Color(0xFFFF2E63), Color(0xFFFFB021)),
                    ),
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            HotstarStar(Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                "TADKA",
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                letterSpacing = 1.sp,
            )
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
        Icon(
            AppIcons.Cast,
            "Cast",
            tint = Color(0xFFD8DCE8),
            modifier = Modifier.size(26.dp).clickable(onClick = onClick),
        )
    }
}

// --------------------------------------------------------------------- hero deck

private data class DeckLayer(val item: Int, val x: Float, val y: Float, val z: Int)

/**
 * The hero is a deck, not a rail: the active card sits on top with the next two
 * cards fanned out behind it (16 dp right, 8 dp down each), exactly as the app
 * stacks them. Dragging pulls the top card away and the deck steps forward.
 */
@Composable
private fun HeroDeck(pages: List<HsTitle>, cardWidth: Dp, heroHeight: Dp, onOpen: (HsTitle) -> Unit, onPlay: (HsTitle, String) -> Unit) {
    val density = LocalDensity.current
    val widthPx = with(density) { cardWidth.toPx() }
    val stepX = with(density) { 16.dp.toPx() }
    val stepY = with(density) { 8.dp.toPx() }
    val inset = with(density) { 16.dp.toPx() }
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
        val f = abs(drag)
        val forward = drag <= 0f
        // A loop of cards: the one just passed peeks from the left showing its
        // right edge, the next ones fan out to the right, and the index wraps.
        val layers = ArrayList<DeckLayer>(6)
        if (forward) {
            layers += DeckLayer(index, inset - f * widthPx, f * stepY, 0)
            for (k in 1..3) {
                layers += DeckLayer(
                    (index + k) % n,
                    inset + (k - f) * stepX,
                    (k - f) * stepY,
                    k,
                )
            }
            layers += DeckLayer(
                (index - 1 + n) % n,
                inset - widthPx - f * stepX,
                (1f + f) * stepY,
                1,
            )
        } else {
            layers += DeckLayer(
                (index - 1 + n) % n,
                inset - widthPx * (1f - f),
                (1f - f) * stepY,
                0,
            )
            layers += DeckLayer(index, inset + f * stepX, f * stepY, 1)
            for (k in 1..2) {
                layers += DeckLayer(
                    (index + k) % n,
                    inset + (k + f) * stepX,
                    (k + f) * stepY,
                    k + 1,
                )
            }
            layers += DeckLayer(
                (index - 2 + n) % n,
                inset - widthPx - (1f - f) * stepX,
                (2f - f) * stepY,
                2,
            )
        }
        layers.sortedByDescending { it.z }.forEach { layer ->
            Box(
                Modifier
                    .offset { IntOffset(layer.x.roundToInt(), layer.y.roundToInt()) }
                    .width(cardWidth)
                    .height(heroHeight),
            ) {
                HeroCard(pages[layer.item], onClick = { onOpen(pages[layer.item]) }, onPlay = { onPlay(pages[layer.item], pages[layer.item].id) })
            }
        }
    }
}

@Composable
private fun HeroCard(item: HsTitle, onClick: () -> Unit, onPlay: () -> Unit) {
    Box(
        Modifier.fillMaxSize()
            .clip(RoundedCornerShape(24.dp))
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
                Modifier.align(Alignment.TopStart).padding(14.dp)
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

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(14.dp)) {
            Text(
                item.meta,
                color = Color(0xFFD5D9E6),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(10.dp))
                        .background(Color(0x66000000))
                        .border(1.dp, Color(0x26FFFFFF), RoundedCornerShape(10.dp))
                        .clickable(onClick = onPlay),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(AppIcons.Play, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Watch Now", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.size(42.dp).clip(CircleShape)
                        .background(Color(0x66000000))
                        .border(1.dp, Color(0x33FFFFFF), CircleShape)
                        .clickable(onClick = onClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.Add, "Add to watchlist", tint = Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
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
        Text(
            title,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, top = 22.dp, bottom = 10.dp),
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
    Text(
        "Top 10 in India Today",
        color = Color.White,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 16.dp, top = 22.dp, bottom = 10.dp),
    )
    ChipRow(HsLanguages, topPadding = 0.dp)
    Spacer(Modifier.height(12.dp))
    LazyRow(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(items, key = { _, it -> it.id }) { index, item ->
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "${index + 1}",
                    color = Color.White,
                    fontSize = 58.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .width(34.dp)
                        .graphicsLayer { translationX = 14.dp.toPx() }
                        .padding(bottom = 2.dp),
                )
                Box(
                    Modifier.width(132.dp).aspectRatio(0.72f)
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
private fun ChipRow(labels: List<String>, topPadding: Dp = 4.dp) {
    var selected by remember { mutableIntStateOf(0) }
    LazyRow(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(labels) { label ->
            val index = labels.indexOf(label)
            val active = index == selected
            Box(
                Modifier.height(36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) Color(0xFF1A2138) else Color(0xFF0C1020))
                    .border(1.dp, if (active) Color(0xFF3A4160) else ChipStroke, RoundedCornerShape(9.dp))
                    .clickable { selected = index }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (active) Color.White else Color(0xFFC3C8D6),
                    fontSize = 14.sp,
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
    Box(Modifier.fillMaxWidth()) {
        // Fade the rail behind the bar instead of cutting it at a hard edge. It
        // overlays the content above the bar rather than taking layout height,
        // so the floating pill sits right over the curve as on the app.
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = (-44).dp)
                .fillMaxWidth().height(44.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x000F1014),
                        0.6f to Color(0x990F1014),
                        1f to BgBase,
                    ),
                ),
        )
        Column(Modifier.fillMaxWidth()) {
        // The bar's top edge is a shallow arch: it starts low on the left, rises
        // about 6 dp to a crest near 58% of the width and settles back to the same
        // height on the right. The hairline is bright blue on the left third and
        // fades to a dim navy stroke that still runs to the right edge.
        Box(Modifier.fillMaxWidth().height(20.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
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
                drawPath(
                    path = curve,
                    brush = Brush.horizontalGradient(
                        0f to Color(0xFF2E7BFF),
                        0.15f to Color(0xFF2E7BFF),
                        0.38f to Color(0xBB2E7BFF),
                        0.60f to Color(0x551E3A5E),
                        1f to Color(0xFF1B3350),
                        startX = 0f,
                        endX = w,
                    ),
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
            NavSlot(0, selected, "Home", onSelect, Modifier.weight(1f)) {
                HotstarStar(Modifier.size(24.dp))
            }
            NavSlot(1, selected, "Flips", onSelect, Modifier.weight(1f)) { active ->
                FlipsIcon(Modifier.size(22.dp), if (active) Color.White else NavTint)
            }
            NavSlot(2, selected, "Search", onSelect, Modifier.weight(1f)) { active ->
                Icon(
                    AppIcons.Search,
                    "Search",
                    tint = if (active) Color.White else NavTint,
                    modifier = Modifier.size(26.dp),
                )
            }
            NavSlot(3, selected, "My Space", onSelect, Modifier.weight(1f)) {
                if (profile != null) {
                    com.netflix.app.ui.components.ProfileAvatar(profile, 26.dp, corner = 13.dp)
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
    Column(
        modifier.clickable { onSelect(index) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(30.dp), contentAlignment = Alignment.Center) {
            if (active) {
                Box(
                    Modifier.size(48.dp).background(
                        Brush.radialGradient(listOf(Color(0x552E7BFF), Color(0x002E7BFF))),
                    ),
                )
            }
            icon(active)
        }
        if (active) {
            Spacer(Modifier.height(2.dp))
            Text(label, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** Hotstar's Flips mark: a rounded card with a play glyph and two speed lines. */
@Composable
private fun FlipsIcon(modifier: Modifier, tint: Color) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.085f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.06f, h * 0.02f),
            size = Size(w * 0.88f, h * 0.62f),
            cornerRadius = CornerRadius(w * 0.2f, w * 0.2f),
            style = Stroke(stroke),
        )
        val play = Path().apply {
            moveTo(w * 0.41f, h * 0.18f)
            lineTo(w * 0.63f, h * 0.33f)
            lineTo(w * 0.41f, h * 0.48f)
            close()
        }
        drawPath(play, tint)
        drawLine(tint, Offset(w * 0.30f, h * 0.78f), Offset(w * 0.70f, h * 0.78f), stroke, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.38f, h * 0.92f), Offset(w * 0.62f, h * 0.92f), stroke, StrokeCap.Round)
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
