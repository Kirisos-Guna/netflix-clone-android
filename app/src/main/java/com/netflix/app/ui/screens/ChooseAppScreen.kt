package com.netflix.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netflix.app.data.AppState
import com.netflix.app.data.Repository
import com.netflix.app.hotstar.ui.HotstarStar
import com.netflix.app.prime.ui.components.BrandMark
import com.netflix.app.prime.ui.components.PrimeBlue
import com.netflix.app.ui.components.ProfileAvatar
import com.netflix.app.ui.components.Wordmark
import com.netflix.app.ui.components.noRippleClick
import com.netflix.app.ui.theme.NetflixWidthScale
import kotlin.math.roundToInt

/**
 * Post-profile "Choose your app" hub. Cards instead of floating logos:
 * one wide Netflix card on top, Prime and JioHotstar tiles side by side under
 * it, with the selected profile and title centred above the block.
 */
@Composable
fun ChooseAppScreen(
    onNetflix: () -> Unit,
    onPrime: () -> Unit,
    onHotstar: () -> Unit,
    onBack: () -> Unit,
) {
    NetflixWidthScale {
        BackHandler { onBack() }
        val activeId = AppState.profile.value?.id
        val profile = Repository.profiles.firstOrNull { it.id == activeId } ?: AppState.profile.value
        val enter = remember { Animatable(0f) }
        LaunchedEffect(Unit) { enter.animateTo(1f, tween(300)) }

        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0xFF151515),
                    0.5f to Color(0xFF050505),
                    1f to Color(0xFF000000),
                ),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .offset { IntOffset(0, ((1f - enter.value) * 26.dp.toPx()).roundToInt()) }
                    .alpha(enter.value),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (profile != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfileAvatar(profile = profile, size = 40.dp, corner = 8.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            profile.name,
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(26.dp))
                }
                Text(
                    "Choose your app",
                    color = Color.White,
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(24.dp))

                // Wide Netflix card.
                AppChoiceCard(
                    label = "Netflix",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(128.dp),
                    onClick = onNetflix,
                ) {
                    Wordmark(height = 32.dp)
                }
                Spacer(Modifier.height(12.dp))

                // Prime and JioHotstar tiles side by side.
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppChoiceCard(
                        label = "Prime",
                        modifier = Modifier.weight(1f).height(128.dp),
                        onClick = onPrime,
                    ) {
                        BrandMark(color = PrimeBlue, size = 30.sp)
                    }
                    AppChoiceCard(
                        label = "JioHotstar",
                        modifier = Modifier.weight(1f).height(128.dp),
                        onClick = onHotstar,
                    ) {
                        CompactHotstarPill()
                    }
                }
            }
        }
    }
}

@Composable
private fun AppChoiceCard(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    logo: @Composable () -> Unit,
) {
    Box(
        modifier.clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF171717))
            .border(1.dp, Color(0xFF2C2C2C), RoundedCornerShape(20.dp))
            .semantics { contentDescription = label }
            .noRippleClick(onClick),
        contentAlignment = Alignment.Center,
    ) { logo() }
}

/** JioHotstar pill scaled to fit the half-width tile (same gradient rim + spark). */
@Composable
private fun CompactHotstarPill() {
    val shape = RoundedCornerShape(21.dp)
    Row(
        Modifier
            .height(42.dp)
            .background(Color(0xFF0C0A1E), shape)
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(Color(0xFF2E6BFF), Color(0xFF9B3BFF), Color(0xFFE5489B)),
                ),
                shape = shape,
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HotstarStar(Modifier.size(20.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            "JioHotstar",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
