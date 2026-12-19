package com.netflix.app.prime.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.netflix.app.prime.data.AppState
import com.netflix.app.prime.data.DlState
import com.netflix.app.prime.data.DlStatus
import com.netflix.app.prime.ui.theme.SB

private enum class Look { Idle, Queued, Active, Paused, Done }

private fun DlState?.look() = when (this?.status) {
    null -> Look.Idle
    DlStatus.Queued -> Look.Queued
    DlStatus.Downloading -> Look.Active
    DlStatus.Paused -> Look.Paused
    DlStatus.Done -> Look.Done
}

fun dlLabel(d: DlState?): String = when (d?.status) {
    null -> "Download"
    DlStatus.Queued -> "Queued"
    DlStatus.Downloading -> "${(d.progress * 100).toInt()}%"
    DlStatus.Paused -> "Paused"
    DlStatus.Done -> "Downloaded"
}

fun dlDetail(d: DlState): String {
    val done = (d.sizeMb * d.progress).toInt()
    fun mb(v: Int) = if (v >= 1000) "%.1f GB".format(v / 1000f) else "$v MB"
    return when (d.status) {
        DlStatus.Done -> mb(d.sizeMb)
        DlStatus.Queued -> "Waiting to download"
        DlStatus.Paused -> "Paused · ${mb(done)} of ${mb(d.sizeMb)}"
        DlStatus.Downloading -> "${mb(done)} of ${mb(d.sizeMb)}"
    }
}

/**
 * Animated download indicator:
 * idle arrow -> spinning ring (queued) -> filling ring with pause glyph -> dimmed ring with arrow (paused)
 * -> ring closes and a check pops in (done).
 */
@Composable
fun DownloadIndicator(state: DlState?, size: Dp = 28.dp, tint: Color = Color.White) {
    val look = state.look()
    val progress by animateFloatAsState(
        targetValue = state?.progress ?: 0f,
        animationSpec = tween(200, easing = LinearEasing),
        label = "dl",
    )
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        // Ring layer
        when (look) {
            Look.Queued -> SpinningRing(tint)
            Look.Active, Look.Paused -> Canvas(Modifier.fillMaxSize()) {
                val sw = 2.2.dp.toPx()
                val inset = sw / 2
                val arcSize = androidx.compose.ui.geometry.Size(this.size.width - sw, this.size.height - sw)
                val tl = androidx.compose.ui.geometry.Offset(inset, inset)
                drawArc(tint.copy(alpha = 0.22f), 0f, 360f, false, tl, arcSize, style = Stroke(sw))
                drawArc(
                    if (look == Look.Paused) tint.copy(alpha = 0.55f) else SB.Accent,
                    -90f, 360f * progress, false, tl, arcSize,
                    style = Stroke(sw, cap = StrokeCap.Round),
                )
            }
            Look.Done -> DoneRing()
            Look.Idle -> Unit
        }
        // Glyph layer
        AnimatedContent(
            targetState = look,
            transitionSpec = {
                (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn()) togetherWith
                    (scaleOut(tween(120)) + fadeOut(tween(120)))
            },
            label = "glyph",
        ) { l ->
            when (l) {
                Look.Idle -> PrimeDownloadGlyph(tint, Modifier.fillMaxSize())
                Look.Queued -> Icon(Icons.Filled.Pause, "Pause", tint = tint, modifier = Modifier.size(size * 0.42f))
                Look.Active -> Icon(Icons.Filled.Pause, "Pause", tint = tint, modifier = Modifier.size(size * 0.46f))
                Look.Paused -> PrimeDownloadGlyph(tint, Modifier.size(size * 0.62f))
                Look.Done -> Icon(Icons.Filled.Check, "Downloaded", tint = Color.Black, modifier = Modifier.size(size * 0.62f))
            }
        }
    }
}

@Composable
private fun SpinningRing(tint: Color) {
    val t = rememberInfiniteTransition(label = "spin")
    val angle by t.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "a")
    Canvas(Modifier.fillMaxSize()) {
        val sw = 2.2.dp.toPx()
        val s = androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw)
        val o = androidx.compose.ui.geometry.Offset(sw / 2, sw / 2)
        drawArc(tint.copy(alpha = 0.22f), 0f, 360f, false, o, s, style = Stroke(sw))
        drawArc(tint, angle, 80f, false, o, s, style = Stroke(sw, cap = StrokeCap.Round))
    }
}

@Composable
private fun DoneRing() {
    val pop = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) }
    Canvas(Modifier.fillMaxSize().scale(pop.value)) { drawCircle(SB.Accent) }
}

/**
 * Prime's download mark: a 45° down-arrow sitting into an open tray bracket.
 * Drawn to fill the whole slot so a 20-22 dp slot shows the same ~20 dp glyph
 * as the original app's buttons and episode rows.
 */
@Composable
fun PrimeDownloadGlyph(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.10f
        val cap = StrokeCap.Round
        val join = androidx.compose.ui.graphics.StrokeJoin.Round
        val cx = w * 0.5f
        // Arrow stem + head.
        drawLine(tint, Offset(cx, h * 0.05f), Offset(cx, h * 0.60f), sw, cap)
        val head = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.20f, h * 0.34f)
            lineTo(cx, h * 0.63f)
            lineTo(w * 0.80f, h * 0.34f)
        }
        drawPath(head, tint, style = Stroke(sw, cap = cap, join = join))
        // Tray: open bracket under the arrow.
        val tray = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.16f, h * 0.66f)
            lineTo(w * 0.16f, h * 0.88f)
            lineTo(w * 0.84f, h * 0.88f)
            lineTo(w * 0.84f, h * 0.66f)
        }
        drawPath(tray, tint, style = Stroke(sw, cap = cap, join = join))
    }
}

/** Tappable indicator for a key; [onDone] is called when tapping an already downloaded item. */
@Composable
fun DownloadButton(key: String, size: Dp = 28.dp, onDone: () -> Unit = {}) {
    val state = AppState.downloads[key]
    Box(
        Modifier
            .size(size + 16.dp)
            .then(Modifier.noRippleClick {
                if (state?.status == DlStatus.Done) onDone() else AppState.onDownloadTap(key)
            }),
        contentAlignment = Alignment.Center,
    ) { DownloadIndicator(state, size) }
}
