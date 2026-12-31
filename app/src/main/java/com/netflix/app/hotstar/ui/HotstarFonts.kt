package com.netflix.app.hotstar.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import com.netflix.app.R

/**
 * JioHotstar's own typeface, lifted from the real app's APK — it bundles only
 * res/font/inter_regular.otf, inter_medium.otf and inter_semibold.otf (no
 * bold/black face), so bold text is the SemiBold face with a synthetic
 * embolden stroke, exactly like the original's rank numerals.
 */
val HsInter: FontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

/**
 * Pins the Hotstar front end to the layout grid it was measured on in the
 * original app: 1080 px @ 420 dpi = 411.43 dp wide (density 2.625). On the
 * emulator this is the identity; on a 1080 px @ 480 dpi phone it keeps every
 * measured dp at the same pixel proportions instead of stretching them 3/2.625.
 */
@Composable
fun HotstarWidthScale(content: @Composable () -> Unit) {
    val view = LocalView.current
    val density = LocalDensity.current
    val dm = view.resources.displayMetrics
    val shortSidePx = minOf(dm.widthPixels, dm.heightPixels).toFloat()
    val scaled = Density(
        density = if (shortSidePx > 0f) shortSidePx / 411.43f else density.density,
        fontScale = density.fontScale,
    )
    CompositionLocalProvider(LocalDensity provides scaled) { content() }
}
