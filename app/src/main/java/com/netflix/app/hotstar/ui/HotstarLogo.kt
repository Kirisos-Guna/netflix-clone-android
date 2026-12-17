package com.netflix.app.hotstar.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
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
