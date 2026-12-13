package com.netflix.app.ui.screens

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.netflix.app.R
import com.netflix.app.ui.components.N_VIEW_H
import com.netflix.app.ui.theme.FxColors

/*
 * Launch splash, matched to the official Netflix app.
 *
 * Geometry measured from native device screenshots of the official app
 * (fractions of screen width / height):
 *   wordmark   width 0.715 W, vertical centre 0.494 H (red)
 *   ring       centre 0.500 W / 0.630 H, outer radius 0.0384 W, stroke 0.0105 W
 *
 * Drawn on the frame clock instead of played back as a clip. A 60 fps H.264
 * ident has to be decoded and presented on the emulator's software path, which
 * stretched the reveal and dropped frames; two bitmap blits per frame cannot.
 *
 * Timeline (ms) — one continuous motion, no holds inside the reveal:
 *   0     -  760   wordmark opens outward from the centre (ease-in-out cubic)
 *   760   - 1000   wordmark holds
 *   1000  - 1300   ring fades and scales in
 *   1800           splash ends, profile gate takes over
 */
private const val END_MS = 1800f          // splash hands over
private const val OPEN_MS = 760f          // wordmark fully open
private const val RING_AT_MS = 1000f      // ring starts appearing
private const val RING_IN_MS = 300f       // ring fade/scale duration
private const val WORDMARK_W = 0.715f     // of screen width
private const val WORDMARK_CY = 0.494f    // vertical centre, of screen height
private const val RING_CY = 0.630f        // of screen height
private const val RING_OUTER_W = 0.0384f  // of screen width
private const val RING_STROKE_W = 0.0105f // of screen width

/** Ease-in-out cubic: zero slope at both ends, one unbroken sweep between. */
private fun easeInOut(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).let { it * it * it } / 2f
}

@Composable
fun SplashScreen(onDone: () -> Unit) {
    val hold = LocalActivity.current?.intent?.getFloatExtra("hold_splash", -1f) ?: -1f
    val elapsedMs = remember { mutableFloatStateOf(if (hold in 0f..1f) hold * END_MS else 0f) }
    val context = LocalContext.current

    // Rasterised during composition so the first frame never waits on inflation.
    val wordmark = remember {
        val d = ContextCompat.getDrawable(context, R.drawable.ic_netflix_wordmark)!!
        val dw = d.intrinsicWidth.takeIf { it > 0 } ?: 1024
        val dh = d.intrinsicHeight.takeIf { it > 0 } ?: 277
        val bmp = android.graphics.Bitmap.createBitmap(dw, dh, android.graphics.Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, dw, dh)
        d.draw(android.graphics.Canvas(bmp))
        bmp.asImageBitmap()
    }

    // Anchor the clock to the first presented frame so a slow first draw cannot
    // skip part of the reveal, then advance on every frame until the end.
    var handedOver by remember { mutableStateOf(false) }
    fun handOver() {
        if (handedOver) return
        handedOver = true
        onDone()
    }

    LaunchedEffect(Unit) {
        if (hold in 0f..1f) return@LaunchedEffect
        var startNs = 0L
        withFrameNanos { startNs = it }
        while (true) {
            var nowNs = 0L
            withFrameNanos { nowNs = it }
            elapsedMs.floatValue = ((nowNs - startNs) / 1_000_000f).coerceAtMost(END_MS)
            if (elapsedMs.floatValue >= END_MS) break
        }
        handOver()
    }

    // Wall-clock failsafe: if the frame clock stalls (activity paused mid-reveal,
    // surface lost) the launch still leaves the splash instead of parking on it.
    LaunchedEffect(Unit) {
        if (hold in 0f..1f) return@LaunchedEffect
        kotlinx.coroutines.delay(3_000)
        handOver()
    }

    // One canvas, clock read in the draw phase: each frame invalidates the draw
    // only — no recomposition, no allocation, no decoder in the path.
    Canvas(Modifier.fillMaxSize().background(Color.Black)) {
        val ms = elapsedMs.floatValue
        val w = size.width
        val h = size.height
        val fullW = w * WORDMARK_W
        val fullH = fullW / (1024f / N_VIEW_H)
        val left = (w - fullW) / 2f
        val top = h * WORDMARK_CY - fullH / 2f
        val share = easeInOut(ms / OPEN_MS)
        val win = fullW * share
        clipRect(
            left = (w - win) / 2f,
            top = 0f,
            right = (w + win) / 2f,
            bottom = h,
        ) {
            drawImage(
                image = wordmark,
                srcOffset = androidx.compose.ui.unit.IntOffset.Zero,
                srcSize = androidx.compose.ui.unit.IntSize(wordmark.width, wordmark.height),
                dstOffset = androidx.compose.ui.unit.IntOffset(left.toInt(), top.toInt()),
                dstSize = androidx.compose.ui.unit.IntSize(fullW.toInt(), fullH.toInt()),
            )
        }
        if (ms >= RING_AT_MS) {
            val ringIn = easeInOut((ms - RING_AT_MS) / RING_IN_MS)
            val stroke = w * RING_STROKE_W
            val outer = w * RING_OUTER_W * (0.92f + 0.08f * ringIn)
            drawCircle(
                color = FxColors.Red,
                radius = outer - stroke / 2f,
                center = Offset(w / 2f, h * RING_CY),
                alpha = ringIn,
                style = Stroke(width = stroke),
            )
        }
    }
}
