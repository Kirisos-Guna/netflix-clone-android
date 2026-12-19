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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
private val DlAmber = Color(0xFFBC7100)

// ------------------------------------------------------------------ ring / glyphs
// Traced 1:1 from the real JioHotstar app (1080 px @ 420 dpi -> 2.625 px/dp):
//   idle arrow   37 x 38 px = 14.1 x 14.5 dp: 3 px stem + chevron (tip at row 30) over a 3 px tray line
//   done mark    37 x 33 px = 14.1 x 12.6 dp: 33 x 23 px tick over a 3 px underline (7 px gap);
//                episode rows show the bare tick without the underline
//   paused mark  35 x 38 px = 13.3 x 14.5 dp: amber arrow (same glyph) over a 3 px progress bar
//                (track #212226, fill #BC7100)
//   progress     43 px ring = 16.4 dp, 3.5 px stroke; white pie wedge from 12 o'clock
//   starting     slot 35 x 42 px = 13.3 x 16 dp: compact head hovers at the top, stretches and
//                slams onto the tray (wings flare, tray ripples), resets — ~1.15 s loop
//   action label grey = #B0B0B3

/** Idle download arrow: stem + chevron over the tray line (14.1 x 14.5 dp). */
@Composable
internal fun HsDownloadGlyph(modifier: Modifier = Modifier, width: Dp = 14.5.dp) {
    Canvas(modifier.size(width = width, height = width * 38f / 37f)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val stem = 1.05.dp.toPx()
        val wing = 1.3.dp.toPx()
        val lineStroke = 1.15.dp.toPx()
        val tipY = h * 29.5f / 38f
        val wingTop = h * 14f / 38f
        drawLine(Color.White, Offset(cx, stem / 2f), Offset(cx, tipY), stem, StrokeCap.Round)
        drawLine(Color.White, Offset(w * 0.068f, wingTop), Offset(cx, tipY), wing, StrokeCap.Round)
        drawLine(Color.White, Offset(w * 0.932f, wingTop), Offset(cx, tipY), wing, StrokeCap.Round)
        val lineY = h * 36f / 38f
        drawLine(
            Color.White,
            Offset(lineStroke / 2f, lineY),
            Offset(w - lineStroke / 2f, lineY),
            lineStroke,
            StrokeCap.Round,
        )
    }
}

/**
 * "Starting" state on the real app (frames s0-s3): a compact arrow hovers at
 * the top of the slot, stretches downward and slams onto the tray with flared
 * wings, then vanishes leaving a short ripple under the line — 1.15 s loop.
 */
@Composable
internal fun HsStartingArrow(modifier: Modifier = Modifier, size: Dp = 16.dp) {
    val t = rememberInfiniteTransition(label = "hsStart")
    val p by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing), RepeatMode.Restart),
        label = "hsStartPhase",
    )
    Canvas(modifier.size(width = size * 35f / 42f, height = size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val stem = 1.05.dp.toPx()
        val wing = 1.3.dp.toPx()
        val lineStroke = 1.15.dp.toPx()
        val lineY = h * 39f / 42f

        // Tray line.
        drawLine(
            Color.White,
            Offset(lineStroke / 2f, lineY),
            Offset(w - lineStroke / 2f, lineY),
            lineStroke,
            StrokeCap.Round,
        )

        // Arrow: hover compact at top -> stretch and slam onto the tray -> fade out.
        val visible = when {
            p < 0.06f -> p / 0.06f
            p <= 0.60f -> 1f
            p < 0.66f -> 1f - (p - 0.60f) / 0.06f
            else -> 0f
        }.coerceIn(0f, 1f)
        if (visible > 0.01f) {
            val u = ((p - 0.42f) / 0.16f).coerceIn(0f, 1f).let { it * it }
            val bob = if (p < 0.42f) h * 0.012f * kotlin.math.sin((p / 0.42f) * 18f) else 0f
            val topY = stem * 0.5f + (h * 0.43f - stem * 0.5f) * u + bob
            val tipY = h * 0.20f + (h * 1.00f - h * 0.20f) * u + bob
            val outer = w * (0.25f + 0.22f * u)
            val wingFrac = 0.02f + 0.54f * u
            val wingTop = topY + (tipY - topY) * wingFrac
            val color = Color.White.copy(alpha = visible)
            drawLine(color, Offset(cx, topY), Offset(cx, tipY), stem, StrokeCap.Round)
            val wings = Path().apply {
                moveTo(cx - outer, wingTop)
                cubicTo(
                    cx - outer * 0.55f, wingTop + (tipY - wingTop) * 0.12f,
                    cx - outer * 0.22f, wingTop + (tipY - wingTop) * 0.58f,
                    cx, tipY,
                )
                moveTo(cx + outer, wingTop)
                cubicTo(
                    cx + outer * 0.55f, wingTop + (tipY - wingTop) * 0.12f,
                    cx + outer * 0.22f, wingTop + (tipY - wingTop) * 0.58f,
                    cx, tipY,
                )
            }
            drawPath(wings, color, style = Stroke(wing, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        // Post-impact ripple: short bright bar under the tray centre, shrinking away.
        if (p >= 0.58f && p < 0.92f) {
            val k = 1f - (p - 0.58f) / 0.34f
            val half = w * 0.34f * k
            if (half > 1f) {
                drawLine(
                    Color.White,
                    Offset(cx - half, lineY + h * 0.055f),
                    Offset(cx + half, lineY + h * 0.055f),
                    lineStroke,
                    StrokeCap.Round,
                )
            }
        }
    }
}

/**
 * The app's download ring: thin white circle with a white pie wedge filling
 * clockwise from 12 o'clock to the progress fraction (wedge meets the ring's
 * inner edge). Draw at ~16.5-17 dp.
 */
@Composable
internal fun HsProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450, easing = LinearEasing),
        label = "hsRing",
    )
    Canvas(modifier) {
        val stroke = 1.33.dp.toPx()
        val r = size.minDimension / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color, radius = r - stroke / 2f, center = c, style = Stroke(stroke))
        if (animated > 0.001f) {
            val inner = (r - stroke).coerceAtLeast(0f)
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = true,
                topLeft = Offset(c.x - inner, c.y - inner),
                size = Size(inner * 2f, inner * 2f),
            )
        }
    }
}

/** Paused: amber download arrow with a mini progress bar underneath (13.3 x 14.5 dp). */
@Composable
internal fun HsPausedBadge(percent: Int, modifier: Modifier = Modifier, size: Dp = 14.5.dp) {
    Canvas(modifier.size(width = size * 35f / 38f, height = size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val stem = 1.05.dp.toPx()
        val wing = 1.3.dp.toPx()
        val barH = 1.15.dp.toPx()
        val tipY = h * 29.5f / 38f
        val wingTop = h * 14f / 38f
        drawLine(DlAmber, Offset(cx, stem / 2f), Offset(cx, tipY), stem, StrokeCap.Round)
        drawLine(DlAmber, Offset(w * 0.068f, wingTop), Offset(cx, tipY), wing, StrokeCap.Round)
        drawLine(DlAmber, Offset(w * 0.932f, wingTop), Offset(cx, tipY), wing, StrokeCap.Round)
        val barY = h - barH / 2f - 0.35.dp.toPx()
        val barStart = barH / 2f
        val barEnd = w - barH / 2f
        drawLine(Color(0xFF212226), Offset(barStart, barY), Offset(barEnd, barY), barH, StrokeCap.Round)
        val frac = percent.coerceIn(0, 100) / 100f
        if (frac > 0.02f) {
            drawLine(
                DlAmber,
                Offset(barStart, barY),
                Offset(barStart + (barEnd - barStart) * frac, barY),
                barH,
                StrokeCap.Round,
            )
        }
    }
}

/**
 * Completed mark traced from the app: 33 x 23 px tick over a 37 x 3 px
 * underline (overall 37 x 33 px = 14.1 x 12.6 dp). Episode rows carry the bare
 * tick (`underline = false`), the movie action row carries tick + underline.
 */
@Composable
internal fun HsDoneBadge(modifier: Modifier = Modifier, width: Dp = 14.dp, underline: Boolean = true) {
    val aspect = if (underline) 33f / 37f else 23f / 33f
    Canvas(modifier.size(width = width, height = width * aspect)) {
        val w = this.size.width
        val h = this.size.height
        val inset = if (underline) w * 2f / 37f else 0f
        val tw = w - inset * 2f
        val th = if (underline) h * 23f / 33f else h
        val stroke = (tw * 3.5f / 33f).coerceAtLeast(1.2.dp.toPx())
        val check = Path().apply {
            moveTo(inset + tw * 0.085f, th * 0.45f)
            lineTo(inset + tw * 0.34f, th * 0.88f)
            lineTo(inset + tw * 0.935f, th * 0.085f)
        }
        drawPath(check, Color.White, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (underline) {
            val lineStroke = 1.15.dp.toPx()
            val lineY = h - lineStroke * 0.65f
            drawLine(
                Color.White,
                Offset(lineStroke * 0.6f, lineY),
                Offset(w - lineStroke * 0.6f, lineY),
                lineStroke,
                StrokeCap.Round,
            )
        }
    }
}

// --------------------------------------------------------------- action-row slot

/**
 * The movie title page's Download action, states measured from the app:
 * Download -> Starting (arrow-drop loop) -> "N% Done" (radial ring) ->
 * Paused (amber arrow + bar) -> Downloaded (tick over a line).
 */
@Composable
internal fun HsDownloadAction(
    playId: String,
    starting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = HsDownloads.status(playId)
    val zero = status != null && !status.completed && !status.paused && status.percent <= 0
    Column(
        modifier.clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(28.dp), contentAlignment = Alignment.Center) {
            when {
                starting || zero -> HsStartingArrow(Modifier, 16.dp)
                status == null -> HsDownloadGlyph(Modifier, 14.5.dp)
                status.completed -> HsDoneBadge(Modifier, 14.dp, underline = true)
                status.paused -> HsPausedBadge(status.percent, Modifier, 14.5.dp)
                else -> HsProgressRing(status.percent / 100f, Modifier.size(17.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                starting || zero -> "Starting"
                status == null -> "Download"
                status.completed -> "Downloaded"
                status.paused -> "Paused"
                else -> "${status.percent}% Done"
            },
            color = Color(0xFFB0B0B3),
            fontSize = 12.sp,
            maxLines = 1,
        )
    }
}

/**
 * Compact download button for an episode row (series detail / player sheet):
 * Download arrow -> Starting loop -> radial ring -> amber paused -> bare tick.
 */
@Composable
internal fun HsEpisodeDownload(
    playId: String,
    starting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = HsDownloads.status(playId)
    val zero = status != null && !status.completed && !status.paused && status.percent <= 0
    Box(
        modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        when {
            starting || zero -> HsStartingArrow(Modifier, 16.dp)
            status == null -> HsDownloadGlyph(Modifier, 14.5.dp)
            status.completed -> HsDoneBadge(Modifier, 12.6.dp, underline = false)
            status.paused -> HsPausedBadge(status.percent, Modifier, 14.5.dp)
            else -> HsProgressRing(status.percent / 100f, Modifier.size(16.5.dp))
        }
    }
}

// --------------------------------------------------------------------- sheets

/**
 * Bottom dialog: for an active / paused download Pause or Resume + N%, Cancel
 * Download, View All Downloads; for a completed one Watch Now, Delete Download,
 * View All Downloads — the rows the app's sheet carries.
 */
@Composable
internal fun HsDownloadOptionsSheet(
    title: String,
    playId: String,
    onDismiss: () -> Unit,
    onViewAll: () -> Unit,
    onWatchNow: (() -> Unit)? = null,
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
        if (status != null && status.completed && onWatchNow != null) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                    onDismiss()
                    onWatchNow()
                }.padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Play, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(16.dp))
                Text("Watch Now", color = Color.White, fontSize = 16.sp)
            }
        }
        if (status != null && !status.completed) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                    if (status.paused) HsDownloads.resume(status.id) else HsDownloads.pause(status.id)
                    onDismiss()
                }.padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                    if (status.paused) {
                        HsPausedBadge(status.percent, Modifier, 15.dp)
                    } else {
                        HsProgressRing(status.percent / 100f, Modifier.size(17.dp))
                    }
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
            Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                HsDownloadGlyph(Modifier, 17.dp)
            }
            Spacer(Modifier.width(16.dp))
            Text("View All Downloads", color = Color.White, fontSize = 16.sp)
        }
        Spacer(Modifier.height(8.dp))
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

/** Right-hand status slot shared by the downloads lists: ring / paused / tick / overflow. */
@Composable
private fun RowStatusIcon(row: HsDownloadRow) {
    Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
        when {
            row.completed -> HsDoneBadge(Modifier, 12.6.dp, underline = false)
            row.paused -> HsPausedBadge(row.percent, Modifier, 14.5.dp)
            row.percent <= 0 -> HsStartingArrow(Modifier, 16.dp)
            else -> HsProgressRing(row.percent / 100f, Modifier.size(16.5.dp))
        }
    }
}

@Composable
private fun ThumbWithPlay(row: HsDownloadRow, contentDescription: String) {
    Box(
        Modifier.width(110.dp).aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(8.dp)).background(Color(0xFF15161A)),
    ) {
        AsyncImage(
            model = row.poster,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (row.completed) {
            Icon(
                AppIcons.Play,
                null,
                tint = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).size(15.dp),
            )
        }
    }
}

/**
 * The Downloads page: series grouped into one row ("N Episode(s) · size") that
 * opens the per-season episode list, movies listed with runtime · size. The
 * right slot carries the live radial ring / amber paused mark / starting
 * arrow; a completed movie carries the ⋮ sheet (Watch Now · Delete Download).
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
                        ThumbWithPlay(r, r.title)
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
                        if (r.completed) {
                            Box(
                                Modifier.size(34.dp).clip(CircleShape)
                                    .clickable { options = r },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    "Download options",
                                    tint = Color(0xFFC3C8D4),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        } else {
                            RowStatusIcon(r)
                        }
                    }
                }
                else -> {
                    val titleId = item as String
                    val group = seriesGroups[titleId].orEmpty()
                    val first = group.firstOrNull()
                    val title = first?.title.orEmpty()
                    val total = group.size
                    val bytes = group.sumOf { it.estimatedBytes }
                    val size = formatHsSize(bytes)
                    val subtitle = "$total Episode" + (if (total == 1) "" else "s") +
                        (if (size.isNotBlank()) " · $size" else "")
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpenSeries(titleId, title) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.width(110.dp).aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(8.dp)).background(Color(0xFF15161A)),
                        ) {
                            AsyncImage(
                                model = first?.poster.orEmpty(),
                                contentDescription = title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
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
            onWatchNow = { onPlayOffline(r.requestId) },
        )
    }
}

/** Per-show downloads page: Season N -> episode rows with ring / paused / tick / ⋮. */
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
                    ThumbWithPlay(r, r.episodeTitle)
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
                        val runtime = r.episodeMeta.split("·").lastOrNull()?.trim().orEmpty()
                        val sub = listOf(r.episode, runtime, size)
                            .filter { it.isNotBlank() }.joinToString(" · ")
                        if (sub.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(sub, color = DlLabel, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    if (r.completed) {
                        Box(
                            Modifier.size(34.dp).clip(CircleShape)
                                .clickable { options = r },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.MoreVert,
                                "Episode options",
                                tint = Color(0xFFC3C8D4),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    } else {
                        RowStatusIcon(r)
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
            onWatchNow = { onPlayOffline(r.requestId) },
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
