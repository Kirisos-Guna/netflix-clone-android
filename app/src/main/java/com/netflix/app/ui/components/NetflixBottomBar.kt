package com.netflix.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netflix.app.data.AppState
import com.netflix.app.data.Repository
import com.netflix.app.ui.theme.NavMonoFont
import com.netflix.app.ui.theme.NetflixWidthScale
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.text.style.TextOverflow

enum class BottomSection { HOME, CLIPS, SEARCH, MY }

/**
 * The floating Netflix navigation pill measured off the real app on the
 * phone: 326 x 64 dp at 8 dp above the bottom edge, 1 dp #424242 stroke on a
 * #2D2D2D fill, four 76 x 48 dp tabs with a 2 dp gap, active tab a #383838
 * capsule. Home / Clips / Search icons are traced from the phone frame;
 * My Netflix is the blue gradient avatar. Labels use the same 10sp
 * monospaced bold face the original app uses in the bar.
 */
@Composable
fun NetflixBottomBar(
    selected: BottomSection,
    onHome: () -> Unit,
    onClips: () -> Unit,
    onSearch: () -> Unit,
    onMy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Live copy of the selected profile so the bar reacts to every icon / name
    // / kids change: AppState swaps on select, Repository holds the edited row.
    val activeId = AppState.profile.value?.id
    val activeProfile = Repository.profiles.firstOrNull { it.id == activeId }
        ?: AppState.profile.value
    NetflixWidthScale {
    Box(
        modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 8.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            Modifier
                .size(width = 326.dp, height = 64.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(Color(0xFF2D2D2D))
                .border(1.dp, Color(0xFF424242), RoundedCornerShape(32.dp))
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            BottomItem("Home", selected == BottomSection.HOME, onHome) { tint ->
                Icon(
                    AppIcons.NavHome, null, tint = tint,
                    modifier = Modifier.size(24.dp),
                )
            }
            BottomItem("Clips", selected == BottomSection.CLIPS, onClips) { tint ->
                Icon(
                    AppIcons.NavClips, null, tint = tint,
                    modifier = Modifier.size(24.dp),
                )
            }
            BottomItem("Search", selected == BottomSection.SEARCH, onSearch) { tint ->
                Icon(
                    AppIcons.NavSearch, null, tint = tint,
                    modifier = Modifier.size(24.dp),
                )
            }
            BottomItem("My Netflix", selected == BottomSection.MY, onMy) {
                // Real phone: the tab carries the selected profile's own avatar
                // (classic smiley colour, kids rainbow or picked artwork), full
                // colour in both selected and unselected states.
                val shown = activeProfile
                if (shown != null) {
                    ProfileAvatar(profile = shown, size = 24.dp, corner = 8.3.dp)
                } else {
                    Box(Modifier.size(24.dp).clip(RoundedCornerShape(8.3.dp))) {
                        ClassicSmileyArt(Color(0xFF2B7BF5), Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
    }
}

private val InactiveIcon = Color(0xFF969696)
private val InactiveLabel = Color(0xFFC0C0C0)
private val ActiveCapsule = Color(0xFF383838)

@Composable
private fun BottomItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    Box(
        Modifier
            .width(76.dp)
            .height(48.dp)
            .background(if (selected) ActiveCapsule else Color.Transparent, RoundedCornerShape(24.dp))
            .noRippleClick(onClick),
    ) {
        // 24 dp icon box centred 16 dp below the tab top (top edge at 4 dp),
        // matching the measured 2196 px centre line on the phone frame.
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = 4.dp).size(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            icon(if (selected) Color.White else InactiveIcon)
        }
        Text(
            label,
            color = if (selected) Color.White else InactiveLabel,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = NavMonoFont,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
            modifier = Modifier.wrapContentWidth(unbounded = true)
                .align(Alignment.TopCenter).offset(y = 33.dp),
        )
    }
}
