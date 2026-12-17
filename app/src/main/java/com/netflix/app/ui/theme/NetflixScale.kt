package com.netflix.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density

/**
 * Lays the Netflix chrome out on a 360 dp-wide canvas regardless of the
 * device's dp width: density becomes screenWidthPx / 360. On a 360 dp phone
 * (1080 px @ density 3) this is the identity; on a 411 dp emulator it scales
 * every dp by 1080/360 so the screen renders at the same pixel proportions
 * as the real Netflix home frame captured off the phone.
 */
@Composable
fun NetflixWidthScale(content: @Composable () -> Unit) {
    val view = LocalView.current
    val density = LocalDensity.current
    val dm = view.resources.displayMetrics
    val shortSidePx = minOf(dm.widthPixels, dm.heightPixels).toFloat()
    val scaled = Density(
        density = if (shortSidePx > 0f) shortSidePx / 360f else density.density,
        fontScale = density.fontScale,
    )
    CompositionLocalProvider(LocalDensity provides scaled) { content() }
}
