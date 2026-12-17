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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.core.graphics.PathParser
import kotlin.math.sqrt

/*
 * Launch splash rebuilt as the official Netflix app's wordmark build, matched frame
 * by frame against a 30 fps capture of the native Android client (1080 x 2340).
 *
 * Capture frame 37 is t = 0 (first wordmark frame). "u" below is frames since then
 * (one frame = 33.333 ms).
 *
 *   u  0..49   the assembled wordmark slides left 310 px while the seven letters are
 *              written in stroke order; X finishes and the logo settles at u 49 (1633 ms)
 *   u 49..57   static red wordmark holds (8 frames, 267 ms)
 *   u 58       hard cut to black (1933 ms) — the app gate takes over
 *
 * Wordmark box at rest (fractions of the capture screen):
 *   width 718 / 1080 = 0.6648 W, centred on x, centre y = 1157 / 2340 = 0.4944 H
 *
 * All per-letter geometry and timing tables are in capture pixels of that 718-wide
 * box ("local px": x 0..718, y 0..194). Letter outlines come from the official
 * viewBox 1024 x 276.742 wordmark; local = viewBox * 0.701172.
 *
 * Per-letter mechanics observed in the capture (N, E, T, F, L, I, X):
 *   N  present on the very first frame, except its slanted bottom-left foot that
 *      keeps extending until u 49; right leg starts dimmed (~20%) and brightens by u 24
 *   E  bottom bar grows right -> left (u 1..5), left stem rises bottom -> top (u 5..8),
 *      top bar grows left -> right (u 8..10), middle arm grows left -> right (u 10..15)
 *   T  top bar grows left -> right (u 10..13), stem descends from under it (u 12..20)
 *   F  top bar grows left -> right (u 13..18), stem descends (u 16..24),
 *      middle arm grows left -> right (u 23..27)
 *   L  stem descends (u 19..24), foot grows left -> right out of the stem (u 25..28)
 *      with a dark shading tail riding its leading edge
 *   I  single bar rises bottom -> top (u 27..32)
 *   X  "/" grows bottom-left -> top-right (u 30..43) first, "\" grows top-left ->
 *      bottom-right (u 32..49) behind it and catches the "/" stroke's drop shadow
 *
 * Every stroke after its root grows out carries a soft dark shading ramp (~40% black,
 * quadratic falloff over ~30 px) at the junction, which fades to flat red over the
 * following ~0.4 s. The whole build is a single frame-clock canvas: no bitmaps, no
 * clip decode, no recomposition per frame.
 */

private const val FRAME_MS = 1000f / 30f
private const val END_MS = 58f * FRAME_MS           // u 58: cut to black (1933 ms)
private const val WORDMARK_W = 0.6648f             // wordmark box width / screen width
private const val WORDMARK_CY = 0.4944f            // wordmark box centre y / screen height
private const val LOCAL_W = 718f                   // local px width of the wordmark box
private const val LOCAL_H = 194.04f                // local px height (718 / 1024 * 276.742)
private const val VB_TO_LOCAL = LOCAL_W / 1024f    // 0.701172

/** Horizontal slide of the whole wordmark in local px, one entry per 30 fps frame u. */
private val SLIDE_PX = floatArrayOf(
    310f, 310f, 309f, 308f, 306f, 302f, 298f, 294f, 288f, 282f,
    276f, 268f, 258f, 249f, 239f, 228f, 216f, 204f, 192f, 180f,
    168f, 156f, 144f, 132f, 120f, 110f, 100f, 90f, 82f, 73f,
    65f, 58f, 51f, 44f, 39f, 34f, 29f, 24f, 21f, 17f,
    14f, 12f, 9f, 6f, 5f, 4f, 2f, 2f, 1f, 0f,
)

/*
 * The official 2015 wordmark, split into its seven letter subpaths and rewritten in
 * absolute coordinates so each one parses standalone. Same outlines as
 * res/drawable/ic_netflix_wordmark.xml — do not reshape.
 */
private val LETTER_SVG = arrayOf(
    "M140.803 258.904 C125.399 261.609 109.724 262.42 93.509 264.58 L44.051 119.724 V270.797 " +
        "C28.647 272.418 14.594 274.58 0 276.742 V0 H41.08 L97.292 157.021 V0 H140.803 V258.904 Z",
    "M225.934 101.346 C242.691 101.346 268.365 100.535 283.769 100.535 V143.775 " +
        "C264.58 143.775 242.15 143.775 225.934 144.586 V208.908 C251.339 207.287 276.743 205.123 " +
        "302.416 204.312 V245.929 L182.692 255.39 V0 H302.416 V43.241 H225.934 V101.346 Z",
    "M463.218 43.242 H418.356 V242.15 C403.762 242.15 389.168 242.15 375.117 242.689 V43.242 " +
        "H330.255 V0 H463.22 L463.218 43.242 Z",
    "M533.484 98.374 H592.671 V141.614 H533.484 V239.718 H491.051 V0 H611.859 V43.241 H533.484 V98.374 Z",
    "M682.125 201.881 C706.719 202.42 731.581 204.315 755.635 205.664 V248.365 " +
        "C716.989 245.931 678.342 243.502 638.885 242.689 V0 H682.125 V201.881 Z",
    "M792.119 251.338 C805.902 252.15 820.496 252.961 834.549 254.58 V0 H792.119 V251.338 Z",
    "M1024 0 L969.137 131.615 L1024 276.742 C1007.783 274.58 991.568 271.607 975.352 268.904 " +
        "L944.274 188.91 L912.657 262.42 C896.979 259.715 881.845 258.904 866.173 256.742 " +
        "L921.845 129.992 L871.576 0 H918.058 L946.435 72.699 L976.705 0 H1024 Z",
)

/** Piecewise-linear lookup in a flat (u, value, u, value, ...) table; clamped at both ends. */
private fun keyed(u: Float, keys: FloatArray): Float {
    if (u <= keys[0]) return keys[1]
    val n = keys.size
    if (u >= keys[n - 2]) return keys[n - 1]
    var i = 0
    while (i + 3 < n && keys[i + 2] <= u) i += 2
    val u0 = keys[i]
    val v0 = keys[i + 1]
    return v0 + (keys[i + 3] - v0) * ((u - u0) / (keys[i + 2] - u0))
}

/** One value per integer frame, interpolated for fractional u. */
private fun tableAt(u: Float, values: FloatArray): Float {
    if (u <= 0f) return values[0]
    val last = values.size - 1
    if (u >= last) return values[last]
    val i = u.toInt()
    return values[i] + (values[i + 1] - values[i]) * (u - i)
}

/** 1 while u <= hold, then linear to 0 at end. */
private fun fade(u: Float, hold: Float, end: Float): Float =
    if (u <= hold) 1f else ((end - u) / (end - hold)).coerceIn(0f, 1f)

/**
 * Rectangular reveal window that grows along one axis.
 * dir: 0 = +x from left edge, 1 = -x from right edge, 2 = +y from top edge, 3 = -y from bottom edge.
 * keys: (u, progress 0..1) pairs; progress maps the window edge across the full rect span.
 */
private class Grow(
    val l: Float,
    val t: Float,
    val r: Float,
    val b: Float,
    val dir: Int,
    val keys: FloatArray,
) {
    fun addPath(u: Float, out: Path): Boolean {
        val p = keyed(u, keys)
        if (p <= 0f) return false
        when (dir) {
            0 -> out.addRect(Rect(l, t, l + (r - l) * p, b))
            1 -> out.addRect(Rect(r - (r - l) * p, t, r, b))
            2 -> out.addRect(Rect(l, t, r, t + (b - t) * p))
            else -> out.addRect(Rect(l, b - (b - t) * p, r, b))
        }
        return true
    }
}

/**
 * Diagonal stroke reveal for X: a band of half-width halfW around the segment
 * (x0,y0)->(x1,y1), cut perpendicular at "front" px along the segment (keys: (u, front px)).
 */
private class Band(
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
    val halfW: Float,
    val keys: FloatArray,
) {
    val ux: Float
    val uy: Float
    val p0 = Offset(x0, y0)
    val p1 = Offset(x1, y1)

    init {
        val dx = x1 - x0
        val dy = y1 - y0
        val len = sqrt(dx * dx + dy * dy)
        ux = dx / len
        uy = dy / len
    }

    fun addPath(u: Float, out: Path): Boolean {
        val f = keyed(u, keys)
        if (f <= 0f) return false
        val nx = -uy
        val ny = ux
        val s = -12f
        val ax = x0 + ux * s - nx * halfW
        val ay = y0 + uy * s - ny * halfW
        val bx = x0 + ux * f - nx * halfW
        val by = y0 + uy * f - ny * halfW
        val cx = x0 + ux * f + nx * halfW
        val cy = y0 + uy * f + ny * halfW
        val dx = x0 + ux * s + nx * halfW
        val dy = y0 + uy * s + ny * halfW
        out.moveTo(ax, ay)
        out.lineTo(bx, by)
        out.lineTo(cx, cy)
        out.lineTo(dx, dy)
        out.close()
        return true
    }
}

/**
 * Root shading: dark at the gradient start, quadratic falloff to clear at the end,
 * clipped by the letter's reveal windows. Holds while the stroke grows, then fades
 * out between hold and end (in frames u). uniform = flat dim instead of a gradient.
 */
private class Shade(
    val l: Float,
    val t: Float,
    val r: Float,
    val b: Float,
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
    val alpha: Float,
    val hold: Float,
    val end: Float,
    val uniform: Boolean = false,
) {
    fun draw(scope: DrawScope, u: Float) {
        val s = alpha * fade(u, hold, end)
        if (s <= 0.004f) return
        if (uniform) {
            scope.drawRect(Color.Black.copy(alpha = s), Offset(l, t), Size(r - l, b - t))
            return
        }
        val brush = Brush.linearGradient(
            0f to Color.Black.copy(alpha = s),
            0.25f to Color.Black.copy(alpha = s * 0.5625f),
            0.5f to Color.Black.copy(alpha = s * 0.25f),
            0.75f to Color.Black.copy(alpha = s * 0.0625f),
            1f to Color.Transparent,
            start = Offset(x0, y0),
            end = Offset(x1, y1),
        )
        scope.drawRect(brush, Offset(l, t), Size(r - l, b - t))
    }
}

/** Dark fold shading that rides the leading edge of a growing bar (L's foot). */
private class LeadShade(
    val follow: Grow,
    val bandTop: Float,
    val bandBottom: Float,
    val len: Float,
    val alpha: Float,
) {
    fun draw(scope: DrawScope, u: Float) {
        val p = keyed(u, follow.keys)
        if (p <= 0f || p >= 1f) return
        val strength = ((1f - p) / 0.05f).coerceIn(0f, 1f)
        if (strength <= 0.004f) return
        val front = follow.l + (follow.r - follow.l) * p
        val brush = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.5f to Color.Black.copy(alpha = strength * alpha * 0.25f),
            1f to Color.Black.copy(alpha = strength * alpha),
            startX = front - len,
            endX = front,
        )
        scope.drawRect(brush, Offset(front - len, bandTop), Size(len, bandBottom - bandTop))
    }
}

private class Letter(
    val path: Path,
    val grows: List<Grow>,
    val shades: List<Shade> = emptyList(),
    val lead: LeadShade? = null,
)

private class Cross(
    val path: Path,
    val slash: Band,     // "/" grows bottom-left -> top-right, ends up in front
    val back: Band,      // "\" grows top-left -> bottom-right, behind the slash
)

private fun localPath(svg: String): Path {
    val p = PathParser.createPathFromPathData(svg)!!
    val m = android.graphics.Matrix()
    m.setScale(VB_TO_LOCAL, VB_TO_LOCAL)
    p.transform(m)
    return p.asComposePath()
}

private fun buildLetters(): List<Letter> {
    // N — present from the first frame; only the slanted bottom-left foot keeps extending.
    val n = Letter(
        path = localPath(LETTER_SVG[0]),
        grows = listOf(
            Grow(0f, 0f, 100f, LOCAL_H, 2, floatArrayOf(
                0f, 0.9124f, 4f, 0.9175f, 8f, 0.9278f, 13f, 0.9330f, 17f, 0.9433f,
                21f, 0.9536f, 25f, 0.9639f, 31f, 0.9742f, 33f, 0.9845f, 41f, 0.9897f,
                45f, 0.9948f, 49f, 1f,
            )),
        ),
        shades = listOf(
            // right leg starts dimmed ~20% and brightens by u 24
            Shade(62f, 0f, 100f, 182f, 0f, 0f, 0f, 0f, 0.20f, 0f, 24f, uniform = true),
            // soft edge darkening along the left leg at the start
            Shade(0f, 0f, 24f, 182f, 2f, 90f, 16f, 90f, 0.18f, 0f, 10f),
        ),
    )

    // E — bottom bar (right->left), stem (bottom->top), top bar (left->right), middle arm.
    val eBottom = Grow(127.5f, 134f, 212.5f, 181f, 1, floatArrayOf(
        0f, 0f, 1f, 0.167f, 2f, 0.31f, 3f, 0.43f, 4f, 0.55f, 5f, 1f,
    ))
    val e = Letter(
        path = localPath(LETTER_SVG[1]),
        grows = listOf(
            eBottom,
            Grow(127.5f, 0f, 158f, 181f, 3, floatArrayOf(
                4f, 0f, 5f, 0.232f, 6f, 0.475f, 7f, 0.763f, 8f, 1f,
            )),
            Grow(127.5f, 0f, 212.5f, 31f, 0, floatArrayOf(
                7f, 0f, 8f, 0.42f, 9f, 0.75f, 10f, 1f,
            )),
            Grow(157f, 71f, 198f, 101f, 0, floatArrayOf(
                9f, 0f, 10f, 0.15f, 11f, 0.35f, 12f, 0.60f, 13f, 0.775f, 14f, 0.925f, 15f, 1f,
            )),
        ),
        shades = listOf(
            // stem casts right onto the bottom bar
            Shade(157f, 134f, 202f, 181f, 157f, 157f, 183f, 157f, 0.42f, 12f, 21f),
            // top bar casts down onto the stem
            Shade(127f, 29f, 159f, 74f, 143f, 29.5f, 143f, 67.5f, 0.42f, 16f, 25f),
        ),
    )

    // T — top bar (left->right), stem descending from under it.
    val t = Letter(
        path = localPath(LETTER_SVG[2]),
        grows = listOf(
            Grow(231f, 0f, 325.5f, 31f, 0, floatArrayOf(
                10f, 0f, 11f, 0.32f, 12f, 0.67f, 13f, 1f,
            )),
            Grow(262f, 29.5f, 293f, 170f, 2, floatArrayOf(
                12f, 0f, 13f, 0.08f, 14f, 0.33f, 15f, 0.525f, 16f, 0.67f,
                17f, 0.79f, 18f, 0.885f, 19f, 0.96f, 20f, 1f,
            )),
        ),
        shades = listOf(
            Shade(261f, 29f, 295f, 74f, 278f, 29.5f, 278f, 64f, 0.42f, 26f, 37f),
        ),
    )

    // F — top bar, stem descending, middle arm growing out to the right.
    val f = Letter(
        path = localPath(LETTER_SVG[3]),
        grows = listOf(
            Grow(344f, 0f, 429.5f, 31f, 0, floatArrayOf(
                12f, 0f, 13f, 0.06f, 14f, 0.22f, 15f, 0.42f, 16f, 0.66f, 17f, 0.88f, 18f, 1f,
            )),
            Grow(343f, 29.5f, 374f, 169f, 2, floatArrayOf(
                15f, 0f, 16f, 0.08f, 17f, 0.24f, 18f, 0.39f, 19f, 0.53f, 20f, 0.66f,
                21f, 0.78f, 22f, 0.88f, 23f, 0.97f, 24f, 1f,
            )),
            Grow(373f, 71f, 415f, 101f, 0, floatArrayOf(
                22f, 0f, 23f, 0.34f, 24f, 0.585f, 25f, 0.78f, 26f, 0.93f, 27f, 1f,
            )),
        ),
        shades = listOf(
            Shade(342f, 29f, 375f, 74f, 358f, 29.5f, 358f, 64f, 0.42f, 29f, 39f),
        ),
    )

    // L — stem descends, foot slides out to the right with a dark tail on its leading edge.
    val lFoot = Grow(477f, 135f, 530.5f, 176f, 0, floatArrayOf(
        24f, 0f, 25f, 0.56f, 26f, 0.85f, 27f, 0.96f, 28f, 1f,
    ))
    val l = Letter(
        path = localPath(LETTER_SVG[4]),
        grows = listOf(
            Grow(447.5f, 0f, 478.5f, 175f, 2, floatArrayOf(
                18f, 0f, 19f, 0.17f, 20f, 0.31f, 21f, 0.47f, 22f, 0.63f, 23f, 0.83f, 24f, 1f,
            )),
            lFoot,
        ),
        shades = listOf(
            Shade(447f, 122f, 479f, 151f, 463f, 149f, 463f, 124f, 0.18f, 24f, 38f),
        ),
        lead = LeadShade(lFoot, 135f, 176f, 16f, 0.42f),
    )

    // I — single bar rising bottom -> top.
    val i = Letter(
        path = localPath(LETTER_SVG[5]),
        grows = listOf(
            Grow(554.5f, 0f, 586f, 179f, 3, floatArrayOf(
                25f, 0f, 26f, 0.02f, 27f, 0.215f, 28f, 0.503f, 29f, 0.729f,
                30f, 0.887f, 31f, 0.966f, 32f, 1f,
            )),
        ),
    )

    return listOf(n, e, t, f, l, i)
}

private fun buildCross(): Cross {
    // X centre lines in local px: "/" bottom-left tip -> top-right tip, "\" top-left -> bottom-right.
    val slash = Band(625f, 183f, 699f, 0f, 21f, floatArrayOf(
        29f, 0f, 30f, 27f, 31f, 51f, 32f, 75f, 33f, 95f, 34f, 114f, 35f, 137f,
        36f, 147f, 37f, 160f, 38f, 172f, 39f, 183f, 40f, 190f, 41f, 196f,
        42f, 200f, 43f, 203f,
    ))
    val back = Band(629f, 0f, 702f, 193f, 21f, floatArrayOf(
        31f, 0f, 32f, 18f, 33f, 37f, 34f, 55f, 35f, 69f, 36f, 82f, 37f, 96f,
        38f, 113f, 39f, 134f, 40f, 149f, 41f, 162f, 42f, 173f, 43f, 181f,
        44f, 190f, 45f, 197f, 46f, 203f, 47f, 208f, 48f, 212f, 49f, 213f,
    ))
    return Cross(localPath(LETTER_SVG[6]), slash, back)
}

private fun DrawScope.drawLetter(letter: Letter, u: Float, color: Color) {
    val clip = Path()
    var any = false
    for (g in letter.grows) if (g.addPath(u, clip)) any = true
    if (!any) return
    clipPath(clip) {
        drawPath(letter.path, color)
        for (s in letter.shades) s.draw(this, u)
        letter.lead?.draw(this, u)
    }
}

private fun DrawScope.drawCross(cross: Cross, u: Float, color: Color) {
    // The backslash is written first; the slash is laid over it. Between the two, the
    // slash throws a soft drop shadow onto the backslash (layered strokes = smooth ramp).
    val backClip = Path()
    val slashClip = Path()
    val backVisible = cross.back.addPath(u, backClip)
    val slashVisible = cross.slash.addPath(u, slashClip)
    if (backVisible) {
        clipPath(backClip) {
            drawPath(cross.path, color)
            val s = fade(u, 42f, 46f)
            if (s > 0.004f) {
                val a = cross.slash.p0
                val b = cross.slash.p1
                drawLine(Color.Black.copy(alpha = s * 0.06f), a, b, strokeWidth = 33f, cap = StrokeCap.Round)
                drawLine(Color.Black.copy(alpha = s * 0.10f), a, b, strokeWidth = 27f, cap = StrokeCap.Round)
                drawLine(Color.Black.copy(alpha = s * 0.12f), a, b, strokeWidth = 22f, cap = StrokeCap.Round)
                drawLine(Color.Black.copy(alpha = s * 0.12f), a, b, strokeWidth = 17f, cap = StrokeCap.Round)
            }
        }
    }
    if (slashVisible) {
        clipPath(slashClip) { drawPath(cross.path, color) }
    }
}

@Composable
fun SplashScreen(onDone: () -> Unit) {
    val hold = LocalActivity.current?.intent?.getFloatExtra("hold_splash", -1f) ?: -1f
    val elapsedMs = remember { mutableFloatStateOf(if (hold in 0f..1f) hold * END_MS else 0f) }
    val letters = remember { buildLetters() }
    val cross = remember { buildCross() }

    // Anchor the clock to the first presented frame so a slow first draw cannot
    // skip part of the build, then advance on every frame until the cut.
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

    // Wall-clock failsafe: if the frame clock stalls (activity paused mid-build,
    // surface lost) the launch still leaves the splash instead of parking on it.
    LaunchedEffect(Unit) {
        if (hold in 0f..1f) return@LaunchedEffect
        kotlinx.coroutines.delay(3_200)
        handOver()
    }

    // One canvas, clock read in the draw phase: each frame invalidates the draw
    // only — no recomposition, no bitmap, no decoder in the path.
    Canvas(Modifier.fillMaxSize().background(Color.Black)) {
        val u = elapsedMs.floatValue / FRAME_MS
        val w = size.width
        val h = size.height
        val fullW = w * WORDMARK_W
        val scale = fullW / LOCAL_W
        val fullH = LOCAL_H * scale
        val left = (w - fullW) / 2f
        val top = h * WORDMARK_CY - fullH / 2f
        val slide = tableAt(u, SLIDE_PX) * scale
        val red = Color(0xFFE50914)
        withTransform({
            translate(left + slide, top)
            scale(scale, scale, pivot = Offset.Zero)
        }) {
            for (letter in letters) drawLetter(letter, u, red)
            drawCross(cross, u, red)
        }
    }
}
