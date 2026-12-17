package com.netflix.app.hotstar.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.netflix.app.hotstar.data.HsDownloadRow
import com.netflix.app.hotstar.data.HsDownloads
import com.netflix.app.hotstar.data.HsSite
import com.netflix.app.ui.components.AppIcons
import kotlin.math.roundToInt

private val DlBg = Color(0xFF0B0B10)
private val DlSheetBg = Color(0xFF16181E)
private val DlLabel = Color(0xFFC3C8D4)
private val DlAmber = Color(0xFFF0A43A)

// ------------------------------------------------------------------ ring / glyphs

/**
 * The app's download ring: thin track with a white arc that grows clockwise
 * from 12 o'clock. null renders the indeterminate "Starting" spinner.
 */
@Composable
internal fun HsProgressRing(
    progress: Float?,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    val animated by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450, easing = LinearEasing),
        label = "hsRing",
    )
    val spin = rememberInfiniteTransition(label = "hsRingSpin")
    val rotation by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "hsRingRot",
    )
    Canvas(modifier) {
        val stroke = 2.2.dp.toPx()
        val r = (size.minDimension - stroke) / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        if (progress != null) {
            drawCircle(color.copy(alpha = 0.35f), radius = r, center = c, style = Stroke(stroke))
        }
        if (progress == null) {
            drawArc(
                color = color,
                startAngle = rotation - 90f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2, r * 2),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        } else if (animated > 0.001f) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                topLeft = Offset(c.x - r, c.y - r),
                size = Size(r * 2, r * 2),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
    }
}

/** Paused: amber download mark over a small progress bar. */
@Composable
internal fun HsPausedBadge(percent: Int, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            AppIcons.HsDownload,
            null,
            tint = DlAmber,
            modifier = Modifier.size(size),
        )
        Spacer(Modifier.height(2.dp))
        Box(Modifier.width(size).height(2.5.dp).background(DlAmber.copy(alpha = 0.3f))) {
            Box(
                Modifier.fillMaxWidth((percent / 100f).coerceIn(0f, 1f)).height(2.5.dp).background(DlAmber),
            )
        }
    }
}

/** Completed: full ring with a check inside. */
@Composable
internal fun HsDoneBadge(modifier: Modifier = Modifier, size: Dp = 26.dp) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color.White, style = Stroke(2.2.dp.toPx()))
        }
        Icon(AppIcons.Check, null, tint = Color.White, modifier = Modifier.size(size * 0.55f))
    }
}

// --------------------------------------------------------------- action-row slot

/**
 * The movie title page's Download action: idle icon, "Starting" spinner,
 * "N% Done" ring, amber "Paused", or "Downloaded" check — with the same label
 * line as the other actions.
 */
@Composable
internal fun HsDownloadAction(
    playId: String,
    starting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = HsDownloads.status(playId)
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(28.dp), contentAlignment = Alignment.Center) {
            when {
                starting || (status != null && !status.completed && !status.paused && status.percent <= 0) ->
                    HsProgressRing(null, Modifier.size(26.dp))
                status == null ->
                    Icon(AppIcons.HsDownload, "Download", tint = Color.White, modifier = Modifier.size(24.dp))
                status.completed -> HsDoneBadge(Modifier, 26.dp)
                status.paused -> HsPausedBadge(status.percent, Modifier, 22.dp)
                else -> HsProgressRing(status.percent / 100f, Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                starting || (status != null && !status.completed && !status.paused && status.percent <= 0) -> "Starting"
                status == null -> "Download"
                status.completed -> "Downloaded"
                status.paused -> "Paused"
                else -> "${status.percent}% Done"
            },
            color = DlLabel,
            fontSize = 12.sp,
            maxLines = 1,
        )
    }
}

/** Compact download button for an episode row (series detail / player sheet / downloads). */
@Composable
internal fun HsEpisodeDownload(
    playId: String,
    starting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = HsDownloads.status(playId)
    Box(
        modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when {
            starting || (status != null && !status.completed && !status.paused && status.percent <= 0) ->
                HsProgressRing(null, Modifier.size(26.dp))
            status == null ->
                Icon(AppIcons.HsDownload, "Download", tint = Color.White, modifier = Modifier.size(24.dp))
            status.completed -> HsDoneBadge(Modifier, 26.dp)
            status.paused -> HsPausedBadge(status.percent, Modifier, 22.dp)
            else -> HsProgressRing(status.percent / 100f, Modifier.size(26.dp))
        }
    }
}

// --------------------------------------------------------------------- sheets

/** Bottom dialog: Pause/Resume + N%, Cancel/Delete Download, View All Downloads. */
@Composable
internal fun HsDownloadOptionsSheet(
    title: String,
    playId: String,
    onDismiss: () -> Unit,
    onViewAll: () -> Unit,
) {
    val status = HsDownloads.status(playId)
    HsBottomDialog(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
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
        if (status != null && !status.completed) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                    if (status.paused) HsDownloads.resume(status.id) else HsDownloads.pause(status.id)
                    onDismiss()
                }.padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                    HsProgressRing(status.percent / 100f, Modifier.size(20.dp))
                }
                Spacer(Modifier.width(16.dp))
                Text(
                    if (status.paused) "Resume Download" else "Pause Download",
                    color = Color.White,
                    fontSize = 16.sp,
                    modifier = Modifier.weight(1f),
                )
                Text("${status.percent}%", color = DlLabel, fontSize = 15.sp)
            }
        }
        if (status != null) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                    HsDownloads.cancel(status.id)
                    onDismiss()
                }.padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    AppIcons.Delete,
                    null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    if (status.completed) "Delete Download" else "Cancel Download",
                    color = Color.White,
                    fontSize = 16.sp,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                onDismiss()
                onViewAll()
            }.padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.HsDownload, null, tint = Color.White, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(16.dp))
            Text("View All Downloads", color = Color.White, fontSize = 16.sp)
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** "Select Quality": quality chips, default checkbox, gradient Start Download. */
@Composable
internal fun HsQualitySheet(
    initial: Int,
    onDismiss: () -> Unit,
    onStart: (qualityIndex: Int, makeDefault: Boolean) -> Unit,
) {
    var selected by remember { mutableIntStateOf(initial.coerceIn(0, HsDownloads.qualities.size - 1)) }
    var makeDefault by remember { mutableStateOf(false) }
    HsBottomDialog(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Select Quality",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Icon(
                AppIcons.Close,
                "Close",
                tint = Color(0xFFC3C8D4),
                modifier = Modifier.size(26.dp).clip(CircleShape).clickable(onClick = onDismiss).padding(2.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF262932)))
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HsDownloads.qualities.forEachIndexed { i, q ->
                val active = i == selected
                Column(
                    Modifier.weight(1f).height(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) Color(0xFF2A3346) else Color(0xFF1F2227))
                        .border(1.dp, if (active) Color.White else Color(0xFF2E323C), RoundedCornerShape(10.dp))
                        .clickable { selected = i },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(q.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF262932)))
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { makeDefault = !makeDefault }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(22.dp).clip(RoundedCornerShape(4.dp))
                    .background(if (makeDefault) Color.White else Color.Transparent)
                    .border(1.5.dp, if (makeDefault) Color.White else Color(0xFFB9BEC9), RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (makeDefault) {
                    Icon(AppIcons.Check, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.width(14.dp))
            Text("Set as default quality for downloads", color = Color.White, fontSize = 16.sp)
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(8.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF1E88FF), Color(0xFFB22BC0), Color(0xFFE91E63)),
                    ),
                )
                .clickable { onStart(selected, makeDefault) },
            contentAlignment = Alignment.Center,
        ) {
            Text("Start Download", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
internal fun HsBottomDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier.fillMaxSize().background(Color(0x99000000)).clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onDismiss() },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(DlSheetBg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {}
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 20.dp),
            ) { content() }
        }
    }
}

// ------------------------------------------------------------------ downloads pages

/**
 * The Downloads page: series grouped into one row ("Downloading N Episode") that
 * opens the per-season episode list, movies listed with runtime · size and a
 * live ring / paused mark / check.
 */
@Composable
internal fun HotstarDownloadsScreen(
    onBack: () -> Unit,
    onOpenSeries: (titleId: String, title: String) -> Unit,
    onPlayOffline: (requestId: String) -> Unit,
) {
    val rows = HsDownloads.rows()
    var options by remember { mutableStateOf<HsDownloadRow?>(null) }

    // Series collapse into one row per show; movies stay individual. Keep first-seen order.
    val seriesGroups = LinkedHashMap<String, MutableList<HsDownloadRow>>()
    val items = ArrayList<Any>()
    rows.forEach { r ->
        if (r.isSeries) {
            val list = seriesGroups.getOrPut(r.titleId) { ArrayList() }
            if (list.isEmpty()) items += r.titleId
            list += r
        } else {
            items += r
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(DlBg),
        contentPadding = PaddingValues(bottom = 60.dp),
    ) {
        item {
            Spacer(Modifier.statusBarsPadding().height(6.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    AppIcons.Back,
                    "Back",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onBack).padding(2.dp),
                )
                Spacer(Modifier.width(14.dp))
                Text("Downloads", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
        }
        items(items) { item ->
            when (item) {
                is HsDownloadRow -> {
                    val r = item
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            if (r.completed) onPlayOffline(r.requestId) else options = r
                        }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = r.poster,
                            contentDescription = r.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.width(110.dp).aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(8.dp)).background(Color(0xFF15161A)),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                r.title,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val size = formatHsSize(r.estimatedBytes)
                            val sub = listOf(r.episodeMeta, size).filter { it.isNotBlank() }.joinToString(" · ")
                            if (sub.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(sub, color = DlLabel, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                            when {
                                r.completed -> HsDoneBadge(Modifier, 26.dp)
                                r.paused -> HsPausedBadge(r.percent, Modifier, 24.dp)
                                r.percent <= 0 -> HsProgressRing(null, Modifier.size(24.dp))
                                else -> HsProgressRing(r.percent / 100f, Modifier.size(24.dp))
                            }
                        }
                    }
                }
                else -> {
                    val titleId = item as String
                    val group = seriesGroups[titleId].orEmpty()
                    val first = group.firstOrNull()
                    val title = first?.title.orEmpty()
                    val done = group.count { it.completed }
                    val total = group.size
                    val subtitle = if (done >= total) {
                        "$total Episode" + (if (total == 1) "" else "s")
                    } else {
                        "Downloading $total Episode" + (if (total == 1) "" else "s")
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpenSeries(titleId, title) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AsyncImage(
                            model = first?.poster.orEmpty(),
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.width(110.dp).aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(8.dp)).background(Color(0xFF15161A)),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                title,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(subtitle, color = DlLabel, fontSize = 13.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Icon(
                            AppIcons.ChevronRight,
                            "Open",
                            tint = Color(0xFFC3C8D4),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }

    options?.let { r ->
        HsDownloadOptionsSheet(
            title = r.title,
            playId = r.playId,
            onDismiss = { options = null },
            onViewAll = { options = null },
        )
    }
}

/** Per-show downloads page: Season N -> episode rows with ring / paused / done. */
@Composable
internal fun HotstarSeriesDownloadsScreen(
    titleId: String,
    title: String,
    onBack: () -> Unit,
    onPlayOffline: (requestId: String) -> Unit,
) {
    val rows = HsDownloads.rows().filter { it.titleId == titleId && it.isSeries }
    var options by remember { mutableStateOf<HsDownloadRow?>(null) }

    LazyColumn(
        Modifier.fillMaxSize().background(DlBg),
        contentPadding = PaddingValues(bottom = 60.dp),
    ) {
        item {
            Spacer(Modifier.statusBarsPadding().height(6.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    AppIcons.Back,
                    "Back",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onBack).padding(2.dp),
                )
                Spacer(Modifier.width(14.dp))
                Text(
                    title,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        val seasons = rows.groupBy { seasonOf(it) }
        seasons.forEach { (season, eps) ->
            item {
                Text(
                    "Season $season",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
                )
            }
            items(eps, key = { it.requestId }) { r ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        if (r.completed) onPlayOffline(r.requestId) else options = r
                    }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = HsSite.episode(r.playId),
                        contentDescription = r.episodeTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.width(110.dp).aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(8.dp)).background(Color(0xFF15161A)),
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            r.episodeTitle.ifBlank { r.episode.ifBlank { r.title } },
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val size = formatHsSize(r.estimatedBytes)
                        val sub = listOf(r.episodeMeta, size).filter { it.isNotBlank() }.joinToString(" · ")
                        if (sub.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(sub, color = DlLabel, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                        when {
                            r.completed -> HsDoneBadge(Modifier, 26.dp)
                            r.paused -> HsPausedBadge(r.percent, Modifier, 24.dp)
                            r.percent <= 0 -> HsProgressRing(null, Modifier.size(24.dp))
                            else -> HsProgressRing(r.percent / 100f, Modifier.size(24.dp))
                        }
                    }
                }
            }
        }
    }

    options?.let { r ->
        HsDownloadOptionsSheet(
            title = r.episodeTitle.ifBlank { r.title },
            playId = r.playId,
            onDismiss = { options = null },
            onViewAll = { options = null },
        )
    }
}

private fun seasonOf(r: HsDownloadRow): Int =
    Regex("S(\\d+)").find(r.episode)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1

internal fun formatHsSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        val gb = mb / 1024.0
        (if (gb >= 10.0) "%.0f" else "%.1f").format(gb).trimEnd('0').trimEnd('.') + " GB"
    } else {
        "${mb.roundToInt().coerceAtLeast(1)} MB"
    }
}
