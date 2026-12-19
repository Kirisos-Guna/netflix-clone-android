package com.netflix.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.netflix.app.data.AppState
import com.netflix.app.data.Repository
import com.netflix.app.data.Row
import com.netflix.app.data.RowStyle
import com.netflix.app.data.Title
import com.netflix.app.data.TitleType
import com.netflix.app.ui.Nav
import com.netflix.app.ui.components.*
import com.netflix.app.ui.theme.FxColors
import com.netflix.app.ui.theme.NetflixWidthScale
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(nav: Nav, filter: TitleType? = null, genre: String? = null, onBack: (() -> Unit)? = null) {
    NetflixWidthScale { HomeScreenBody(nav, filter, genre, onBack) }
}

@Composable
private fun HomeScreenBody(nav: Nav, filter: TitleType? = null, genre: String? = null, onBack: (() -> Unit)? = null) {
    val listState = rememberLazyListState()
    var showCategories by remember { mutableStateOf(false) }
    var cwSheet by remember { mutableStateOf<com.netflix.app.data.Title?>(null) }
    val scope = rememberCoroutineScope()
    val activeProfile = currentProfile()

    LaunchedEffect(Unit) {
        Repository.loadHome()
        Repository.seedAnimeIfNeeded()
    }

    fun inGenre(t: Title, g: String): Boolean =
        if (g.equals("Anime", true)) Repository.isAnime(t) else g in t.genres

    val baseRows = Repository.rows.mapNotNull { row ->
        if (row.style == RowStyle.CONTINUE) {
            if (filter != null || genre != null) null else row
        } else {
            val items = row.items
                .filter { t -> (filter == null || t.type == filter) && (genre == null || inGenre(t, genre)) }
                .distinctBy { it.id }
            if (items.isEmpty()) null else row.copy(items = items)
        }
    }

    // Curated rails take priority in this order, so the strongest rails keep
    // their titles when the page is de-duplicated.
    fun rank(title: String): Int = when {
        title.startsWith("Top 10", true) -> 0
        title.startsWith("Popular", true) -> 1
        title.startsWith("New", true) -> 2
        title.startsWith("Top Searches", true) -> 3
        title.startsWith("Trending", true) -> 4
        else -> 5
    }
    // The website's home keeps its own running order; the API feed is ranked.
    val ordered = if (com.netflix.app.data.Repository.fromWebHome) baseRows else baseRows.sortedBy { row ->
        if (row.style == RowStyle.CONTINUE) -1 else rank(row.title)
    }

    // Every title appears once on the page: the first rail that has it keeps it.
    val seenIds = HashSet<String>()
    val deduped = if (com.netflix.app.data.Repository.fromWebHome) ordered.mapNotNull { row ->
        // The site repeats titles across rows on purpose; keep its rows intact.
        if (row.style == RowStyle.CONTINUE || row.items.size >= 2) row else null
    } else ordered.mapNotNull { row ->
        if (row.style == RowStyle.CONTINUE) row
        else {
            val items = row.items.filter { seenIds.add(it.id) }
            if (items.size >= 4) row.copy(items = items) else null
        }
    }

    // Extra category rails from the catalogue, for genres no rail covers yet.
    val usedTitles = deduped.map { it.title.lowercase() }.toSet()
    val categoryList = (Repository.genres + "Anime").distinct().sortedBy { it.lowercase() }
    val genreRows = if (filter != null || genre != null) emptyList() else categoryList
        .asSequence()
        .filter { it.isNotBlank() && it.lowercase() !in usedTitles }
        .mapNotNull { g ->
            val source = if (g.equals("Anime", true)) {
                (Repository.catalog + Repository.animeSeeds).distinctBy { it.id }
            } else {
                Repository.catalog
            }
            val items = source
                .asSequence()
                .filter { inGenre(it, g) }
                .distinctBy { it.id }
                .filter { seenIds.add(it.id) }
                .take(20)
                .toList()
            if (items.size >= 4) Row(g, items, RowStyle.POSTER) else null
        }
        .take(8)
        .toList()

    val rows = if (genre?.equals("Anime", true) == true) {
        val animeItems = (Repository.catalog + Repository.animeSeeds)
            .distinctBy { it.id }
            .filter { (filter == null || it.type == filter) && Repository.isAnime(it) }
        listOf(Row("Anime", animeItems, RowStyle.POSTER))
    } else {
        deduped + genreRows
    }
    val hero = rows.firstOrNull { it.style != RowStyle.CONTINUE }?.items?.firstOrNull()
    // The web feed carries ids only, so the hero starts with empty genres.
    // Pull its post once; cache is a snapshot state map, so the meta line
    // ("Film • genre • genre") fills in as soon as the detail lands.
    val liveHero = hero?.let { Repository.byId(it.id) ?: it }
    if (hero != null) {
        LaunchedEffect(hero.id) { Repository.ensure(hero.id) }
    }

    // The home is the NetMirror site's feed. No feed means no session (or the
    // site is unreachable) ? show the sign-in gate instead of cached/genre
    // leftovers, which looked like a different catalogue.
    val feedRows = Repository.rows.filter { it.style != RowStyle.CONTINUE }
    val needsSignIn = feedRows.isEmpty() && !Repository.loading.value

    // Real Netflix top-bar scrim, measured on the phone's Netflix app at 120 fps:
    // a uniform black overlay over the status bar + 47.5 dp header whose opacity
    // is driven purely by content displacement (it freezes while the finger holds
    // still). Direction matters with ~75 dp hysteresis: scrolling down alpha =
    // (D-73)/196 dp, scrolling up alpha = D/186 dp (at the same D=165 dp the
    // measured opacity was 0.48 down vs 0.89 up); full black at ~270 dp down /
    // ~186 dp up; transparent at the top.
    val density = LocalDensity.current.density
    var topBarScrim by remember { mutableFloatStateOf(0f) }
    var chipsVisible by remember { mutableStateOf(true) }
    var lastIndex by remember { mutableIntStateOf(0) }
    var lastOffset by remember { mutableIntStateOf(0) }
    var lastDispDp by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }.collect { (i, o) ->
            val down = i > lastIndex || (i == lastIndex && o > lastOffset + 8)
            val up = i < lastIndex || (i == lastIndex && o < lastOffset - 8)
            if (down) chipsVisible = false else if (up || (i == 0 && o == 0)) chipsVisible = true
            lastIndex = i
            lastOffset = o
            val dispDp = if (i > 0) 4000f else o / density
            val prevD = lastDispDp
            lastDispDp = dispDp
            topBarScrim = when {
                dispDp > prevD -> ((dispDp - 73f) / 196f).coerceIn(0f, 1f)
                dispDp < prevD -> (dispDp / 186f).coerceIn(0f, 1f)
                else -> topBarScrim
            }
        }
    }

    if (onBack != null) BackHandler { onBack() }

    Box(
        Modifier.fillMaxSize().drawBehind {
            // Real Netflix home backdrop (samples off the phone screenshot):
            // #0C0C0C at the top easing to pure black at 640 dp, then a
            // grey-white corner glow anchored at the top-right. The glow is
            // two elliptical radials — a tight 185x300 dp core and a wide
            // 420x1600 dp tail so it hugs the corner and runs down the edge.
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0C0C0C), Color(0xFF000000)),
                    startY = 0f,
                    endY = 640.dp.toPx(),
                ),
            )
            withTransform({
                scale(1f, 1600f / 420f, pivot = Offset(size.width, 0f))
            }) {
                drawRect(
                    brush = Brush.radialGradient(
                        0f to Color(0x0EFFFFFF),
                        1f to Color(0x00FFFFFF),
                        center = Offset(size.width, 0f),
                        radius = 420.dp.toPx(),
                    ),
                )
            }
            withTransform({
                scale(1f, 300f / 185f, pivot = Offset(size.width, 0f))
            }) {
                drawRect(
                    brush = Brush.radialGradient(
                        0f to Color(0x2FFFFFFF),
                        1f to Color(0x00FFFFFF),
                        center = Offset(size.width, 0f),
                        radius = 185.dp.toPx(),
                    ),
                )
            }
        },
    ) {
        if (needsSignIn) {
            SignInGate(nav)
        } else if (hero == null) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                val loadingNow = Repository.loading.value || !Repository.loaded.value
                val filtered = filter != null || genre != null
                when {
                    Repository.error.value != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Couldn't reach NetMirror", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            Repository.error.value.orEmpty(),
                            color = FxColors.TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 32.dp),
                        )
                        Spacer(Modifier.height(18.dp))
                        Text(
                            "Retry",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color.White)
                                .clickable { scope.launch { Repository.loadHome(force = true) } }
                                .padding(horizontal = 28.dp, vertical = 10.dp),
                        )
                    }
                    loadingNow -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = FxColors.Red)
                        Spacer(Modifier.height(14.dp))
                        Text("Loading NetMirror…", color = FxColors.TextSecondary, fontSize = 14.sp)
                    }
                    filtered -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No titles in this category.", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("Try another genre or go back.", color = FxColors.TextSecondary, fontSize = 13.sp)
                        if (onBack != null) {
                            Spacer(Modifier.height(18.dp))
                            Text(
                                "Back",
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color.White)
                                    .clickable { onBack() }.padding(horizontal = 28.dp, vertical = 10.dp),
                            )
                        }
                    }
                    else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Nothing to watch right now.", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(18.dp))
                        Text(
                            "Retry",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(Color.White)
                                .clickable { scope.launch { Repository.loadHome(force = true) } }
                                .padding(horizontal = 28.dp, vertical = 10.dp),
                        )
                    }
                }
            }
            if (!needsSignIn) TopBar(
                filter = filter, genre = genre, onBack = onBack, nav = nav,
                chipsVisible = chipsVisible, onCategories = { showCategories = true },
                scrimAlpha = topBarScrim,
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 110.dp),
            ) {
                item {
                    Column {
                        Spacer(Modifier.statusBarsPadding().height(120.dp))
                        HeroCard(liveHero ?: hero, nav)
                    }
                }
                items(rows, key = { it.title }) { row ->
                    when (row.style) {
                        RowStyle.CONTINUE -> {
                            val cw = AppState.continueWatching()
                            if (cw.isNotEmpty()) {
                                SectionHeader("Continue Watching for\n${activeProfile.name}")
                                Spacer(Modifier.height(5.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                ) {
                                    items(cw, key = { it.title.id }) { item ->
                                        ContinueCard(item, { nav.play(item.title.id) }, { nav.detail(item.title.id) }, onMore = { cwSheet = item.title })
                                    }
                                }
                            }
                        }
                        RowStyle.TOP10 -> {
                            SectionHeader(row.title)
                            LazyRow(
                                contentPadding = PaddingValues(start = 0.dp, end = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                items(row.items, key = { it.id }) { item -> Top10Card(item) { nav.detail(item.id) } }
                            }
                        }
                        RowStyle.LARGE -> {
                            SectionHeader(row.title)
                            PosterRow(row.items, width = 150.dp) { nav.detail(it.id) }
                        }
                        RowStyle.POSTER -> {
                            SectionHeader(row.title)
                            PosterRow(row.items) { nav.detail(it.id) }
                        }
                    }
                }
            }

            TopBar(
                filter = filter, genre = genre, onBack = onBack, nav = nav,
                chipsVisible = chipsVisible, onCategories = { showCategories = true },
                scrimAlpha = topBarScrim,
            )
        }
    }

    cwSheet?.let { title ->
        ContinueWatchingSheet(
            title = title.name,
            onDismiss = { cwSheet = null },
            onDetails = { cwSheet = null; nav.detail(title.id) },
            onDownload = { cwSheet = null; nav.detail(title.id, download = true) },
            onNotForMe = {
                com.netflix.app.data.AppState.rate(title.id, -1)
                com.netflix.app.data.AppState.clearProgress(title.id)
                cwSheet = null
            },
            onLike = { com.netflix.app.data.AppState.rate(title.id, 1); cwSheet = null },
            onLove = { com.netflix.app.data.AppState.rate(title.id, 2); cwSheet = null },
            onRemove = { com.netflix.app.data.AppState.clearProgress(title.id); cwSheet = null },
        )
    }

    if (showCategories) {
        CategoriesDialog(
            categoryList,
            onDismiss = { showCategories = false },
            onDownloads = { showCategories = false; nav.downloads() },
        ) { g ->
            showCategories = false
            nav.browse(if (filter == TitleType.MOVIE) "movies" else if (filter == TitleType.SERIES) "tv" else "all", g)
        }
    }
}

/** Full-screen gate shown when the NetMirror site feed is unavailable. */
@Composable
private fun SignInGate(nav: Nav) {
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        NMark(height = 44.dp)
        Spacer(Modifier.height(26.dp))
        Text(
            "Sign in to NetMirror", color = Color.White, fontSize = 26.sp,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "The home feed and catalogue come from the NetMirror site. Sign in again to load them.",
            color = FxColors.TextSecondary, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 21.sp,
        )
        Spacer(Modifier.height(26.dp))
        Text(
            "Sign in", color = Color.Black, fontSize = 17.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White)
                .clickable { nav.signIn() }.padding(horizontal = 42.dp, vertical = 13.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "Retry", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                .clickable { scope.launch { Repository.loadHome(force = true) } }
                .padding(horizontal = 24.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun TopBar(
    filter: TitleType?,
    genre: String?,
    onBack: (() -> Unit)?,
    nav: Nav,
    chipsVisible: Boolean,
    onCategories: () -> Unit,
    scrimAlpha: Float = 0f,
) {
    // Real Netflix header: status bar + 44 dp header + 3.5 dp tail = 47.5 dp of
    // bar under a 34.3 dp status inset (measured 81.7 dp solid black bottom edge
    // on the phone). Only this band carries the scroll-driven black scrim; the
    // chips row below stays on the transparent backdrop.
    Column(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .statusBarsPadding(),
        ) {
            Row(
                Modifier.fillMaxWidth().height(44.dp).padding(start = 17.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            if (onBack != null) {
                Icon(
                    AppIcons.Back, "Back", tint = Color.White,
                    modifier = Modifier.size(40.dp).clickable { onBack() }.padding(8.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    genre ?: if (filter == TitleType.MOVIE) "Movies" else "Shows",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
            } else {
                // Real home header: tall red N, 24sp Netflix Sans Bold "Home",
                // cast / download / bell glyphs traced from the phone frame.
                NMark(height = 39.dp)
                Spacer(Modifier.width(14.dp))
                Text("Home", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
                Icon(AppIcons.NfCast, "Cast", tint = Color.White, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(22.dp))
                Icon(AppIcons.NfDownload, "Downloads", tint = Color.White, modifier = Modifier.size(24.dp).clickable { nav.downloads() })
                Spacer(Modifier.width(20.dp))
                Icon(AppIcons.NfBell, "Notifications", tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(3.5.dp))
        }
        AnimatedVisibility(chipsVisible, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Row(
                Modifier.fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    Chip(if (filter == TitleType.MOVIE) "Movies" else "Shows", selected = true) {}
                    if (genre != null) Chip(genre, selected = true) {}
                    Chip("All Categories", trailing = true) { onCategories() }
                } else {
                    // Real chip row (scrolled on the phone): Holidays, Shows,
                    // Movies, Games, New & Hot, Categories. 48 dp pills, 11 dp
                    // corners, 14sp Netflix Sans Bold at 74% white.
                    Chip("Holidays") { nav.browse("all", "Family") }
                    Chip("Shows") { nav.browse("tv") }
                    Chip("Movies") { nav.browse("movies") }
                    Chip("Games") { onCategories() }
                    Chip("New & Hot") { nav.newHot() }
                    Chip("Categories", trailing = true) { onCategories() }
                }
            }
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean = false, trailing: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.height(48.dp).clip(RoundedCornerShape(11.dp))
            .background(if (selected) Color(0xFF5A5A5A) else Color(0x1AFFFFFF))
            .then(
                if (selected) Modifier else Modifier.border(1.dp, Color(0x1CFFFFFF), RoundedCornerShape(11.dp)),
            )
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = if (trailing) 22.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = Color.White.copy(alpha = 0.74f), fontSize = 14.4.sp, fontWeight = FontWeight.Bold)
        if (trailing) {
            Spacer(Modifier.width(15.dp))
            Icon(
                AppIcons.ChipCaret, null, tint = Color.White.copy(alpha = 0.74f),
                modifier = Modifier.size(width = 11.3.dp, height = 5.7.dp),
            )
        }
    }
}

@Composable
private fun HeroCard(t: Title, nav: Nav) {
    val inList = t.id in AppState.myList
    // Original hero card measured on the phone: 20 dp side margins, 320x478 dp
    // on a 360 dp screen (ratio 0.669), 12 dp corners, 16 dp inner padding,
    // 40 dp tall buttons with a 16 dp gap.
    Box(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().aspectRatio(0.6695f)
            .shadow(16.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            // Real Netflix hero wears a 1 dp white-33% hairline outline over the art.
            .border(1.dp, Color.White.copy(alpha = 0.33f), RoundedCornerShape(12.dp))
            .clickable { nav.detail(t.id) },
    ) {
        Poster(t.poster, Modifier.fillMaxSize(), 0.dp)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.38f to Color.Transparent,
                    0.66f to Color.Black.copy(alpha = 0.86f),
                    1f to Color.Black.copy(alpha = 0.98f),
                ),
            ),
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            val metaParts = buildList {
                add(if (t.type == TitleType.MOVIE) "Film" else "Series")
                t.genres.take(2).forEach { add(it) }
            }
            Text(
                metaParts.joinToString("  •  "),
                color = Color(0xFFBFBFBF),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(13.dp))
            Row(
                Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(6.dp)).background(Color.White)
                    .clickable { nav.play(t.id) }
                    .padding(end = 4.7.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Play, null, tint = Color.Black, modifier = Modifier.size(34.dp))
                Spacer(Modifier.width(2.dp))
                Text(
                    if (t.type == TitleType.MOVIE) "Play Movie" else "Play",
                    color = Color.Black, fontSize = 16.4.sp, fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF383838))
                    .clickable { AppState.toggleMyList(t.id) }
                    .padding(end = 2.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NetflixMyListIcon(inList = inList, box = 24.dp)
                Spacer(Modifier.width(6.dp))
                Text("My List", color = Color.White, fontSize = 16.3.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun BrowseScreen(kind: String, genre: String, nav: Nav) {
    val filter = when (kind) {
        "movies" -> TitleType.MOVIE
        "tv" -> TitleType.SERIES
        else -> null
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HomeScreen(nav, filter, genre.takeIf { it != "all" }, onBack = { nav.back() })
    }
}
