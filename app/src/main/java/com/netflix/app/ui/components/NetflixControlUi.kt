package com.netflix.app.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.rememberLottieComposition
import com.netflix.app.R
import com.netflix.app.ui.theme.FxColors
import com.netflix.app.ui.theme.NavMonoFont
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.hypot

/**
 * Real Netflix My List plus → check animation, driven by the exact Lottie
 * lifted from the Netflix APK (31 frames @ 60 fps, rotate 0→135° with
 * cubic-bezier(0.16, 1, 0.84, 0), bars morph into the check). Render at 24 dp.
 */
@Composable
fun NetflixMyListIcon(
    inList: Boolean,
    modifier: Modifier = Modifier,
    box: Dp = 24.dp,
) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.lottie_my_list_check))
    // The Lottie keyframes carry their own easing (cubic-bezier 0.16,1,0.84,0
    // is the Lottie tangent pair, not a CSS curve). Driving progress with that
    // same bezier a second time froze the morph at 50% — linear time over the
    // real 31-frame / 60 fps composition reproduces the app's motion.
    val progress by animateFloatAsState(
        targetValue = if (inList) 1f else 0f,
        animationSpec = tween(durationMillis = 517, easing = LinearEasing),
        label = "netflixMyList",
    )
    LottieAnimation(
        composition = composition,
        progress = { progress },
        modifier = modifier.size(box),
    )
}

/**
 * Real Netflix player centre Play/Pause control, measured off the phone frame
 * (2340x1080 @ 3 px/dp, button centre (1170, 540)):
 *  - Pause (playing): two rounded bars 14 x 42 dp, 8 dp gap (36 dp total),
 *    1.5 dp corners, centred on the button (ink 108 x 126 px on the phone).
 *  - Play (paused): rounded triangle 37.7 x 40.7 dp — vertical left edge, apex
 *    right, 1.83 dp corners — bbox centre shifted 3.7 dp right of the button
 *    centre so the triangle reads optically centred (ink 113 x 122 px).
 * The old Lottie was a different icon set (sharp-cornered triangle, 10.3 x
 * 46.5 dp bars with a 10.3 dp gap and no rounding), which also parked on its
 * middle frame as a downward triangle. Replaced with the measured shapes; the
 * two states cross-fade with a slight scale ease over 260 ms.
 */
@Composable
fun NetflixPlayPauseIcon(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    box: Dp = 62.dp,
) {
    val t by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = LinearEasing),
        label = "netflixPlayPause",
    )
    Canvas(modifier.size(box)) {
        val s = size.minDimension / 62f          // dp → px inside the 62 dp box
        val cx = size.width / 2f
        val cy = size.height / 2f

        // Pause bars (playing): 14 x 42 dp, 8 dp gap, 1.5 dp corners.
        if (t > 0.001f) {
            val k = (0.88f + 0.12f * t) * s
            val barW = 14f * k
            val barH = 42f * k
            val gap = 8f * k
            val radius = CornerRadius(1.5f * k, 1.5f * k)
            val color = Color.White.copy(alpha = t)
            drawRoundRect(
                color = color,
                topLeft = Offset(cx - gap / 2f - barW, cy - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = radius,
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(cx + gap / 2f, cy - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = radius,
            )
        }

        // Play triangle (paused): corner-circle centres inset from the sharp
        // vertices (-15,-21.4) (-15,21.4) (22.6,0), corner radius 1.83 dp.
        val playAlpha = 1f - t
        if (playAlpha > 0.001f) {
            val k = (0.88f + 0.12f * playAlpha) * s
            val r = 1.83f * k
            val corners = listOf(
                Offset(cx - 13.165f * k, cy - 18.326f * k),
                Offset(cx - 13.165f * k, cy + 18.326f * k),
                Offset(cx + 20.518f * k, cy),
            )
            drawPath(
                path = roundedPolygonPath(corners, r),
                color = Color.White.copy(alpha = playAlpha),
            )
        }
    }
}

/** Rounded polygon: arcs of radius [r] centred on [corners] joined by straight edges. */
private fun roundedPolygonPath(corners: List<Offset>, r: Float): Path {
    val path = Path()
    val n = corners.size
    fun outward(from: Offset, to: Offset): Offset {
        val dx = to.x - from.x
        val dy = to.y - from.y
        val len = hypot(dx, dy).coerceAtLeast(0.0001f)
        return Offset(-dy / len, dx / len)
    }
    val incoming = List(n) { i -> outward(corners[(i + n - 1) % n], corners[i]) }
    val outgoing = List(n) { i -> outward(corners[i], corners[(i + 1) % n]) }
    for (i in 0 until n) {
        val c = corners[i]
        val a1 = Math.toDegrees(atan2(incoming[i].y.toDouble(), incoming[i].x.toDouble())).toFloat()
        val a2 = Math.toDegrees(atan2(outgoing[i].y.toDouble(), outgoing[i].x.toDouble())).toFloat()
        var sweep = a2 - a1
        while (sweep > 180f) sweep -= 360f
        while (sweep < -180f) sweep += 360f
        val start = Offset(c.x + incoming[i].x * r, c.y + incoming[i].y * r)
        if (i == 0) path.moveTo(start.x, start.y) else path.lineTo(start.x, start.y)
        path.arcTo(Rect(c.x - r, c.y - r, c.x + r, c.y + r), a1, sweep, false)
    }
    path.close()
    return path
}

/**
 * Download progress indicator lifted from the detail page frame: 8 white
 * dashes on a 10.2 dp ring (3 dp thick) rotating clockwise, with the 6 dp
 * rounded stop square in the middle. Paused shows the static dashed ring
 * with a white resume triangle.
 */
@Composable
fun NetflixDownloadSpinner(
    modifier: Modifier = Modifier,
    paused: Boolean = false,
    box: Dp = 24.dp,
) {
    val transition = rememberInfiniteTransition(label = "netflixDownloadSpinner")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)),
        label = "netflixDownloadSpinnerAngle",
    )
    Canvas(
        modifier.size(box).semantics {
            contentDescription = if (paused) "Download paused" else "Downloading"
        },
    ) {
        val s = size.minDimension
        val u = s / 24f
        val ringColor = if (paused) Color.White.copy(alpha = 0.85f) else Color.White
        val dash = floatArrayOf(4f * u, 4.02f * u)
        if (!paused) {
            rotate(angle, pivot = center) {
                drawCircle(
                    color = ringColor,
                    radius = 10.2f * u,
                    style = Stroke(
                        width = 3f * u,
                        cap = StrokeCap.Butt,
                        pathEffect = PathEffect.dashPathEffect(dash, 0f),
                    ),
                )
            }
        } else {
            drawCircle(
                color = ringColor,
                radius = 10.2f * u,
                style = Stroke(
                    width = 3f * u,
                    cap = StrokeCap.Butt,
                    pathEffect = PathEffect.dashPathEffect(dash, 0f),
                ),
            )
        }
        if (paused) {
            val triangle = Path().apply {
                moveTo(9.6f * u, 7.4f * u)
                lineTo(17.0f * u, 12f * u)
                lineTo(9.6f * u, 16.6f * u)
                close()
            }
            drawPath(triangle, Color.White)
        } else {
            val side = 6f * u
            drawRoundRect(
                color = Color.White,
                topLeft = Offset((s - side) / 2f, (s - side) / 2f),
                size = Size(side, side),
                cornerRadius = CornerRadius(0.7f * u),
            )
        }
    }
}

/** Amber error mark from the real download failure state: ring + "!" (24 dp). */
@Composable
fun NetflixDownloadErrorIcon(
    modifier: Modifier = Modifier,
    box: Dp = 24.dp,
) {
    Canvas(
        modifier.size(box).semantics { contentDescription = "Download unavailable" },
    ) {
        val s = size.minDimension
        val u = s / 24f
        val amber = Color(0xFFD89D31)
        drawCircle(
            color = amber,
            radius = 11f * u,
            style = Stroke(width = 2f * u),
        )
        drawRoundRect(
            color = amber,
            topLeft = Offset(11f * u, 6f * u),
            size = Size(2f * u, 8f * u),
            cornerRadius = CornerRadius(1f * u),
        )
        drawCircle(color = amber, radius = 1.33f * u, center = Offset(12f * u, 17f * u))
    }
}

/**
 * Real download progress mark lifted from Netflix's DownloadButtonContent
 * (`lZN`/`C28738mai`, classes4.dex): one spring-animated pie wedge (stiffness
 * 1500, damping 1.0, sweep = ceil(percent/100 * 360) from 12 o'clock clockwise)
 * plus either
 *  - downloading: a full 2 dp white ring around it; or
 *  - paused: the ring becomes 9 white arc dashes (20 deg dash / 20 deg gap,
 *    starting at 3 o'clock), drawn over the same pie — the dashes are hidden
 *    on the white wedge and show through the dark remainder, which is the
 *    "tick in the cut" on the real paused button.
 */
@Composable
fun NetflixDownloadProgressPie(
    percent: Int,
    paused: Boolean,
    modifier: Modifier = Modifier,
    box: Dp = 24.dp,
) {
    val target = percent.coerceIn(0, 100).toFloat()
    val animatedPercent by animateFloatAsState(
        targetValue = target,
        animationSpec = spring(dampingRatio = 1f, stiffness = 1500f),
        label = "netflixDownloadPie",
    )
    Canvas(
        modifier.size(box).semantics {
            contentDescription = if (paused) "Download paused $percent%" else "Downloading $percent%"
        },
    ) {
        val s = size.minDimension
        val u = s / 24f
        val radius = 10.6f * u
        val stroke = 2.1f * u
        val arcTopLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2f, radius * 2f)
        val sweep = ceil(animatedPercent.coerceIn(0f, 100f) / 100f * 360f)
        if (sweep > 0f) {
            drawArc(
                color = Color.White,
                startAngle = -90f,
                sweepAngle = sweep.coerceAtMost(360f),
                useCenter = true,
                topLeft = arcTopLeft,
                size = arcSize,
            )
        }
        if (paused) {
            for (i in 0 until 9) {
                drawArc(
                    color = Color.White,
                    startAngle = i * 40f,
                    sweepAngle = 20f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt),
                )
            }
        } else {
            drawCircle(
                color = Color.White,
                radius = radius,
                style = Stroke(width = stroke),
            )
        }
    }
}

/** Completed-download mark from the real "Downloaded" button: 16×22 dp rounded-square outline + check. */
@Composable
fun NetflixDownloadedCheck(
    modifier: Modifier = Modifier,
    box: Dp = 24.dp,
) {
    Canvas(
        modifier.size(box).semantics { contentDescription = "Downloaded" },
    ) {
        val u = size.minDimension / 24f
        // Phone trace (56x76 px ink inside the 84 px / 28 dp box): rounded
        // frame 16 x 21.71 u, 2 u sides, 2.86 u top/bottom, tick 2.02 u round.
        val frame = Path().apply {
            fillType = PathFillType.EvenOdd
            addRoundRect(RoundRect(Rect(4.00f * u, 1.14f * u, 20.00f * u, 22.86f * u), CornerRadius(1.30f * u)))
            addRoundRect(RoundRect(Rect(6.00f * u, 4.00f * u, 18.00f * u, 20.00f * u), CornerRadius(0.45f * u)))
        }
        drawPath(path = frame, color = Color.White)
        val check = Path().apply {
            moveTo(8.00f * u, 12.14f * u)
            lineTo(10.29f * u, 14.43f * u)
            lineTo(15.43f * u, 9.29f * u)
        }
        drawPath(
            path = check,
            color = Color.White,
            style = Stroke(width = 2.02f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** Dispatches the exact Netflix state icon for a download (detail, episodes, lists). */
@Composable
fun NetflixDownloadStatusIcon(
    completed: Boolean,
    paused: Boolean,
    queued: Boolean,
    failed: Boolean,
    modifier: Modifier = Modifier,
    box: Dp = 24.dp,
    percent: Int = 0,
) {
    when {
        failed -> NetflixDownloadErrorIcon(modifier, box)
        completed -> NetflixDownloadedCheck(modifier, box)
        queued -> NetflixDownloadSpinner(modifier, paused = false, box = box)
        // One call site so the spring progress state survives active<->paused.
        paused || percent > 0 -> NetflixDownloadProgressPie(percent, paused = paused, modifier = modifier, box = box)
        else -> Icon(
            NfIcons.NfDownloadLine, "Download", tint = Color.White,
            modifier = modifier.size(box),
        )
    }
}

/** Detail page Download button measured off the phone: 48 dp, #262626, 4 dp corners. */
@Composable
fun NetflixDownloadButton(
    label: String,
    completed: Boolean,
    paused: Boolean,
    queued: Boolean,
    failed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    percent: Int = 0,
) {
    Box(
        modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF262626))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NetflixDownloadStatusIcon(
                completed = completed,
                paused = paused,
                queued = queued,
                failed = failed,
                box = 24.dp,
                percent = percent,
            )
            Spacer(Modifier.width(7.dp))
            Text(
                label,
                color = Color.White,
                fontSize = 17.5.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * Real download context menu from the phone frames: 196 dp wide #303030
 * column, 48 dp rows, 17 dp inset, bold monospaced labels (NavMonoFont).
 * Main Download-button menu uses 14 sp labels; the series episode-row menu
 * uses 16 sp labels (both measured off the real phone captures).
 */
@Composable
fun NetflixDownloadMenuList(
    items: List<Pair<String, () -> Unit>>,
    fontSize: TextUnit = 14.sp,
    fontFamily: FontFamily = NavMonoFont,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.width(196.dp).background(Color(0xFF303030)),
    ) {
        items.forEach { (label, click) ->
            Box(
                Modifier.fillMaxWidth().height(48.dp).noRippleClick(click).padding(start = 17.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    label,
                    color = Color.White,
                    fontSize = fontSize,
                    lineHeight = (fontSize.value * 1.25f).sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** Real download options popup for the main Download button (three 48 dp rows). */
@Composable
fun NetflixDownloadMenu(
    pausedAll: Boolean,
    onPauseOrResumeAll: () -> Unit,
    onCancel: () -> Unit,
    onViewDownloads: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NetflixDownloadMenuList(
        items = listOf(
            (if (pausedAll) "Resume All" else "Pause All") to onPauseOrResumeAll,
            "Cancel Download" to onCancel,
            "View My Downloads" to onViewDownloads,
        ),
        fontSize = 14.sp,
        modifier = modifier,
    )
}

/** Detail page Play/Resume button measured off the phone: 48 dp white, 4 dp corners. */
@Composable
fun NetflixResumeButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(4.dp))
            .background(Color.White)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            NfIcons.NfPlaySmall, null, tint = Color.Black,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.5.dp))
        Text(
            label,
            color = Color.Black,
            fontSize = 16.3.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Resume block under the Download button (series & movies with progress):
 * optional S#:E# "episode title" line, red/grey progress bar and the
 * two-line "42m / remaining" right label from the real detail frame.
 */
@Composable
fun NetflixResumeProgress(
    progress: Float,
    remainingMinutes: Int,
    episodeLine: String? = null,
    modifier: Modifier = Modifier,
) {
    val fraction = progress.coerceIn(0f, 1f)
    androidx.compose.foundation.layout.Column(modifier.fillMaxWidth()) {
        if (!episodeLine.isNullOrBlank()) {
            Text(
                episodeLine,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(1.dp))
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Phone trace: 2 dp track from the 10 dp content edge to x=874 px;
            // 8 dp gap; 50.7 dp label cell ending at the 10 dp edge, centered
            // (974 px) so "8m" sits over "remain..." — the real font/column
            // pair clips "remaining" to "remain..." exactly like the phone.
            Canvas(Modifier.weight(1f).height(2.dp)) {
                val h = size.height
                drawRect(color = Color(0xFF6E6E6E), size = size)
                if (fraction > 0f) {
                    drawRect(
                        color = FxColors.Red,
                        size = Size(size.width * fraction, h),
                    )
                }
            }
            if (remainingMinutes > 0) {
                Spacer(Modifier.width(8.dp))
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.width(50.7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "${remainingMinutes}m",
                        color = Color.White,
                        fontSize = 12.sp,
                        lineHeight = 18.5.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                    Text(
                        "remaining",
                        color = Color.White,
                        fontSize = 12.sp,
                        lineHeight = 18.5.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** White circular buffering spinner used inside the player centre button. */
@Composable
fun NetflixBufferingSpinner(modifier: Modifier = Modifier, box: Dp = 48.dp) {
    val transition = rememberInfiniteTransition(label = "netflixBuffering")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "netflixBufferingAngle",
    )
    Canvas(modifier.size(box).rotate(angle)) {
        val s = size.minDimension
        drawCircle(color = Color(0xFF2E2E2E), radius = s / 2f)
        drawArc(
            color = Color.White,
            startAngle = -90f,
            sweepAngle = 280f,
            useCenter = false,
            topLeft = Offset(s * 0.12f, s * 0.12f),
            size = Size(s * 0.76f, s * 0.76f),
            style = Stroke(width = s * 0.075f, cap = StrokeCap.Round),
        )
    }
}
