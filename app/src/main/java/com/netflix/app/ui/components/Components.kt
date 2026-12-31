package com.netflix.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.netflix.app.R
import com.netflix.app.data.AppState
import com.netflix.app.data.ContinueItem
import com.netflix.app.data.Profile
import com.netflix.app.data.Repository
import com.netflix.app.data.Title
import com.netflix.app.ui.theme.AppFont
import com.netflix.app.ui.theme.FxColors
import kotlin.math.cos
import kotlin.math.sin

fun Modifier.noRippleClick(onClick: () -> Unit): Modifier =
    clickable(interactionSource = null, indication = null, onClick = onClick)

/** Official Netflix letter-N, straight from the brand wordmark (140.803 x 276.742). */
const val N_VIEW_W = 140.803f
const val N_VIEW_H = 276.742f
const val N_ASPECT = N_VIEW_W / N_VIEW_H

/**
 * Netflix N with folded ribbons, traced from the official mark
 * (viewBox 352 x 640): left stem, right stem in deep red; the diagonal ribbon
 * in bright red on top.
 */
const val N_SYM_VIEW_W = 352f
const val N_SYM_VIEW_H = 640f
const val N_SYM_ASPECT = N_SYM_VIEW_W / N_SYM_VIEW_H

private const val N_LEFT_RIBBON = "M 0,0 H 126 V 628 L 0,640 Z"
private const val N_RIGHT_RIBBON = "M 227,0 H 352 V 640 L 227,628 Z"
private const val N_MAIN = "M 0,0 H 126 L 352,640 L 222,626 Z"

val NetflixNLeftRibbon: Path by lazy { PathParser().parsePathString(N_LEFT_RIBBON).toPath() }
val NetflixNRightRibbon: Path by lazy { PathParser().parsePathString(N_RIGHT_RIBBON).toPath() }
val NetflixNMain: Path by lazy { PathParser().parsePathString(N_MAIN).toPath() }
val NetflixNPath: Path by lazy { NetflixNMain }

/** The brand wordmark, exact vector. */
@Composable
fun Wordmark(modifier: Modifier = Modifier, height: Dp = 26.dp) {
    Image(
        painter = painterResource(R.drawable.ic_netflix_wordmark),
        contentDescription = "Netflix",
        contentScale = ContentScale.Fit,
        modifier = modifier.height(height).aspectRatio(1024f / N_VIEW_H),
    )
}

/** Just the N, for tight spots. */
@Composable
fun NMark(modifier: Modifier = Modifier, height: Dp = 16.dp) {
    Canvas(modifier.size(width = height * N_SYM_ASPECT, height = height)) {
        val s = size.height / N_SYM_VIEW_H
        withTransform({ scale(s, s, pivot = Offset.Zero) }) {
            drawPath(NetflixNLeftRibbon, Color(0xFFB1060F))
            drawPath(NetflixNRightRibbon, Color(0xFFB1060F))
            drawPath(NetflixNMain, FxColors.Red)
        }
    }
}

/** Classic smiley gradient pair per palette colour (stops measured off the phone tiles). */
private fun smileyGradient(color: Color): Pair<Color, Color> = when (color.toArgb()) {
    0xFF2B7BF5.toInt() -> Color(0xFF086FE6) to Color(0xFF4E9AEE)
    0xFFE5B80B.toInt() -> Color(0xFFE6B208) to Color(0xFFF0CA52)
    0xFFD32F2F.toInt() -> Color(0xFFC62828) to Color(0xFFE57373)
    0xFF7E57C2.toInt() -> Color(0xFF6A45B5) to Color(0xFFA583E0)
    0xFF2E7D32.toInt() -> Color(0xFF256B29) to Color(0xFF66BB6A)
    0xFFEF6C00.toInt() -> Color(0xFFE56000) to Color(0xFFFFA040)
    else -> lerp(color, Color.Black, 0.14f) to lerp(color, Color.White, 0.16f)
}

/**
 * Real Netflix classic smiley: vertical colour gradient, two white eyes and the
 * off-centre white smile traced from the phone's blue/yellow tiles (216 px tile:
 * eyes at x 42.5 / 173, y 71.5 r 12.5; smile x 91..183, dip to y 131, 9 px stroke).
 */
@Composable
fun ClassicSmileyArt(color: Color, modifier: Modifier = Modifier) {
    val (top, bottom) = remember(color) { smileyGradient(color) }
    Canvas(modifier) {
        val s = size.minDimension
        drawRect(Brush.verticalGradient(listOf(top, bottom), startY = 0f, endY = size.height))
        drawCircle(Color.White, radius = 0.058f * s, center = Offset(0.197f * s, 0.331f * s))
        drawCircle(Color.White, radius = 0.058f * s, center = Offset(0.801f * s, 0.331f * s))
        val smile = Path().apply {
            moveTo(0.421f * s, 0.560f * s)
            quadraticBezierTo(0.634f * s, 0.652f * s, 0.847f * s, 0.560f * s)
        }
        drawPath(smile, Color.White, style = Stroke(width = 0.044f * s, cap = StrokeCap.Round))
    }
}

/**
 * Real Netflix "kids" profile tile: four gradient stripes (green→purple,
 * amber→red, pink→magenta, lavender→blue) with the red "kids" wordmark inside a
 * white bubble outline (152 × 72 px ink on the 216 px tile).
 */
@Composable
fun KidsAvatarArt(tile: Dp, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val fs = (tile.value * 0.355f).sp
    val outlineRadius = with(density) { tile.toPx() * 0.045f }
    val layout = remember(tile, fs) {
        measurer.measure(
            "kids",
            TextStyle(color = Color(0xFFE50914), fontSize = fs, fontWeight = FontWeight.ExtraBold, fontFamily = AppFont),
        )
    }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        fun band(x0: Float, x1: Float, top: Color, bottom: Color) {
            drawRect(
                brush = Brush.verticalGradient(listOf(top, bottom), startY = 0f, endY = h),
                topLeft = Offset(x0 * w, 0f),
                size = Size((x1 - x0) * w, h),
            )
        }
        band(0f, 0.19f, Color(0xFF2B822C), Color(0xFF9537B9))
        band(0.19f, 0.44f, Color(0xFFFDC045), Color(0xFFD6473C))
        band(0.44f, 0.77f, Color(0xFFFE6AC6), Color(0xFFF033B0))
        band(0.77f, 1f, Color(0xFFCCB9FE), Color(0xFF1F71EE))
        val lw = layout.size.width.toFloat()
        val lh = layout.size.height.toFloat()
        val cx = (w - lw) / 2f
        val cy = (h - lh) / 2f
        // Thick white bubble outline built from a ring of offset draws, then red fill.
        for (i in 0 until 16) {
            val a = i * (Math.PI * 2.0 / 16.0)
            drawText(
                layout,
                color = Color.White,
                topLeft = Offset(cx + (cos(a) * outlineRadius).toFloat(), cy + (sin(a) * outlineRadius).toFloat()),
            )
        }
        drawText(layout, color = Color(0xFFE50914), topLeft = Offset(cx, cy))
    }
}

/** Real Netflix avatar art: rainbow "kids" tile, picked artwork, or the classic smiley. */
@Composable
fun ProfileAvatar(profile: Profile, size: Dp, modifier: Modifier = Modifier, corner: Dp = 6.dp) {
    Box(
        modifier.size(size).clip(RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center,
    ) {
        when {
            profile.isKids -> KidsAvatarArt(tile = size, modifier = Modifier.fillMaxSize())
            profile.avatarUrl.isNotBlank() -> AsyncImage(
                model = profile.avatarUrl,
                contentDescription = profile.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            else -> ClassicSmileyArt(color = profile.color, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
fun Poster(url: String, modifier: Modifier = Modifier, corner: Dp = 4.dp) {
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(RoundedCornerShape(corner)).background(FxColors.Card),
    )
}

// Measured from the real Netflix app on the phone (SM-S921B, 1080 px @ 480 dpi
// = 3 px/dp, 360 dp wide): every home-rail boxart is 302 x 423 px =
// 100.67 x 141 dp (ratio 302/423), 4 dp corners, 12 dp rail inset, 6 dp gap.
val NetflixPosterWidth = 100.67.dp
val NetflixPosterAspect = 302f / 423f

@Composable
fun PosterCard(t: Title, width: Dp = NetflixPosterWidth, showTop10Badge: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .width(width)
            .aspectRatio(NetflixPosterAspect)
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick),
    ) {
        Poster(t.poster, Modifier.fillMaxSize())
        if (showTop10Badge && t.top10Rank != null && t.top10Rank <= 10) {
            Top10Badge(Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable
fun Top10Badge(modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(FxColors.Red, RoundedCornerShape(bottomStart = 3.dp))
            .padding(horizontal = 3.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("TOP", color = Color.White, fontSize = 6.sp, fontWeight = FontWeight.Bold, lineHeight = 7.sp)
        Text("10", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black, lineHeight = 10.sp)
    }
}

@Composable
fun Top10Card(t: Title, onClick: () -> Unit) {
    // Real Top 10 rail (phone dump): 141 dp tall; poster 100.67 x 141 dp sits 35 dp
    // into the cell for ranks 1-9 (52.67 dp for rank 10), with a 15.33 dp tail
    // before the 6 dp rail gap. The white outlined numeral is ~61 dp tall, its
    // baseline 2 dp above the poster bottom, and slips under the boxart edge.
    // The real rail's boxart carries no red TOP 10 tag (that badge only shows
    // on the regular rails).
    val rank = t.top10Rank ?: 0
    val numberWidth = if (rank >= 10) 52.67.dp else 35.dp
    Row(Modifier.height(141.dp).clickable(onClick = onClick), verticalAlignment = Alignment.Bottom) {
        Box(Modifier.width(numberWidth).fillMaxHeight(), contentAlignment = Alignment.BottomStart) {
            Text(
                "$rank",
                style = TextStyle(
                    fontSize = 85.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-4).sp,
                    lineHeight = 85.sp,
                    drawStyle = Stroke(width = 3f),
                    fontFamily = com.netflix.app.ui.theme.AppFont,
                ),
                color = Color.White,
                softWrap = false,
                maxLines = 1,
                overflow = TextOverflow.Visible,
                modifier = Modifier
                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                    // Baseline sits ~84.3 dp below the line-box top at 85 sp; drop
                    // the box 22.5 dp past the card bottom so the glyph bottoms
                    // out 2 dp above the poster edge like the phone capture.
                    .offset(y = 22.5.dp),
            )
        }
        PosterCard(t, showTop10Badge = false, onClick = onClick)
        Spacer(Modifier.width(15.33.dp))
    }
}

@Composable
fun ContinueCard(item: ContinueItem, onPlay: () -> Unit, onInfo: () -> Unit, onMore: () -> Unit = onInfo) {
    // Traced from the real Netflix phone capture (772 px → 360 dp):
    // 100.67 dp card, 6 dp rail gap, art 216×304 px (0.71 ratio), 5 dp corners,
    // footer #161616: 32 dp outlined info glyph + 1 dp #616161 divider + 3-dot
    // glyph; 4 dp rounded progress bar inset 6 dp with #979797 track.
    Column(
        Modifier.width(NetflixPosterWidth).clip(RoundedCornerShape(5.dp)).background(Color(0xFF161616)),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(216f / 304f).clickable(onClick = onPlay)) {
            Poster(item.title.poster, Modifier.fillMaxSize(), 0.dp)
            ContinuePlayOverlay(Modifier.align(Alignment.Center).size(40.dp))
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp).height(4.dp)
                .clip(RoundedCornerShape(50)).background(Color(0xFF979797)),
        ) {
            Box(
                Modifier.fillMaxWidth(item.progress.coerceIn(0f, 1f)).fillMaxHeight()
                    .background(FxColors.Red),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().padding(start = 9.3.dp).height(32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(32.dp).semantics { contentDescription = "More info" }.clickable(onClick = onInfo),
            ) { ContinueInfoGlyph() }
            Spacer(Modifier.width(9.3.dp))
            Box(Modifier.width(1.dp).height(24.5.dp).background(Color(0xFF616161)))
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .semantics { contentDescription = "More options" }.clickable(onClick = onMore),
                contentAlignment = Alignment.Center,
            ) { ContinueDotsGlyph() }
        }
        Spacer(Modifier.height(3.7.dp))
    }
}

/** Real Continue Watching play control: 40 dp white ring, 45% black fill, right-shifted triangle. */
@Composable
private fun ContinuePlayOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        val cx = size.width / 2f
        val cy = size.height / 2f
        val stroke = 1.9.dp.toPx()
        drawCircle(Color.Black.copy(alpha = 0.45f), radius = s / 2f - stroke / 2f)
        drawCircle(Color.White, radius = s / 2f - stroke / 2f, style = Stroke(stroke))
        val path = Path().apply {
            moveTo(cx - 4.9.dp.toPx(), cy - 7.25.dp.toPx())
            lineTo(cx + 8.2.dp.toPx(), cy)
            lineTo(cx - 4.9.dp.toPx(), cy + 7.25.dp.toPx())
            close()
        }
        drawPath(path, Color.White, style = androidx.compose.ui.graphics.drawscope.Fill)
        drawPath(
            path, Color.White,
            style = Stroke(width = 1.2.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round),
        )
    }
}

/** Outlined circle "i": 2.8 dp ring, dot at 30% height, 2.8 dp stem. */
@Composable
private fun ContinueInfoGlyph() {
    Canvas(Modifier.fillMaxSize()) {
        val s = size.minDimension
        val stroke = 2.8.dp.toPx()
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(Color.White, radius = (s - stroke) / 2f, center = c, style = Stroke(stroke))
        val cx = size.width / 2f
        drawCircle(Color.White, radius = 1.85.dp.toPx(), center = Offset(cx, s * 0.301f))
        drawLine(
            Color.White,
            start = Offset(cx, s * 0.301f + 1.85.dp.toPx() + 2.8.dp.toPx() + 0.4.dp.toPx()),
            end = Offset(cx, s * 0.735f - stroke / 2f),
            strokeWidth = stroke, cap = StrokeCap.Round,
        )
    }
}

/** Vertical three-dot overflow: 3.7 dp dots at 8 dp pitch. */
@Composable
private fun ContinueDotsGlyph() {
    Canvas(Modifier.width(4.dp).height(20.dp)) {
        val r = 1.85.dp.toPx()
        val cx = size.width / 2f
        listOf(1.9.dp.toPx(), 9.75.dp.toPx(), 17.65.dp.toPx()).forEach { y ->
            drawCircle(Color.White, radius = r, center = Offset(cx, y))
        }
    }
}

/** Netflix's circular play control: thin grey ring with a white triangle. */
@Composable
fun PlayCircleButton(size: Dp = 40.dp, onClick: () -> Unit) {
    Canvas(
        Modifier.size(size).semantics { contentDescription = "Play" }.noRippleClick(onClick),
    ) {
        val s = this.size.minDimension
        drawCircle(
            color = Color(0xFF8A8A8A),
            radius = s / 2f - 1.dp.toPx(),
            style = Stroke(width = 1.4.dp.toPx()),
        )
        val path = Path().apply {
            moveTo(s * 0.40f, s * 0.31f)
            lineTo(s * 0.70f, s * 0.50f)
            lineTo(s * 0.40f, s * 0.69f)
            close()
        }
        drawPath(path, Color.White)
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text, color = Color.White, fontSize = 18.65.sp, lineHeight = 27.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(start = 12.dp, end = 12.dp, top = 15.dp, bottom = 5.dp),
        maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun PosterRow(items: List<Title>, width: Dp = NetflixPosterWidth, onClick: (Title) -> Unit) {
    LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(items, key = { it.id }) { PosterCard(it, width) { onClick(it) } }
    }
}

@Composable
fun IconAction(icon: ImageVector, label: String, tint: Color = Color.White, onClick: () -> Unit) {
    IconActionCustom(label = label, onClick = onClick) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(26.dp))
    }
}

@Composable
fun IconActionCustom(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    Column(
        Modifier.then(modifier).width(78.dp).noRippleClick(onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(28.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            color = FxColors.TextSecondary,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun MaturityBadge(text: String) {
    Text(
        text, color = Color.White, fontSize = 11.sp,
        modifier = Modifier.background(Color(0xFF4D4D4D), RoundedCornerShape(2.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

/** Netflix's HD mark: a small landscape rectangle with a thick pale border. */
@Composable
fun HdBadge() {
    Box(
        Modifier
            .size(width = 26.dp, height = 17.dp)
            .border(1.5.dp, Color(0xFFBFBFBF), RoundedCornerShape(2.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "HD",
            color = Color(0xFFBFBFBF),
            fontSize = 9.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp,
        )
    }
}

@Composable
fun currentProfile(): Profile {
    val stored = AppState.profile.value
    return stored?.let { s -> Repository.profiles.firstOrNull { it.id == s.id } }
        ?: Repository.profiles.firstOrNull()
        ?: Profile("none", "", Color(0xFF2B7BF5), 0)
}
