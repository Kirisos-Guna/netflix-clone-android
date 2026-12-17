package com.netflix.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.netflix.app.data.AppState
import com.netflix.app.data.OfflineDownloads
import com.netflix.app.data.Profile
import com.netflix.app.data.Repository
import com.netflix.app.data.Title
import com.netflix.app.ui.components.AppIcons
import com.netflix.app.ui.components.ClassicSmileyArt
import com.netflix.app.ui.components.ProfileAvatar
import com.netflix.app.ui.components.Wordmark
import com.netflix.app.ui.components.noRippleClick
import com.netflix.app.ui.theme.AppFont
import com.netflix.app.ui.theme.FxColors
import com.netflix.app.ui.theme.NetflixWidthScale
import kotlinx.coroutines.delay

private val PROFILE_COLORS = listOf(
    Color(0xFF2B7BF5), Color(0xFFE5B80B), Color(0xFFD32F2F),
    Color(0xFF7E57C2), Color(0xFF2E7D32), Color(0xFFEF6C00),
)

/** Classic smiley palettes shown in "The Classics" row (real icons, flat colours). */
private val CLASSIC_ICONS = listOf(
    Color(0xFF2B7BF5) to "Blue Smile",
    Color(0xFFE5B80B) to "Yellow Smile",
    Color(0xFFD32F2F) to "Red Smile",
    Color(0xFF2E7D32) to "Green Smile",
    Color(0xFF7E57C2) to "Purple Smile",
    Color(0xFFEF6C00) to "Orange Smile",
)

private data class GatePromo(val title: Title, val tagline: String)

@Composable
fun ProfilesScreen(startEditing: Boolean = false, onPicked: () -> Unit) {
    NetflixWidthScale { ProfilesScreenBody(startEditing, onPicked) }
}

@Composable
private fun ProfilesScreenBody(startEditing: Boolean = false, onPicked: () -> Unit) {
    val context = LocalContext.current
    var editing by remember { mutableStateOf(startEditing) }
    var loadingId by remember { mutableStateOf<String?>(null) }
    var editorProfile by remember { mutableStateOf<Profile?>(null) }
    var choosingIcon by remember { mutableStateOf(false) }
    var pinTarget by remember { mutableStateOf<Profile?>(null) }

    LaunchedEffect(loadingId) {
        if (loadingId != null) {
            delay(900)
            Repository.profiles.firstOrNull { it.id == loadingId }?.let {
                AppState.selectProfile(it)
                onPicked()
            }
        }
    }
    LaunchedEffect(Unit) { Repository.loadHome() }

    var firstRunPrompted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!firstRunPrompted && Repository.profiles.isEmpty()) {
            firstRunPrompted = true
            editorProfile = Profile(Repository.newProfileId(), "", PROFILE_COLORS.first(), 0)
        }
    }

    val editor = editorProfile
    when {
        editor != null && choosingIcon -> {
            ChooseIconScreen(
                profile = editor,
                onBack = { choosingIcon = false },
                onPick = { url, color, face ->
                    editorProfile = editor.copy(avatarUrl = url, color = color, face = face)
                    choosingIcon = false
                },
            )
        }
        editor != null -> {
            EditProfileScreen(
                profile = editor,
                isNew = Repository.profiles.none { it.id == editor.id },
                canDelete = Repository.profiles.size > 1,
                onDraftChange = { editorProfile = it },
                onBack = {
                    val draft = editorProfile
                    var picked = false
                    if (draft != null && draft.name.isNotBlank()) {
                        val noActive = AppState.profile.value == null
                        Repository.upsertProfile(draft)
                        if (!noActive && AppState.profile.value?.id == draft.id) AppState.refreshProfile()
                        if (noActive && Repository.profiles.size == 1) {
                            AppState.selectProfile(draft)
                            picked = true
                        }
                    }
                    editorProfile = null
                    choosingIcon = false
                    // Real phone: leaving the editor returns to the view gate.
                    editing = false
                    if (picked) onPicked()
                },
                onChooseIcon = { choosingIcon = true },
                onDelete = {
                    if (Repository.deleteProfile(editor.id)) {
                        OfflineDownloads.deleteForProfile(editor.id)
                        if (AppState.profile.value?.id == editor.id) {
                            Repository.profiles.firstOrNull()?.let { AppState.selectProfile(it) }
                        }
                        editing = false
                    }
                    editorProfile = null
                    choosingIcon = false
                },
            )
        }
        else -> {
            ProfileGate(
                editing = editing,
                loadingId = loadingId,
                onProfileClick = { p ->
                    when {
                        editing -> {
                            editorProfile = p
                            choosingIcon = false
                        }
                        p.pin.isNotBlank() -> pinTarget = p
                        else -> loadingId = p.id
                    }
                },
                onAdd = {
                    if (Repository.profiles.size >= 5) {
                        android.widget.Toast.makeText(context, "Netflix allows up to 5 profiles.", android.widget.Toast.LENGTH_SHORT).show()
                    } else {
                        editorProfile = Profile(Repository.newProfileId(), "", PROFILE_COLORS.first(), 0)
                        choosingIcon = false
                    }
                },
                onEditToggle = { editing = !editing },
            )
        }
    }

    pinTarget?.let { locked ->
        UnlockProfileDialog(
            profile = locked,
            onDismiss = { pinTarget = null },
            onUnlocked = { pinTarget = null; loadingId = locked.id },
        )
    }
}

// ------------------------------------------------------------------ profile gate

private class GatePanelShape(private val edgeY: Float, private val sagitta: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path().apply {
            moveTo(0f, edgeY)
            quadraticBezierTo(size.width / 2f, edgeY - 2f * sagitta, size.width, edgeY)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

/** Real phone: 3 promo recommendations, each with a backdrop, logo and line of copy. */
private fun gatePromos(): List<GatePromo> {
    val rows = Repository.rows
    val out = ArrayList<GatePromo>()
    val preferred = listOf("New on Netflix", "Only on Netflix", "Top 10")
    for (key in preferred) {
        if (out.size >= 3) break
        val row = rows.firstOrNull { it.title.contains(key, true) } ?: continue
        val t = row.items.firstOrNull { it.backdrop.isNotBlank() && it.name.isNotBlank() } ?: continue
        if (out.none { it.title.id == t.id }) out += GatePromo(t, row.title)
    }
    for (row in rows) {
        if (out.size >= 3) break
        val t = row.items.firstOrNull { it.backdrop.isNotBlank() && it.name.isNotBlank() } ?: continue
        if (out.none { it.title.id == t.id }) out += GatePromo(t, row.title)
    }
    return out
}

@Composable
private fun PromoImage(promo: GatePromo?, zoom: Float, blur: Boolean, modifier: Modifier = Modifier) {
    if (promo == null) {
        Box(modifier.background(Color.Black))
        return
    }
    val url = promo.title.backdrop.ifBlank { promo.title.poster }
    val drawn = modifier.graphicsLayer {
        scaleX = zoom
        scaleY = zoom
    }.then(if (blur) Modifier.blur(24.dp) else Modifier)
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = drawn,
    )
}

@Composable
private fun PromoTitle(name: String) {
    val up = name.uppercase()
    val fs = when {
        up.length <= 9 -> 44.sp
        up.length <= 13 -> 34.sp
        else -> 27.sp
    }
    Text(
        up,
        color = Color.White,
        fontSize = fs,
        lineHeight = (fs.value * 1.05f).sp,
        fontWeight = FontWeight.Black,
        fontFamily = AppFont,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun ProfileGate(
    editing: Boolean,
    loadingId: String?,
    onProfileClick: (Profile) -> Unit,
    onAdd: () -> Unit,
    onEditToggle: () -> Unit,
) {
    val promos = gatePromos()
    val count = promos.size
    var promoIndex by remember { mutableIntStateOf(0) }
    var promoEpoch by remember { mutableIntStateOf(0) }
    val safeIndex = if (count == 0) 0 else promoIndex % count

    LaunchedEffect(safeIndex, promoEpoch, count) {
        if (count > 1) {
            delay(4000)
            promoIndex = (safeIndex + 1) % count
        }
    }
    val zoom = remember { Animatable(1.02f) }
    LaunchedEffect(safeIndex, count) {
        if (count > 0) {
            zoom.snapTo(1.02f)
            zoom.animateTo(1.10f, tween(5200, easing = LinearEasing))
        }
    }

    BackHandler(enabled = editing) { onEditToggle() }

    val density = LocalDensity.current
    val panelShape = remember(density) {
        val edge = with(density) { 575.3.dp.toPx() }
        val sag = with(density) { 12.7.dp.toPx() }
        GatePanelShape(edge, sag)
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(count) {
                if (count <= 1) return@pointerInput
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        total += dragAmount
                    },
                    onDragEnd = {
                        if (total < -60f) promoIndex = (safeIndex + 1) % count
                        else if (total > 60f) promoIndex = (safeIndex - 1 + count) % count
                        promoEpoch++
                    },
                )
            },
    ) {
        if (count > 0) {
            // 1. Sharp promo art with slow Ken Burns push.
            Crossfade(targetState = safeIndex, animationSpec = tween(900), label = "promoBack") { idx ->
                PromoImage(promos.getOrNull(idx), zoom.value, blur = false, modifier = Modifier.fillMaxSize())
            }
            // 2. Dark gradient into the title/tagline band (measured: fades ~y320-400 dp).
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.35f to Color.Transparent,
                            0.46f to Color.Black.copy(alpha = 0.55f),
                            0.54f to Color.Black.copy(alpha = 0.86f),
                            0.74f to Color.Black.copy(alpha = 0.90f),
                            1f to Color.Black.copy(alpha = 0.92f),
                        ),
                    ),
                ),
            )
            // 3. Red NETFLIX wordmark, title wordmark, promo copy (crossfade with art).
            Crossfade(targetState = safeIndex, animationSpec = tween(900), label = "promoText", modifier = Modifier.fillMaxSize()) { idx ->
                val promo = promos.getOrNull(idx) ?: return@Crossfade
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth().padding(top = 388.dp), contentAlignment = Alignment.TopCenter) {
                        Wordmark(height = 9.5.dp)
                    }
                    Box(
                        Modifier.fillMaxWidth().padding(top = 389.dp, start = 20.dp, end = 20.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) { PromoTitle(promo.title.name) }
                    Box(
                        Modifier.fillMaxWidth().padding(top = 458.dp, start = 20.dp, end = 20.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Text(
                            promo.tagline,
                            color = Color.White,
                            fontSize = 15.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        // 4. Frosted curved panel: same promo art continuing behind, blurred + dimmed.
        Box(Modifier.fillMaxSize().clip(panelShape)) {
            if (count > 0) {
                Crossfade(targetState = safeIndex, animationSpec = tween(900), label = "promoPanel") { idx ->
                    PromoImage(promos.getOrNull(idx), zoom.value, blur = true, modifier = Modifier.fillMaxSize())
                }
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.46f)))
        }

        if (loadingId != null) {
            val loadingProfile = Repository.profiles.firstOrNull { it.id == loadingId }
            if (loadingProfile != null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        ProfileAvatar(loadingProfile, 120.dp, corner = 18.dp)
                        Spacer(Modifier.height(36.dp))
                        CircularProgressIndicator(color = FxColors.Red, strokeWidth = 3.dp, modifier = Modifier.size(44.dp))
                    }
                }
            }
            return@Box
        }

        // 5. Gate content (positions measured off the phone, in dp from the top).
        Box(Modifier.fillMaxWidth().padding(top = 517.5.dp), contentAlignment = Alignment.TopCenter) {
            Text(
                if (editing) "Edit Profiles" else "Choose your profile",
                color = Color(0xFFB3B3B3),
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        val profiles = Repository.profiles
        Box(Modifier.fillMaxWidth().padding(top = 546.dp)) {
            val rowModifier = if (profiles.size > 3) {
                Modifier.align(Alignment.TopCenter).horizontalScroll(rememberScrollState())
            } else {
                Modifier.align(Alignment.TopCenter)
            }
            Row(
                modifier = rowModifier,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                profiles.forEach { p ->
                    ProfileGateItem(profile = p, editing = editing, onClick = { onProfileClick(p) })
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 663.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Top,
        ) {
            GateActionTile(
                label = "Add",
                icon = {
                    Icon(AppIcons.Add, "Add profile", tint = Color.White, modifier = Modifier.size(28.dp))
                },
                onClick = onAdd,
            )
            Spacer(Modifier.width(12.dp))
            GateActionTile(
                label = if (editing) "Done" else "Edit",
                icon = {
                    if (editing) {
                        Icon(AppIcons.Close, "Exit edit profiles", tint = Color.White, modifier = Modifier.size(38.dp))
                    } else {
                        Icon(AppIcons.Edit, "Edit profiles", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                },
                onClick = onEditToggle,
            )
        }
    }
}

@Composable
private fun ProfileGateItem(profile: Profile, editing: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(100.dp).noRippleClick(onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            ProfileAvatar(profile, 72.dp, corner = 12.dp)
            if (editing) {
                Box(
                    Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.80f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.Edit, "Edit ${profile.name}", tint = Color.White, modifier = Modifier.size(32.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            profile.name,
            color = Color.White,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun GateActionTile(label: String, icon: @Composable () -> Unit, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(100.dp).noRippleClick(onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Spacer(Modifier.height(8.dp))
        Text(
            label,
            color = Color.White,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

// ------------------------------------------------------------------ edit profile

@Composable
private fun EditProfileScreen(
    profile: Profile,
    isNew: Boolean,
    canDelete: Boolean,
    onDraftChange: (Profile) -> Unit,
    onBack: () -> Unit,
    onChooseIcon: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var pinDialog by remember { mutableStateOf(false) }
    BackHandler { onBack() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding(),
        ) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(44.dp).noRippleClick(onBack), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Back, "Back", tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    if (isNew) "Add Profile" else "Edit Profile",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.align(Alignment.CenterHorizontally).size(112.dp).noRippleClick(onChooseIcon),
            ) {
                ProfileAvatar(profile = profile, size = 112.dp, corner = 10.dp)
                Box(
                    Modifier.align(Alignment.BottomEnd).size(26.dp).clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFFF2F2F2)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.Edit, "Change profile icon", tint = Color.Black, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(20.dp))
            BasicTextField(
                value = profile.name,
                onValueChange = { if (it.length <= 24) onDraftChange(profile.copy(name = it)) },
                singleLine = true,
                textStyle = TextStyle(
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = AppFont,
                ),
                cursorBrush = SolidColor(Color.White),
                modifier = Modifier.align(Alignment.CenterHorizontally)
                    .width(240.dp).height(57.dp)
                    .background(Color(0xFF262626), RoundedCornerShape(5.dp)),
                decorationBox = { inner ->
                    Box(
                        Modifier.fillMaxSize().padding(horizontal = 13.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (profile.name.isBlank()) {
                            Text(
                                "Name",
                                color = Color(0xFF8C8C8C),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AppFont,
                            )
                        }
                        inner()
                    }
                },
            )
            Spacer(Modifier.height(20.dp))
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                if (isNew) {
                    EditCardRow(
                        icon = AppIcons.Account,
                        title = "Kid?",
                        subtitle = "Kids profiles only show kid-friendly shows and movies.",
                        toggle = profile.isKids,
                        onToggle = { onDraftChange(profile.copy(isKids = it)) },
                    )
                    Spacer(Modifier.height(8.dp))
                }
                EditCardRow(
                    icon = AppIcons.Shield,
                    title = "Parental Controls",
                    subtitle = "No restrictions",
                    onClick = {},
                )
                Spacer(Modifier.height(8.dp))
                EditCardRow(
                    icon = AppIcons.Lock,
                    title = "Profile lock",
                    subtitle = if (profile.pin.isBlank()) "Add a 4-digit PIN to this profile" else "PIN is set",
                    onClick = { pinDialog = true },
                )
                Spacer(Modifier.height(8.dp))
                EditCardRow(
                    icon = AppIcons.Translate,
                    title = "Display Language",
                    subtitle = "Change the language of the text you see on Netflix across all devices.",
                    onClick = {},
                )
                Spacer(Modifier.height(8.dp))
                EditCardRow(
                    icon = AppIcons.Subtitles,
                    title = "Audio & Subtitle Languages",
                    subtitle = "Choose the languages you like to watch shows and movies in.",
                    onClick = {},
                )
                Spacer(Modifier.height(8.dp))
                EditCardRow(
                    icon = AppIcons.TextFields,
                    title = "Subtitle Appearance",
                    subtitle = "Change the way subtitles appear on phones and tablets.",
                    onClick = {},
                )
                Spacer(Modifier.height(8.dp))
                EditCardRow(
                    icon = AppIcons.SkipNext,
                    title = "Autoplay Next Episode",
                    subtitle = "On all devices",
                    toggle = profile.autoplayNext,
                    onToggle = { onDraftChange(profile.copy(autoplayNext = it)) },
                )
                Spacer(Modifier.height(8.dp))
                EditCardRow(
                    icon = AppIcons.Autorenew,
                    title = "Autoplay Previews",
                    subtitle = "On all devices",
                    toggle = profile.autoplayPreviews,
                    onToggle = { onDraftChange(profile.copy(autoplayPreviews = it)) },
                )
                Spacer(Modifier.height(112.dp))
            }
        }

        // Fixed footer: Delete Profile (real ink #B3B3B3, trash + 16 sp bold).
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black)
                .navigationBarsPadding().height(72.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isNew) {
                Text(
                    "Create Profile",
                    color = if (profile.name.isBlank()) Color.Black.copy(alpha = 0.45f) else Color.Black,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp))
                        .background(if (profile.name.isBlank()) Color.White.copy(alpha = 0.45f) else Color.White)
                        .noRippleClick { if (profile.name.isNotBlank()) onBack() }
                        .padding(horizontal = 26.dp, vertical = 12.dp),
                )
            } else if (canDelete) {
                Row(
                    Modifier.noRippleClick { confirmDelete = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(AppIcons.Delete, null, tint = Color(0xFFB3B3B3), modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Delete Profile", color = Color(0xFFB3B3B3), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (pinDialog) {
        ProfilePinDialog(
            current = profile.pin,
            onDismiss = { pinDialog = false },
            onSave = { onDraftChange(profile.copy(pin = it)); pinDialog = false },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = FxColors.Card,
            titleContentColor = Color.White,
            textContentColor = FxColors.TextSecondary,
            title = { Text("Delete ${profile.name}?") },
            text = { Text("The profile, its list, ratings and watch progress will be removed from this device.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Delete", color = FxColors.Red) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = Color.White) }
            },
        )
    }
}

@Composable
private fun EditCardRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    toggle: Boolean? = null,
    onToggle: ((Boolean) -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xFF1A1A1A))
            .then(if (onClick != null) Modifier.noRippleClick(onClick) else Modifier)
            .padding(start = 15.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(23.dp), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color(0xFFE6E6E6), modifier = Modifier.size(23.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color(0xFFB3B3B3), fontSize = 13.5.sp, lineHeight = 18.sp)
        }
        if (toggle != null && onToggle != null) {
            Spacer(Modifier.width(12.dp))
            NetflixSwitch(checked = toggle, onCheckedChange = onToggle)
        } else {
            Icon(AppIcons.ChevronRight, null, tint = Color(0xFFB3B3B3), modifier = Modifier.size(18.dp))
        }
    }
}

/** Real phone switch: 31.3 × 16 dp track, 19.7 dp white thumb, ON #006FE6. */
@Composable
private fun NetflixSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val t by animateFloatAsState(if (checked) 1f else 0f, tween(160), label = "pfSwitch")
    Box(
        Modifier.size(width = 46.dp, height = 28.dp).noRippleClick { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val trackW = 31.3.dp.toPx()
            val trackH = 16.dp.toPx()
            val thumbD = 19.7.dp.toPx()
            val left = (size.width - trackW) / 2f
            val top = (size.height - trackH) / 2f
            drawRoundRect(
                color = lerp(Color(0xFF444444), Color(0xFF006FE6), t),
                topLeft = Offset(left, top),
                size = Size(trackW, trackH),
                cornerRadius = CornerRadius(trackH / 2f),
            )
            val thumbX = left + thumbD / 2f + (trackW - thumbD) * t
            drawCircle(Color.White, radius = thumbD / 2f, center = Offset(thumbX, size.height / 2f))
        }
    }
}

// ------------------------------------------------------------------ choose icon

@Composable
private fun ChooseIconScreen(
    profile: Profile,
    onBack: () -> Unit,
    onPick: (url: String, color: Color, face: Int) -> Unit,
) {
    BackHandler { onBack() }
    val titles = Repository.rows.flatMap { it.items }.distinctBy { it.id }
        .filter { it.name.isNotBlank() && (it.poster.isNotBlank() || it.backdrop.isNotBlank()) }
        .take(10)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(44.dp).noRippleClick(onBack), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Back, "Back", tint = Color.White, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("Choose Icon", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(26.dp))
            IconSectionTitle("The Classics")
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CLASSIC_ICONS.forEach { (color, label) ->
                    Box(
                        Modifier.size(100.dp).clip(RoundedCornerShape(4.dp))
                            .noRippleClick { onPick("", color, 0) },
                    ) { ClassicSmileyArt(color, Modifier.fillMaxSize()) }
                }
            }
            Spacer(Modifier.height(26.dp))
            IconSectionTitle("History")
            Spacer(Modifier.height(4.dp))
            Row(Modifier.padding(start = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.size(100.dp).clip(RoundedCornerShape(4.dp)),
                ) { ProfileAvatar(profile = profile, size = 100.dp, corner = 0.dp) }
            }
            Spacer(Modifier.height(24.dp))
            titles.forEach { title ->
                Text(
                    title.name.uppercase(),
                    color = Color.White,
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = AppFont,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                )
                val images = listOf(title.backdrop, title.poster).filter { it.isNotBlank() }.distinct()
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(start = 12.dp, end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    images.forEach { image ->
                        Box(
                            Modifier.size(100.dp).clip(RoundedCornerShape(4.dp))
                                .noRippleClick { onPick(image, profile.color, profile.face) },
                        ) {
                            AsyncImage(
                                model = image,
                                contentDescription = title.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun IconSectionTitle(text: String) {
    Text(
        text,
        color = Color.White,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 12.dp),
    )
}

// ------------------------------------------------------------------ dialogs

@Composable
private fun ProfilePinDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var value by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FxColors.Card,
        titleContentColor = Color.White,
        textContentColor = FxColors.TextSecondary,
        title = { Text("Profile lock") },
        text = {
            Column {
                Text(if (current.isBlank()) "Set a 4-digit PIN for this profile." else "Change the 4-digit PIN.")
                Spacer(Modifier.height(12.dp))
                BasicTextField(
                    value = value,
                    onValueChange = { input -> if (input.length <= 4 && input.all(Char::isDigit)) value = input },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 22.sp, letterSpacing = 8.sp, fontFamily = AppFont),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF2A2A2A), RoundedCornerShape(4.dp)).padding(12.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(value) }, enabled = value.length == 4) {
                Text("Save", color = if (value.length == 4) Color.White else Color(0xFF666666))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Color.White) } },
    )
}

@Composable
private fun UnlockProfileDialog(profile: Profile, onDismiss: () -> Unit, onUnlocked: () -> Unit) {
    var value by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = FxColors.Card,
        titleContentColor = Color.White,
        textContentColor = FxColors.TextSecondary,
        title = { Text("Profile lock") },
        text = {
            Column {
                Text("Enter the 4-digit PIN for ${profile.name}.")
                Spacer(Modifier.height(12.dp))
                BasicTextField(
                    value = value,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) { value = it; error = false } },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 22.sp, letterSpacing = 8.sp, fontFamily = AppFont),
                    cursorBrush = SolidColor(Color.White),
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF2A2A2A), RoundedCornerShape(4.dp)).padding(12.dp),
                )
                if (error) {
                    Spacer(Modifier.height(8.dp))
                    Text("Wrong PIN. Try again.", color = FxColors.Red, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (value == profile.pin) onUnlocked() else error = true }, enabled = value.length == 4) {
                Text("Enter", color = if (value.length == 4) Color.White else Color(0xFF666666))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Color.White) } },
    )
}
