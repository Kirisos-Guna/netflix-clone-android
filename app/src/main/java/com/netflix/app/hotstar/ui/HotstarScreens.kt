package com.netflix.app.hotstar.ui

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.netflix.app.hotstar.data.ContinueStore
import com.netflix.app.hotstar.data.HsDownloads
import com.netflix.app.hotstar.data.HsEpisode
import com.netflix.app.hotstar.data.HsRepo
import com.netflix.app.hotstar.data.HsShow
import com.netflix.app.hotstar.data.HsSite
import com.netflix.app.hotstar.data.HsTitle
import com.netflix.app.ui.components.AppIcons
import com.netflix.app.ui.components.ProfileAvatar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ScreenBg = Color(0xFF0B0B10)
private val Dim = Color(0xFFAEB4C7)

// ------------------------------------------------------------------- search page

@Composable
fun SearchTab(onOpen: (HsTitle) -> Unit, onPlay: (HsTitle, String) -> Unit, coming: () -> Unit) {
    var q by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<HsTitle>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    val popular = HsRepo.topSearches

    LaunchedEffect(q) {
        if (q.isBlank()) {
            results = emptyList()
            searched = false
            return@LaunchedEffect
        }
        delay(350)
        searching = true
        results = HsRepo.search(q)
        searching = false
        searched = true
    }

    Box(Modifier.fillMaxSize().background(ScreenBg)) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 168.dp),
        ) {
            item {
                Spacer(Modifier.statusBarsPadding().height(10.dp))
                Row(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(56.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0xFF2F3035))
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.Search,
                        null,
                        tint = Color(0xFFD5D7DD),
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (q.isEmpty()) {
                            Text("Search for 'shows'", color = Color(0xFFB9BCC4), fontSize = 17.sp)
                        }
                        BasicTextField(
                            q,
                            { q = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 17.sp, fontFamily = com.netflix.app.ui.theme.AppFont),
                            cursorBrush = SolidColor(Color.White),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (q.isNotEmpty()) {
                        Text(
                            "✕",
                            color = Color(0xFFD5D7DD),
                            fontSize = 16.sp,
                            modifier = Modifier.clickable { q = "" }.padding(6.dp),
                        )
                    } else {
                        Icon(AppIcons.Mic, "Voice search", tint = Color(0xFFD5D7DD), modifier = Modifier.size(24.dp))
                    }
                }
            }
            if (q.isBlank()) {
                item {
                    Text(
                        "Popular Searches in",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 12.dp),
                    )
                }
                item { SearchChips() }
                item {
                    val cards = popular.take(6)
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp)) {
                        if (cards.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    Modifier.weight(1.75f).height(330.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onOpen(cards[0]) },
                                ) {
                                    AsyncImage(
                                        model = cards[0].poster(),
                                        contentDescription = cards[0].title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Row(
                                        Modifier.align(Alignment.BottomEnd).padding(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0xCC0A0A0F))
                                            .padding(horizontal = 6.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFE53935)))
                                        Spacer(Modifier.width(5.dp))
                                        Text("LIVE", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Column(Modifier.weight(1f).height(330.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    cards.drop(1).take(2).forEachIndexed { idx, card ->
                                        Box(
                                            Modifier.fillMaxWidth().weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onOpen(card) },
                                        ) {
                                            AsyncImage(
                                                model = card.poster(),
                                                contentDescription = card.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                            if (idx == 0) {
                                                Box(
                                                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                                                        .background(Color(0xFFC0357A)).padding(vertical = 6.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        "NEW EPISODE DAILY",
                                                        color = Color.White,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (cards.size > 3) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                cards.drop(3).take(3).forEach { card ->
                                    Box(
                                        Modifier.weight(1f).aspectRatio(0.70f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onOpen(card) },
                                    ) {
                                        AsyncImage(
                                            model = card.poster(),
                                            contentDescription = card.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    when {
                        searching && results.isEmpty() -> Box(
                            Modifier.fillMaxWidth().padding(top = 80.dp),
                            contentAlignment = Alignment.Center,
                        ) { CircularProgressIndicator(color = Color(0xFF2E7BFF)) }
                        searched && results.isEmpty() -> Text(
                            "No results for \"$q\"",
                            color = Dim,
                            fontSize = 15.sp,
                            modifier = Modifier.padding(start = 16.dp, top = 28.dp),
                        )
                        else -> Column(
                            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            results.chunked(3).forEach { rowItems ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowItems.forEach { item ->
                                        Column(
                                            Modifier.weight(1f).clickable { onOpen(item) }.padding(bottom = 12.dp),
                                        ) {
                                            Box(
                                                Modifier.fillMaxWidth().aspectRatio(0.70f)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(0xFF15161A)),
                                            ) {
                                                AsyncImage(
                                                    model = item.poster(),
                                                    contentDescription = item.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                item.title,
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                lineHeight = 15.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating "Ask" pill.
        Row(
            Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 120.dp)
                .height(46.dp).clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(Color(0xFF1C2545), Color(0xFF343569), Color(0xFF6E2F6B))),
                )
                .border(1.dp, Color(0x1FFFFFFF), CircleShape)
                .clickable(onClick = coming)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.Mic, null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Ask", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SearchChips() {
    val chips = listOf("India", "Hot & New", "Movies", "Shows", "Action")
    var selected by remember { mutableIntStateOf(0) }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(chips) { chip ->
            val index = chips.indexOf(chip)
            val active = index == selected
            Row(
                Modifier.height(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) Color(0xFF1B1D23) else Color(0xFF15161A))
                    .border(1.dp, if (active) Color(0xFF6E7480) else Color(0xFF26272D), RoundedCornerShape(10.dp))
                    .clickable { selected = index }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (index == 0) {
                    Text("↗", color = Color.White, fontSize = 14.sp)
                    Spacer(Modifier.width(6.dp))
                }
                if (index == 1) {
                    Text("🔥", fontSize = 13.sp)
                    Spacer(Modifier.width(6.dp))
                }
                Text(chip, color = if (active) Color.White else Color(0xFFB9BCC4), fontSize = 15.sp)
            }
        }
    }
}

// ---------------------------------------------------------------- my space page

@Composable
fun SpaceTab(
    onOpen: (HsTitle) -> Unit,
    onSettings: () -> Unit,
    onOpenDownloads: () -> Unit,
    coming: () -> Unit,
) {
    val profile = com.netflix.app.data.AppState.profile.value
        ?: com.netflix.app.data.Repository.profiles.firstOrNull()
    // This profile's own rows (the stores partition by the selected profile).
    val watchIds = HsRepo.watchlist
    val continueEntries = ContinueStore.entries
    val downloadRows = HsDownloads.rows()
    // One shelf tile per title (movies and shows), in download order.
    val downloadTitles = downloadRows.distinctBy { it.titleId }
    Box(Modifier.fillMaxSize().background(ScreenBg)) {
        Box(
            Modifier.fillMaxWidth().height(320.dp).background(
                Brush.verticalGradient(listOf(Color(0xFF2A1038), Color(0x000B0B10))),
            ),
        )
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 168.dp),
        ) {
            item {
                Spacer(Modifier.statusBarsPadding().height(10.dp))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HotstarStar(Modifier.size(36.dp))
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onSettings)
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Settings, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Help & Settings", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            item {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 18.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF15161A))
                        .clickable(onClick = coming)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Premium Annual Plan",
                        color = Color(0xFFE8D8A6),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        null,
                        tint = Color(0xFFE8D8A6),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Profiles", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = coming),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("✎", color = Color.White, fontSize = 15.sp)
                        Spacer(Modifier.width(6.dp))
                        Text("Edit", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    if (profile != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(64.dp).clip(CircleShape)
                                    .border(2.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                ProfileAvatar(profile, 58.dp, corner = 29.dp)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(profile.name, color = Color.White, fontSize = 12.sp)
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(62.dp).clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(0xFF6A35FF), Color(0xFFE0407E)))),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("KIDS", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Black)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Kids", color = Color.White, fontSize = 12.sp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(62.dp).clip(CircleShape).background(Color(0xFF1A1B21))
                                .border(1.dp, Color(0xFF2E3038), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(AppIcons.Add, "Add profile", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Add", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
            if (downloadTitles.isNotEmpty()) {
                item {
                    // The app's My Space shelf: "Downloads >" header and a horizontal
                    // row of 16:9 tiles for everything on this device.
                    Row(
                        Modifier.fillMaxWidth().clickable(onClick = onOpenDownloads)
                            .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Downloads",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            AppIcons.ChevronRight,
                            "Open downloads",
                            tint = Color(0xFFC3C8D4),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(downloadTitles, key = { it.titleId }) { row ->
                            Box(
                                Modifier.width(200.dp).aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF15161A))
                                    .clickable(onClick = onOpenDownloads),
                            ) {
                                AsyncImage(
                                    model = row.poster,
                                    contentDescription = row.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
            if (watchIds.isNotEmpty()) {
                item {
                    Text(
                        "Watchlist",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 16.dp, top = 22.dp, bottom = 12.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(watchIds, key = { it }) { wid ->
                            Box(
                                Modifier.width(140.dp).aspectRatio(0.68f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF15161A))
                                    .clickable { onOpen(HsTitle(wid, "")) },
                            ) {
                                AsyncImage(
                                    model = HsTitle(wid, "").poster(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            }
            if (continueEntries.isNotEmpty()) {
                item {
                    Text(
                        "Continue Watching for ${profile?.name ?: "You"}",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 12.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(continueEntries, key = { it.itemId }) { e ->
                            Column(
                                Modifier.width(200.dp).clickable { onOpen(HsTitle(e.itemId, e.title)) },
                            ) {
                                Box(
                                    Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF15161A)),
                                ) {
                                    AsyncImage(
                                        model = HsTitle(e.itemId, e.title).hover(),
                                        contentDescription = e.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Icon(
                                        AppIcons.Play,
                                        null,
                                        tint = Color.White,
                                        modifier = Modifier.align(Alignment.BottomStart)
                                            .padding(start = 10.dp, bottom = 12.dp).size(18.dp),
                                    )
                                    Box(
                                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp)
                                            .background(Color(0x66FFFFFF)),
                                    ) {
                                        Box(
                                            Modifier.fillMaxWidth(e.fraction).height(3.dp)
                                                .background(Color(0xFF2F8BFF)),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    if (e.season > 0) {
                                        "S${e.season} E${e.episode}" +
                                            (if (shortDay(e.date).isNotBlank()) " · ${shortDay(e.date)}" else "")
                                    } else e.title,
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    spaceTimeLeft(e.duration - e.position),
                                    color = Dim,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

// ------------------------------------------------------------------ settings page

@Composable
fun SettingsScreen(onBack: () -> Unit, coming: () -> Unit) {
    val context = LocalContext.current
    var downloadsOpen by remember { mutableStateOf(false) }
    var wifiOnly by remember { mutableStateOf(false) }
    var defaultQuality by remember { mutableIntStateOf(HsDownloads.defaultQuality(context)) }
    var qualityPicker by remember { mutableStateOf(false) }
    var deleteAllConfirm by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().background(ScreenBg), contentPadding = PaddingValues(bottom = 168.dp)) {
        item {
            Spacer(Modifier.statusBarsPadding().height(8.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    AppIcons.Back,
                    "Back",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onBack).padding(2.dp),
                )
                Spacer(Modifier.width(14.dp))
                Text("Help & Settings", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1D1E24)))
        }
        item { SettingRow(Icons.Outlined.AccountCircle, "Account Settings", "Subscription Details & Device Manager", chevron = true, coming) }
        item { SettingDivider() }
        // Downloads: expands into the Wi-Fi switch and the default quality row,
        // the same two rows the app shows.
        item {
            Row(
                Modifier.fillMaxWidth().clickable { downloadsOpen = !downloadsOpen }
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Download, null, tint = Color(0xFFE6E8EF), modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text("Downloads", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text("Download quality, storage & more", color = Dim, fontSize = 13.sp)
                }
                Icon(
                    if (downloadsOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    null,
                    tint = Color(0xFFC9CCD6),
                    modifier = Modifier.size(26.dp),
                )
            }
        }
        if (downloadsOpen) {
            item { SettingDivider() }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Download only on Wi-Fi for this device",
                        color = Color.White,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = wifiOnly,
                        onCheckedChange = { wifiOnly = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF2A2C33),
                            checkedTrackColor = Color.White,
                            checkedBorderColor = Color.White,
                            uncheckedThumbColor = Color(0xFFB9BEC9),
                            uncheckedTrackColor = Color(0xFF2A2C33),
                        ),
                    )
                }
            }
            item { SettingDivider() }
            item {
                Row(
                    Modifier.fillMaxWidth().clickable { qualityPicker = true }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Default Download Video Quality", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        Text(HsDownloads.qualities[defaultQuality].label, color = Dim, fontSize = 13.sp)
                    }
                    Icon(
                        Icons.Filled.KeyboardArrowRight,
                        null,
                        tint = Color(0xFFC9CCD6),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            item { SettingDivider() }
            item {
                Row(
                    Modifier.fillMaxWidth().clickable { deleteAllConfirm = true }
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Delete all Downloads",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        Icons.Filled.KeyboardArrowRight,
                        null,
                        tint = Color(0xFFC9CCD6),
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
        item { SettingDivider() }
        item { SettingRow(Icons.Filled.Translate, "App Language", "English", chevron = true, coming) }
        item { SettingDivider() }
        item { SettingRow(Icons.Outlined.Lock, "Parental Controls", "Parental Lock", chevron = false, coming) }
        item { SettingDivider() }
        item { SettingRow(Icons.Outlined.HelpOutline, "Help & Support", "Help Centre", chevron = true, coming) }
        item {
            Spacer(Modifier.height(90.dp))
            Text(
                "Log Out",
                color = Color(0xFF2E9BFF),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clickable(onClick = coming).padding(vertical = 12.dp),
            )
            Spacer(Modifier.height(26.dp))
            Text(
                "Privacy Policy  ·  Subscriber Agreement",
                color = Color(0xFF8E93A3),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "App Version ${com.netflix.app.BuildConfig.VERSION_NAME}",
                color = Color(0xFF8E93A3),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (qualityPicker) {
        // The app's sheet: full title, Full HD 1080p / HD 720p / Low 480p rows
        // with a blue tick on the active one and the plan caveat underneath.
        HsBottomDialog(onDismiss = { qualityPicker = false }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Default Download video quality for this device",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 25.sp,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    AppIcons.Close,
                    "Close",
                    tint = Color(0xFFC3C8D4),
                    modifier = Modifier.size(24.dp).clip(CircleShape).clickable { qualityPicker = false }.padding(2.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF262932)))
            Spacer(Modifier.height(10.dp))
            HsDownloads.qualities.forEachIndexed { i, q ->
                val active = i == defaultQuality
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                        defaultQuality = i
                        HsDownloads.setDefaultQuality(context, i)
                        qualityPicker = false
                    }.padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                        if (active) {
                            Icon(AppIcons.Check, null, tint = Color(0xFF2E9BFF), modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        q.label,
                        color = if (active) Color.White else Color(0xFFA7ACB8),
                        fontSize = 17.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        q.resolution,
                        color = if (active) Color.White else Color(0xFFA7ACB8),
                        fontSize = 15.sp,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Outlined.Info, null, tint = Color(0xFF9AA0AC), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Videos may be downloaded in a lower quality depending on your plan, availability for content and device configuration. Learn more.",
                    color = Color(0xFF9AA0AC),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (deleteAllConfirm) {
        HsBottomDialog(onDismiss = { deleteAllConfirm = false }) {
            Text("Delete all Downloads?", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "This removes every downloaded title on this device for this profile.",
                color = Color(0xFF9AA0AC),
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Delete All",
                color = Color(0xFFFF5A5A),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                    HsDownloads.rows().forEach { r -> HsDownloads.cancel(r.requestId) }
                    deleteAllConfirm = false
                }.padding(vertical = 12.dp),
            )
            Text(
                "Cancel",
                color = Color.White,
                fontSize = 16.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                    deleteAllConfirm = false
                }.padding(vertical = 12.dp),
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SettingDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 62.dp).height(1.dp).background(Color(0xFF17181D)))
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    chevron: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color(0xFFE6E8EF), modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = Dim, fontSize = 13.sp)
        }
        Icon(
            if (chevron) Icons.Filled.KeyboardArrowRight else Icons.Filled.KeyboardArrowDown,
            null,
            tint = Color(0xFFC9CCD6),
            modifier = Modifier.size(26.dp),
        )
    }
}

// -------------------------------------------------------------------- detail page

/**
 * Title page, laid out like the app's: the trailer frame at the top with the
 * TRAILER mark, the close X, the audio chips and the mute mark; the title art
 * in yellow, the year · U/A · runtime · language line, the pale Watch Now
 * button, genres, synopsis, the four actions, seasons/episodes for a series,
 * and the More Like This grid. The ad banner is not shown.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DetailScreen(
    item: HsTitle,
    onBack: () -> Unit,
    onOpen: (HsTitle) -> Unit,
    onPlay: (String) -> Unit,
    onPlayFromBeginning: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    coming: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var show by remember(item.id) { mutableStateOf(HsRepo.cached(item.id)) }
    var loading by remember(item.id) { mutableStateOf(show == null) }
    var episodes by remember(item.id) { mutableStateOf(show?.episodes.orEmpty()) }
    var seasonIndex by remember(item.id) { mutableIntStateOf(0) }
    var seasonLoading by remember(item.id) { mutableStateOf(false) }
    // Download state for this page: the play id being resolved ("Starting") and
    // the play id whose options sheet is up. Tapping Download starts straight
    // away in the default quality from Help & Settings, as the real app does.
    var starting by remember(item.id) { mutableStateOf<String?>(null) }
    var optionsTarget by remember(item.id) { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(item.id) {
        val loaded = HsRepo.detail(item.id)
        if (loaded != null) {
            show = loaded
            episodes = loaded.episodes
            seasonIndex = loaded.seasons.indexOfFirst { it.selected }.coerceAtLeast(0)
        }
        loading = false
    }

    LaunchedEffect(seasonIndex) {
        val s = show?.takeIf { it.isSeries } ?: return@LaunchedEffect
        val season = s.seasons.getOrNull(seasonIndex) ?: return@LaunchedEffect
        if (season.selected && s.episodes.isNotEmpty()) {
            episodes = s.episodes
            return@LaunchedEffect
        }
        if (s.seasons.size > 1) {
            seasonLoading = true
            episodes = HsRepo.seasonEpisodes(item.id, season.id)
            seasonLoading = false
        }
    }

    val s = show
    val isSeries = s?.isSeries ?: false
    val firstPlayId = if (isSeries) episodes.firstOrNull()?.id ?: item.id else item.id
    val title = s?.title?.takeIf { it.isNotBlank() } ?: item.title
    // A title with saved progress opens with Resume (+ the played-so-far bar
    // along the button's bottom edge), continuing the exact play id left off.
    val resume = ContinueStore.entries.firstOrNull {
        it.itemId == item.id && it.position > 2f && it.duration > 0f
    }
    val watchLabel = when {
        resume != null -> "Resume"
        isSeries -> "Watch Latest Episode"
        else -> "Watch Now"
    }
    val watchTarget = resume?.playId ?: firstPlayId
    val latestDate = if (resume != null) shortDay(resume.date) else episodes.firstOrNull()?.date.orEmpty()
    val suggest = s?.suggest.orEmpty().map { HsTitle(it, "") }

    // Resolve the site playlist for this play id and queue it in the shared
    // download engine; the status maps back through HsDownloads.status(playId).
    fun beginDownload(playId: String, episode: HsEpisode?, qualityIndex: Int) {
        if (starting != null || HsDownloads.status(playId) != null) return
        starting = playId
        scope.launch {
            HsDownloads.start(
                item = item,
                playId = playId,
                episode = episode,
                qualityIndex = qualityIndex,
                showTitle = title,
                runtime = s?.runtime.orEmpty(),
            ) { res ->
                starting = null
                res.onFailure {
                    Toast.makeText(context, it.message ?: "Couldn't start the download", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val listState = rememberLazyListState()
    val scrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 80
        }
    }

    Box(Modifier.fillMaxSize().background(ScreenBg)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 150.dp),
        ) {
            // Status bar always; once the page scrolls a solid bar with the
            // title and the close X pins under it, as on the app.
            stickyHeader(key = "bar") {
                Column(Modifier.fillMaxWidth().background(ScreenBg)) {
                    Spacer(Modifier.statusBarsPadding())
                    if (scrolled) {
                        Row(
                            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                title,
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                AppIcons.Close,
                                "Close",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp).clip(CircleShape)
                                    .clickable(onClick = onBack).padding(2.dp),
                            )
                        }
                    }
                }
            }
            item(key = "trailer") {
                TrailerBox(
                    item = item,
                    languages = s?.languages.orEmpty(),
                    onClose = onBack,
                    onPlay = { onPlay(firstPlayId) },
                )
            }
            item(key = "head") {
                Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    if (title.isNotBlank()) {
                        Text(
                            title,
                            color = Color.White,
                            fontSize = if (title.length > 16) 28.sp else 36.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            lineHeight = if (title.length > 16) 32.sp else 40.sp,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    DetailMetaLine(s)
                }
            }
            item(key = "watch") {
                Box(
                    Modifier.padding(horizontal = 16.dp, vertical = 16.dp).fillMaxWidth().height(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFE6ECF7))
                        .clickable { onPlay(watchTarget) },
                ) {
                    Row(
                        Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.Play, null, tint = Color.Black, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(watchLabel, color = Color.Black, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        if (latestDate.isNotBlank()) {
                            Spacer(Modifier.width(8.dp))
                            Text(latestDate, color = Color(0xFF555B6A), fontSize = 15.sp)
                        }
                    }
                    if (resume != null) {
                        Box(
                            Modifier.align(Alignment.BottomStart).fillMaxWidth(resume.fraction)
                                .height(3.dp).background(Color(0xFF2F8BFF)),
                        )
                    }
                }
            }
            if (resume != null) {
                // Secondary action under Resume, as on the app: start the title
                // over from 0 (drops the saved position for this title).
                item(key = "watchStart") {
                    Row(
                        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp, top = 4.dp)
                            .fillMaxWidth().height(52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1E1F25))
                            .clickable {
                                ContinueStore.remove(item.id)
                                onPlayFromBeginning(firstPlayId)
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.WatchStart, null, tint = Color.White, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Watch from Beginning",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            item(key = "info") {
                Column(Modifier.fillMaxWidth()) {
                    val genres = s?.genres.orEmpty()
                    if (genres.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            genres.forEachIndexed { i, g ->
                                if (i > 0) Text("  |  ", color = Color(0xFF6E7383), fontSize = 14.sp)
                                Text(g, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    val desc = s?.desc.orEmpty()
                    if (desc.isNotBlank()) {
                        Text(
                            desc,
                            color = Color(0xFFC3C6CF),
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    if (loading) {
                        Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                            CircularProgressIndicator(color = Color(0xFF2E7BFF), modifier = Modifier.size(26.dp))
                        }
                    }
                }
            }
            item(key = "actions") {
                // Movie: Download lives in the action row (idle -> Select Quality ->
                // ring/N% Done -> options sheet). Series: three actions only, as on
                // the app; each episode row carries its own download button.
                TitleActions(
                    id = item.id,
                    coming = coming,
                    showDownload = !isSeries,
                    downloadSlot = if (!isSeries) {
                        { m ->
                            val pid = item.id
                            HsDownloadAction(
                                playId = pid,
                                starting = starting == pid,
                                onClick = {
                                    if (starting != pid) {
                                        if (HsDownloads.status(pid) == null) {
                                            beginDownload(pid, null, HsDownloads.defaultQuality(context))
                                        } else {
                                            optionsTarget = pid to title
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
            }
            if (isSeries) {
                val seasons = s?.seasons.orEmpty()
                if (seasons.isNotEmpty()) {
                    item(key = "seasons") {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            seasons.forEachIndexed { i, season ->
                                val active = i == seasonIndex
                                Column(
                                    Modifier.clickable { seasonIndex = i }.padding(end = 22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        season.label,
                                        color = if (active) Color.White else Color(0xFF9AA3B5),
                                        fontSize = 17.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Box(
                                        Modifier.width(if (active) 72.dp else 0.dp).height(2.dp)
                                            .background(if (active) Color.White else Color.Transparent),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
                if (seasonLoading) {
                    item(key = "seasonLoading") {
                        Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                            CircularProgressIndicator(color = Color(0xFF2E7BFF), modifier = Modifier.size(24.dp))
                        }
                    }
                } else {
                    items(episodes, key = { it.id }) { ep ->
                        EpisodeRow(item, ep, { onPlay(ep.id) }) {
                            HsEpisodeDownload(
                                playId = ep.id,
                                starting = starting == ep.id,
                                onClick = {
                                    val st = HsDownloads.status(ep.id)
                                    when {
                                        starting == ep.id -> {}
                                        st == null -> beginDownload(ep.id, ep, HsDownloads.defaultQuality(context))
                                        else -> optionsTarget = ep.id to ep.title
                                    }
                                },
                            )
                        }
                    }
                }
            }
            if (suggest.isNotEmpty()) {
                item(key = "more") { MoreLikeThis("More Like This", suggest, onOpen) }
            }
        }

        // Ask pill floating on the right, just above the tab bar as on the app.
        Row(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 100.dp)
                .height(44.dp).clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0B4376), Color(0xFF1B3B78), Color(0xFF4E2A6E)),
                    ),
                )
                .border(1.dp, Color(0x1FFFFFFF), CircleShape)
                .clickable(onClick = coming)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.Mic, "Ask", tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Ask", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }

        // The download options sheet (Pause/Resume or Watch Now · Delete · View All).
        optionsTarget?.let { (pid, t) ->
            HsDownloadOptionsSheet(
                title = t,
                playId = pid,
                onDismiss = { optionsTarget = null },
                onWatchNow = { onPlay(pid) },
                onViewAll = {
                    optionsTarget = null
                    onOpenDownloads()
                },
            )
        }
    }
}

/** The 16:9 trailer frame at the top of the title page. */
@Composable
private fun TrailerBox(item: HsTitle, languages: List<String>, onClose: () -> Unit, onPlay: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black),
    ) {
        AsyncImage(
            model = item.wide(),
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onPlay() },
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0x80000000),
                    0.35f to Color(0x00000000),
                    0.72f to Color(0x33000000),
                    1f to Color(0xCC000000),
                ),
            ),
        )
        Text(
            "TRAILER",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
        )
        Icon(
            AppIcons.Close,
            "Close",
            tint = Color.White,
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).size(26.dp)
                .clip(CircleShape).clickable(onClick = onClose).padding(1.dp),
        )
        if (languages.isNotEmpty()) {
            // Every language the title carries on the site, as the app's row:
            // the lead language in the translucent pill with "Original", the
            // rest plain, one line, horizontally scrollable under the mute mark.
            Row(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .padding(start = 12.dp, end = 44.dp, bottom = 12.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                languages.forEachIndexed { i, lang ->
                    if (i == 0) {
                        Text(
                            "$lang Original",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                .background(Color(0x40FFFFFF)).padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    } else {
                        Text(
                            lang,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Icon(
            AppIcons.Mute,
            "Muted",
            tint = Color.White,
            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).size(22.dp),
        )
    }
}

/** year · U/A badge · runtime · language, centred under the title art. */
@Composable
private fun DetailMetaLine(s: HsShow?) {
    if (s == null) return
    val parts = listOfNotNull(
        s.year.takeIf { it > 0 }?.toString(),
        s.ua.takeIf { it.isNotBlank() },
        s.runtime.takeIf { it.isNotBlank() },
        when {
            s.languages.size > 1 -> "${s.languages.size} Languages"
            s.languages.isNotEmpty() -> s.languages.first()
            else -> null
        },
    )
    if (parts.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        parts.forEachIndexed { i, part ->
            if (i > 0) Text("  ·  ", color = Dim, fontSize = 15.sp)
            val isUa = s.ua.isNotBlank() && part == s.ua
            if (isUa) {
                Text(
                    part,
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF2E3038)).padding(horizontal = 7.dp, vertical = 3.dp),
                )
            } else {
                Text(part, color = Color.White, fontSize = 15.sp)
            }
        }
    }
}

/**
 * The four title actions. The title page reads Watchlist · Share · Download ·
 * Rate; the in-player sheet reads Watchlist · Download · Share · Rate
 * ([downloadFirst] = true), matching the app.
 */
@Composable
internal fun TitleActions(
    id: String,
    coming: () -> Unit,
    modifier: Modifier = Modifier,
    downloadFirst: Boolean = false,
    showDownload: Boolean = true,
    downloadSlot: (@Composable (Modifier) -> Unit)? = null,
) {
    val listed = HsRepo.watchlisted(id)
    Row(
        modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 18.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        DetailActionItem(
            if (listed) AppIcons.Check else AppIcons.Add,
            if (listed) "Watchlisted" else "Watchlist",
            Modifier.weight(1f),
        ) { HsRepo.toggleWatchlist(id) }
        val download: @Composable (Modifier) -> Unit = { m ->
            if (downloadSlot != null) downloadSlot(m)
            else DetailActionItem(AppIcons.HsDownload, "Download", m, coming)
        }
        if (downloadFirst) {
            if (showDownload) download(Modifier.weight(1f))
            DetailActionItem(AppIcons.HsShare, "Share", Modifier.weight(1f), coming)
        } else {
            DetailActionItem(AppIcons.HsShare, "Share", Modifier.weight(1f), coming)
            if (showDownload) download(Modifier.weight(1f))
        }
        DetailActionItem(Icons.Outlined.FavoriteBorder, "Rate", Modifier.weight(1f), coming)
    }
}

@Composable
private fun DetailActionItem(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(8.dp))
        Text(
            label,
            color = Color(0xFFC3C8D4),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * "More Like This" matched to the original JioHotstar app (measured live on
 * in.startv.hotstar at 420 dpi, 1080x2400 — identical on two captures):
 *  - a 2-row horizontally scrolling grid (rows = 2), not a static 3x3 square grid;
 *  - poster tiles 332x437 px (126.67 x 166.5 dp, aspect ~0.76 portrait);
 *  - 4 dp (11 px) horizontal and vertical gaps; 12 dp (32 px) left inset, no end
 *    inset so the 4th column peeks 19 px at the right screen edge;
 *  - 4 dp corner radius; 18 sp Bold heading at 14 dp start inset.
 */
@Composable
private fun MoreLikeThis(title: String, items: List<HsTitle>, onOpen: (HsTitle) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            title,
            color = Color.White,
            fontSize = 18.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 7.5.dp),
        )
        LazyHorizontalGrid(
            rows = GridCells.Fixed(2),
            modifier = Modifier.fillMaxWidth().height(337.dp),
            contentPadding = PaddingValues(start = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(items.size, key = { i -> items[i].id }) { i ->
                val tile = items[i]
                Box(
                    Modifier.width(126.5.dp).height(166.5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(ScreenBg)
                        .clickable { onOpen(tile) },
                ) {
                    AsyncImage(
                        model = tile.poster(),
                        contentDescription = tile.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

/** "6 Sep 2026" → "6 Sep" for the Resume button's date. */
private fun shortDay(date: String): String =
    date.trim().split(' ').filter { it.isNotBlank() }.take(2).joinToString(" ")

/** "1h 9m left" / "12m left" for the My Space continue cards. */
private fun spaceTimeLeft(seconds: Float): String {
    val mins = kotlin.math.ceil((seconds.coerceAtLeast(0f) / 60f).toDouble()).toInt().coerceAtLeast(1)
    val h = mins / 60
    val m = mins % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m left"
        h > 0 -> "${h}h left"
        else -> "${m}m left"
    }
}

@Composable
private fun EpisodeRow(item: HsTitle, ep: HsEpisode, onClick: () -> Unit, download: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(96.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(6.dp))) {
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
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(ep.meta, color = Dim, fontSize = 12.sp)
        }
        download()
    }
}
