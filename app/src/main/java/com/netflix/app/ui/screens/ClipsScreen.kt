package com.netflix.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.netflix.app.data.Repository
import com.netflix.app.data.RowStyle
import com.netflix.app.data.Title
import com.netflix.app.ui.Nav
import com.netflix.app.ui.components.AppIcons
import com.netflix.app.ui.theme.FxColors
import com.netflix.app.ui.theme.NetflixWidthScale

/**
 * Clips tab: full-screen vertical feed cut from the feed catalogue. Every
 * page is a real title from the loaded rows — backdrop, show name, synopsis
 * and a Play action that opens the title player.
 */
@Composable
fun ClipsScreen(nav: Nav) {
    NetflixWidthScale { ClipsScreenBody(nav) }
}

@Composable
private fun ClipsScreenBody(nav: Nav) {
    BackHandler { nav.back() }
    LaunchedEffect(Unit) { Repository.loadHome() }

    val items: List<Title> = Repository.rows
        .filter { it.style != RowStyle.CONTINUE }
        .flatMap { it.items }
        .distinctBy { it.id }
        .filter { it.name.isNotBlank() }
        .take(24)

    val pagerState = rememberPagerState(pageCount = { items.size })

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (items.isEmpty()) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (Repository.loading.value) {
                    CircularProgressIndicator(color = FxColors.Red)
                } else {
                    Text("No clips to show right now.", color = FxColors.TextSecondary, fontSize = 14.sp)
                }
            }
        } else {
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
            ) { page ->
                val t = items[page]
                ClipPage(t, nav)
            }
        }
        // Floating "Clips" marker over the feed, like the original tab header.
        Text(
            "Clips",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 14.dp),
        )
    }
}

@Composable
private fun ClipPage(t: Title, nav: Nav) {
    Box(Modifier.fillMaxSize().clickable { nav.play(t.id) }) {
        val art = t.backdrop.ifBlank { t.widePoster }
        AsyncImage(
            model = art,
            contentDescription = t.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.35f),
                    0.45f to Color.Transparent,
                    0.7f to Color.Black.copy(alpha = 0.72f),
                    1f to Color.Black.copy(alpha = 0.97f),
                ),
            ),
        )
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, bottom = 108.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(width = 4.dp, height = 16.dp).clip(RoundedCornerShape(1.dp))
                        .background(FxColors.Red),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Clip",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                t.name,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (t.synopsis.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    t.synopsis,
                    color = Color(0xFFD2D2D2),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.height(40.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color.White)
                    .clickable { nav.play(t.id) }
                    .padding(horizontal = 26.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Play, null, tint = Color.Black, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(5.dp))
                Text("Play", color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
