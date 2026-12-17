package com.netflix.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.netflix.app.R

/**
 * Netflix's own typeface, lifted from the real Netflix app on the phone
 * (res/raw NetflixSansApp-Regular/Medium/Bold/Black). Bundled in the APK so
 * the phone's OEM/custom system font can never override glyph shapes or
 * metrics. Nav labels use the monospaced face the original app uses there
 * (system DroidSansMono, bundled as app_mono.ttf).
 */
val AppFont: FontFamily = FontFamily(
    Font(R.font.netflix_sans_regular, FontWeight.Normal),
    Font(R.font.netflix_sans_medium, FontWeight.Medium),
    Font(R.font.netflix_sans_bold, FontWeight.Bold),
    Font(R.font.netflix_sans_black, FontWeight.Black),
)

val NavMonoFont: FontFamily = FontFamily(
    Font(R.font.app_mono, FontWeight.Normal),
)

/** Material 3 typography pinned to the bundled family for every text style. */
val AppTypography: Typography = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.copy(fontFamily = AppFont),
        displayMedium = t.displayMedium.copy(fontFamily = AppFont),
        displaySmall = t.displaySmall.copy(fontFamily = AppFont),
        headlineLarge = t.headlineLarge.copy(fontFamily = AppFont),
        headlineMedium = t.headlineMedium.copy(fontFamily = AppFont),
        headlineSmall = t.headlineSmall.copy(fontFamily = AppFont),
        titleLarge = t.titleLarge.copy(fontFamily = AppFont),
        titleMedium = t.titleMedium.copy(fontFamily = AppFont),
        titleSmall = t.titleSmall.copy(fontFamily = AppFont),
        bodyLarge = t.bodyLarge.copy(fontFamily = AppFont),
        bodyMedium = t.bodyMedium.copy(fontFamily = AppFont),
        bodySmall = t.bodySmall.copy(fontFamily = AppFont),
        labelLarge = t.labelLarge.copy(fontFamily = AppFont),
        labelMedium = t.labelMedium.copy(fontFamily = AppFont),
        labelSmall = t.labelSmall.copy(fontFamily = AppFont),
    )
}
