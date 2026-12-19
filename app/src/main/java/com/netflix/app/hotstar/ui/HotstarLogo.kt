package com.netflix.app.hotstar.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min

/**
 * The JioHotstar spark: four thin points with concave edges and a bright core.
 * Drawn as a path so it stays crisp at every size, from the 20 dp mark inside the
 * header pill to the 96 dp one on the splash-style hero.
 */
@Composable
fun HotstarStar(modifier: Modifier = Modifier) {
    Canvas(modifier) { drawSpark() }
}

/**
 * The current JioHotstar spark, traced from the launcher mark: seven points of
 * unequal length with a bright core and a warm rim ? not a generic four-point
 * sparkle. Coordinates are normalised 0..1 inside a square viewport.
 */
private val SPARK = floatArrayOf(
    1.000f, 0.052f, 0.627f, 0.464f, 0.850f, 0.621f, 0.569f, 0.575f,
    0.418f, 0.948f, 0.425f, 0.595f, 0.163f, 0.654f, 0.353f, 0.510f,
    0.000f, 0.340f, 0.366f, 0.399f, 0.294f, 0.248f, 0.451f, 0.340f,
    0.529f, 0.098f, 0.575f, 0.353f,
)

private fun DrawScope.drawSpark() {
    val s = min(size.width, size.height)
    val ox = (size.width - s) / 2f
    val oy = (size.height - s) / 2f
    val path = Path().apply {
        moveTo(ox + SPARK[0] * s, oy + SPARK[1] * s)
        var i = 2
        while (i < SPARK.size) {
            lineTo(ox + SPARK[i] * s, oy + SPARK[i + 1] * s)
            i += 2
        }
        close()
    }
    val brush = Brush.radialGradient(
        colors = listOf(Color(0xFFFFFFFF), Color(0xFFFFF7E4), Color(0xFFE8CD9C)),
        center = Offset(ox + s * 0.47f, oy + s * 0.46f),
        radius = s * 0.62f,
    )
    drawPath(path, brush)
}

/**
 * Current JioHotstar gradient brand pill, matched to the logo lockup (282 x 81 px
 * pill): blue -> violet -> magenta fill with top/bottom vignette, cyan -> pink
 * hairline rim (2 px), 21 px corner radius. Content on the 81 px pill: traced
 * spark 39 x 34 px, 5 px gap, traced wordmark 140 x 24 px. Everything scales
 * off the composable's measured height.
 */
@Composable
fun JioHotstarBrandPill(modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val h = maxHeight
        val r = h * (21f / 81f)
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val hh = size.height
            val rad = r.toPx()
            // Fill: mid-row gradient sampled across the pill (blue -> violet -> magenta).
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    0f to Color(0xFF0B5098),
                    0.14f to Color(0xFF0C56A0),
                    0.30f to Color(0xFF2047A0),
                    0.46f to Color(0xFF413397),
                    0.63f to Color(0xFF5B248A),
                    0.79f to Color(0xFF6E1A7E),
                    0.88f to Color(0xFF761577),
                    1f to Color(0xFF5F1660),
                ),
                cornerRadius = CornerRadius(rad),
            )
            // Darkened toward the top/bottom edges.
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0f to Color(0x290A0620),
                    0.32f to Color(0x000A0620),
                    0.62f to Color(0x000A0620),
                    1f to Color(0x330A0620),
                ),
                cornerRadius = CornerRadius(rad),
            )
            // Border hairline: cyan-blue -> violet -> pink, 2 px at 81 px height.
            val hair = hh * (2f / 81f)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    0f to Color(0xFF1390FC),
                    0.18f to Color(0xFF1080EA),
                    0.42f to Color(0xFF0A68CD),
                    0.55f to Color(0xFF1D57BC),
                    0.67f to Color(0xFF5440A5),
                    0.79f to Color(0xFF8C298E),
                    0.91f to Color(0xFFC31177),
                    1f to Color(0xFFE1056B),
                ),
                topLeft = Offset(hair / 2f, hair / 2f),
                size = Size(w - hair, hh - hair),
                cornerRadius = CornerRadius(rad - hair / 2f),
                style = Stroke(width = hair),
            )
        }
        Row(
            Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandShape(
                BrandArt.StarLeft,
                Modifier.size(width = h * 0.477f, height = h * 0.42f),
            )
            Spacer(Modifier.width(h * (5f / 81f)))
            BrandShape(
                BrandArt.WordJioHotstar,
                Modifier.size(width = h * 1.813f, height = h * 0.296f),
            )
        }
    }
}

/** Compact branded pill used as the entry point inside the Netflix app. */
@Composable
fun HotstarEntryPill(onClick: () -> Unit, starSize: Dp = 26.dp) {
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier
            .height(52.dp)
            .background(Color(0xFF0C0A1E), shape)
            .border(
                width = 1.4.dp,
                brush = Brush.linearGradient(
                    listOf(Color(0xFF2E6BFF), Color(0xFF9B3BFF), Color(0xFFE5489B)),
                ),
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HotstarStar(Modifier.width(starSize).height(starSize))
        Spacer(Modifier.width(9.dp))
        Text(
            "JioHotstar",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
