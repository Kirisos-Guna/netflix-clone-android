@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.netflix.app.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.offline.Download
import com.netflix.app.data.AppState
import com.netflix.app.data.DownloadMeta
import com.netflix.app.data.OfflineDownloads
import com.netflix.app.data.Profile
import com.netflix.app.data.Repository
import com.netflix.app.ui.Nav
import com.netflix.app.ui.components.AppIcons
import com.netflix.app.ui.components.NetflixDownloadedCheck
import com.netflix.app.ui.components.NetflixDownloadErrorIcon
import com.netflix.app.ui.components.NetflixDownloadStatusIcon
import com.netflix.app.ui.components.NfIcons
import com.netflix.app.ui.components.Poster
import com.netflix.app.ui.components.ProfileAvatar
import com.netflix.app.ui.components.noRippleClick
import com.netflix.app.ui.theme.NetflixWidthScale
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Real Netflix Downloads page, measured off the phone capture (1080x2340 @3x):
// 360 dp canvas, 44 dp header, 48 dp Smart Downloads row, 138x77.6 dp 16:9 box
// art rows, 196 dp blue edit bar, 138 dp thumb + 14 sp bold title / 13 sp grey
// meta / 10 sp status, dashed 337x101 dp Downloads-for-You box, 40 dp #333333
// action pills pinned above the floating bottom nav.

private val DlSecondary = Color(0xFF808080)
private val DlSmallCaps = Color(0xFFC4C4C4)
private val DlButtonBg = Color(0xFF333333)
private val DlBlue = Color(0xFF448EF4)
private val DlAmber = Color(0xFFD89D31)
private val DlRed = Color(0xFFE50914)
private val DlDashed = Color(0xFF444444)
private val DlCheckGrey = Color(0xFF5A5A5A)
private val ThumbW = 138.dp
private val ThumbH = 77.625.dp

private data class DlEntry(val download: Download, val meta: DownloadMeta)

private data class DlGroup(
    val key: String,
    val titleId: String,
    val title: String,
    val art: String,
    val isSeries: Boolean,
    val items: List<DlEntry>,
    val latestStart: Long,
)

private val SeasonEpisode = Regex("""^\s*S(\d+):E(\d+)""", RegexOption.IGNORE_CASE)

private fun seasonOf(meta: DownloadMeta): Int? =
    SeasonEpisode.find(meta.episode)?.groupValues?.getOrNull(1)?.toIntOrNull()

private fun episodeNumberOf(meta: DownloadMeta): Int? =
    SeasonEpisode.find(meta.episode)?.groupValues?.getOrNull(2)?.toIntOrNull()

private fun episodeTitleOf(meta: DownloadMeta): String =
    meta.episodeTitle.ifBlank {
        meta.episode.substringAfter('"').substringBefore('"')
    }.ifBlank { meta.episode.ifBlank { meta.title } }

private fun isSeriesMeta(meta: DownloadMeta): Boolean =
    meta.episode.isNotBlank() || meta.episodeTitle.isNotBlank()

private fun DlEntry.percent(): Int =
    OfflineDownloads.displayPercent(download).toInt().coerceIn(0, 100)

private fun DlEntry.isCompleted(): Boolean = download.state == Download.STATE_COMPLETED

private fun DlEntry.isFailed(): Boolean = download.state == Download.STATE_FAILED

private fun DlEntry.isPaused(): Boolean = !isCompleted() && OfflineDownloads.isPaused(download)

private fun DlEntry.isActive(): Boolean = !isCompleted() && !isFailed() && !isPaused()

private fun DlEntry.sizeBytes(): Long =
    if (download.contentLength > 0) download.contentLength else download.bytesDownloaded

/** Netflix writes sizes in decimal MB / GB ("540 MB", "1.2 GB"). */
private fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / 1_000_000.0
    return if (mb >= 1000.0) {
        val gb = (mb / 1000.0 * 10.0).roundToInt() / 10.0
        if (gb == gb.toLong().toDouble()) "${gb.toLong()} GB" else "%.1f GB".format(gb)
    } else {
        "${mb.roundToInt()} MB"
    }
}

private fun buildGroups(downloads: Collection<Download>, profileId: String): List<DlGroup> {
    val entries = downloads.mapNotNull { d ->
        val meta = DownloadMeta.from(d.request.data.toString(Charsets.UTF_8)) ?: return@mapNotNull null
        // Prime and Hotstar rows carry their own provider CDN posters; keep
        // them out of the Netflix downloads list.
        if (meta.poster.startsWith("https://imgcdn.kim/pv/") || meta.poster.startsWith("https://imgcdn.kim/hs/")) {
            return@mapNotNull null
        }
        val owner = meta.profileId
        val mine = if (owner.isNullOrBlank()) {
            profileId == Repository.profiles.firstOrNull()?.id.orEmpty()
        } else {
            owner == profileId
        }
        if (mine) DlEntry(d, meta) else null
    }
    return entries.groupBy { it.meta.titleId.ifBlank { "title:" + it.meta.title } }
        .map { (key, items) ->
            val sorted = items.sortedWith(
                compareBy({ seasonOf(it.meta) ?: 0 }, { episodeNumberOf(it.meta) ?: 0 }, { it.download.startTimeMs }),
            )
            val first = sorted.first()
            DlGroup(
                key = key,
                titleId = first.meta.titleId,
                title = first.meta.title.ifBlank { "Untitled" },
                art = first.meta.backdrop.ifBlank { first.meta.poster },
                isSeries = sorted.any { isSeriesMeta(it.meta) },
                items = sorted,
                latestStart = items.maxOf { it.download.startTimeMs },
            )
        }
        .sortedByDescending { it.latestStart }
}

@Composable
fun DownloadsScreen(nav: Nav) {
    NetflixWidthScale { DownloadsScreenBody(nav) }
}

@Composable
private fun DownloadsScreenBody(nav: Nav) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        while (true) {
            OfflineDownloads.refresh()
            OfflineDownloads.refreshLive()
            delay(500)
        }
    }

    val profile = AppState.profile.value ?: Repository.profiles.firstOrNull()
    val profileId = profile?.id.orEmpty()
    val groups = buildGroups(OfflineDownloads.downloads.values, profileId)

    var editing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var openedSeries by remember { mutableStateOf<String?>(null) }

    val opened = openedSeries?.let { key -> groups.firstOrNull { it.key == key } }
    val flatEntries = groups.flatMap { it.items }
    val selectedEntries = flatEntries.filter { it.download.request.id in selected }
    val selectedBytes = selectedEntries.sumOf { it.sizeBytes() }

    fun exitEdit() {
        editing = false
        selected = emptySet()
    }

    fun toggleGroup(group: DlGroup) {
        val ids = group.items.map { it.download.request.id }.toSet()
        selected = if (ids.all { it in selected }) selected - ids else selected + ids
    }

    fun toggleEntry(entry: DlEntry) {
        val id = entry.download.request.id
        selected = if (id in selected) selected - id else selected + id
    }

    fun deleteSelected() {
        selectedEntries.forEach { OfflineDownloads.delete(it.download.request.id) }
        selected = emptySet()
        OfflineDownloads.refresh()
    }

    LaunchedEffect(groups.isEmpty()) {
        if (groups.isEmpty() && editing) exitEdit()
        if (openedSeries != null && groups.none { it.key == openedSeries }) openedSeries = null
    }

    BackHandler {
        when {
            opened != null -> {
                if (editing) exitEdit()
                openedSeries = null
            }
            editing -> exitEdit()
            else -> nav.back()
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            DownloadsHeader(
                title = opened?.title ?: "Downloads",
                titleSpacer = if (opened != null) 0.dp else 8.dp,
                onBack = {
                    when {
                        opened != null -> {
                            if (editing) exitEdit()
                            openedSeries = null
                        }
                        editing -> exitEdit()
                        else -> nav.back()
                    }
                },
            )

            if (opened != null) {
                // Series downloads page (the real title drill-down: season
                // heading, episode rows with progress bars, status marks).
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 200.dp),
                ) {
                    if (!editing) {
                        item { Spacer(Modifier.height(19.dp)) }
                        item {
                            SmartDownloadsRow(
                                onSettings = { Toast.makeText(context, "Smart Downloads are on", Toast.LENGTH_SHORT).show() },
                                onEdit = if (opened.items.isNotEmpty()) {
                                    { editing = true; selected = emptySet() }
                                } else null,
                            )
                        }
                        item { Spacer(Modifier.height(39.dp)) }
                    } else {
                        item { Spacer(Modifier.height(4.dp)) }
                        item {
                            EditBar(
                                count = selectedEntries.size,
                                bytes = selectedBytes,
                                onExit = { exitEdit() },
                                onDelete = { deleteSelected() },
                            )
                        }
                        item { Spacer(Modifier.height(22.dp)) }
                    }

                    val bySeason = opened.items.groupBy { seasonOf(it.meta) ?: 0 }.toSortedMap()
                    bySeason.forEach { (season, eps) ->
                        item(key = "season-${opened.key}-$season") {
                            SeasonHeading(title = opened.title, season = season)
                        }
                        item { Spacer(Modifier.height(6.dp)) }
                        itemsIndexed(eps, key = { _, e -> e.download.request.id }) { idx, entry ->
                            Column {
                                EpisodeDownloadRow(
                                    entry = entry,
                                    editing = editing,
                                    checked = entry.download.request.id in selected,
                                    onClick = {
                                        if (editing) {
                                            toggleEntry(entry)
                                        } else if (entry.isCompleted()) {
                                            nav.offline(entry.download.request.id)
                                        } else {
                                            nav.detail(opened.titleId)
                                        }
                                    },
                                )
                                if (idx < eps.lastIndex) Spacer(Modifier.height(10.dp))
                            }
                        }
                        item { Spacer(Modifier.height(20.dp)) }
                    }
                }
            } else {
                // Main Downloads page: Smart Downloads row / edit bar, profile,
                // grouped title rows, Downloads for You section.
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 200.dp),
                ) {
                    if (!editing) {
                        item { Spacer(Modifier.height(19.dp)) }
                        item {
                            SmartDownloadsRow(
                                onSettings = { Toast.makeText(context, "Smart Downloads are on", Toast.LENGTH_SHORT).show() },
                                onEdit = if (groups.isNotEmpty()) {
                                    { editing = true; selected = emptySet() }
                                } else null,
                            )
                        }
                        if (groups.isEmpty()) {
                            item { Spacer(Modifier.height(14.dp)) }
                        } else {
                            item { Spacer(Modifier.height(39.dp)) }
                            if (profile != null) item { ProfileRow(profile) }
                            item { Spacer(Modifier.height(6.dp)) }
                            itemsIndexed(groups, key = { _, g -> g.key }) { idx, group ->
                                Column {
                                    MainGroupRow(
                                        group = group,
                                        editing = editing,
                                        checked = group.items.all { it.download.request.id in selected },
                                        onClick = {
                                            if (editing) {
                                                toggleGroup(group)
                                            } else if (group.isSeries) {
                                                openedSeries = group.key
                                            } else {
                                                val entry = group.items.first()
                                                if (entry.isCompleted()) nav.offline(entry.download.request.id)
                                                else nav.detail(group.titleId)
                                            }
                                        },
                                    )
                                    if (idx < groups.lastIndex) Spacer(Modifier.height(10.dp))
                                }
                            }
                            item { Spacer(Modifier.height(40.dp)) }
                        }
                    } else {
                        item { Spacer(Modifier.height(4.dp)) }
                        item {
                            EditBar(
                                count = selectedEntries.size,
                                bytes = selectedBytes,
                                onExit = { exitEdit() },
                                onDelete = { deleteSelected() },
                            )
                        }
                        item { Spacer(Modifier.height(22.dp)) }
                        if (profile != null) item { ProfileRow(profile) }
                        item { Spacer(Modifier.height(6.dp)) }
                        itemsIndexed(groups, key = { _, g -> g.key }) { idx, group ->
                            Column {
                                MainGroupRow(
                                    group = group,
                                    editing = editing,
                                    checked = group.items.all { it.download.request.id in selected },
                                    onClick = { toggleGroup(group) },
                                )
                                if (idx < groups.lastIndex) Spacer(Modifier.height(10.dp))
                            }
                        }
                        item { Spacer(Modifier.height(40.dp)) }
                    }

                    item { SmartSectionHeading() }
                    item { Spacer(Modifier.height(8.dp)) }
                    item { DownloadsForYouBox() }
                }
            }
        }

        // Pinned action pill above the floating bottom navigation bar.
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 146.dp)) {
            if (opened == null) {
                ActionPill("Find More to Download") { nav.search() }
            } else {
                ActionPill("View More Episodes") { nav.detail(opened.titleId) }
            }
        }
    }
}

@Composable
private fun DownloadsHeader(
    title: String,
    onBack: () -> Unit,
    titleSpacer: Dp = 8.dp,
) {
    Row(
        Modifier.fillMaxWidth().height(44.dp).padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(width = 56.dp, height = 44.dp).noRippleClick(onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.Back, "Navigate up", tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(titleSpacer))
        Text(
            title,
            color = Color.White,
            fontSize = 23.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier.size(width = 48.dp, height = 44.dp).noRippleClick { },
            contentAlignment = Alignment.Center,
        ) {
            DlCastIcon()
        }
    }
}

@Composable
private fun SmartDownloadsRow(
    onSettings: () -> Unit,
    onEdit: (() -> Unit)?,
) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).noRippleClick(onSettings),
            contentAlignment = Alignment.Center,
        ) {
            DlGearIcon()
        }
        Text(
            "Smart Downloads",
            color = Color.White,
            fontSize = 18.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onEdit != null) {
            Box(
                Modifier.size(48.dp).noRippleClick(onEdit),
                contentAlignment = Alignment.Center,
            ) {
                DlPencilIcon()
            }
        }
    }
}

@Composable
private fun ProfileRow(profile: Profile) {
    Row(
        Modifier.fillMaxWidth().height(32.dp).padding(start = 12.dp, end = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileAvatar(profile, 24.dp, corner = 2.dp)
        Spacer(Modifier.width(9.dp))
        Text(
            profile.name,
            color = Color.White,
            fontSize = 18.5.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EditBar(
    count: Int,
    bytes: Long,
    onExit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(56.dp).background(DlBlue).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(24.dp).noRippleClick(onExit),
            contentAlignment = Alignment.Center,
        ) {
            DlXIcon()
        }
        Spacer(Modifier.width(20.dp))
        Text(
            if (count == 0) "Select Items to Remove" else "$count (${formatSize(bytes)})",
            color = Color.White,
            fontSize = 16.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (count > 0) {
            Box(
                Modifier.size(24.dp).noRippleClick(onDelete),
                contentAlignment = Alignment.Center,
            ) {
                DlTrashIcon()
            }
        }
    }
}

@Composable
private fun MainGroupRow(
    group: DlGroup,
    editing: Boolean,
    checked: Boolean,
    onClick: () -> Unit,
) {
    val first = group.items.first()
    val totalBytes = group.items.sumOf { it.sizeBytes() }
    Row(
        Modifier.fillMaxWidth().height(ThumbH).noRippleClick(onClick)
            .padding(start = 12.dp, end = 21.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(ThumbW).height(ThumbH).clip(RoundedCornerShape(4.dp)),
        ) {
            Poster(group.art, Modifier.fillMaxSize(), 4.dp)
            if (!group.isSeries && first.isCompleted()) {
                PlayOverlay(Modifier.align(Alignment.Center))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(
            Modifier.weight(1f).padding(end = 12.dp),
        ) {
            Text(
                group.title,
                color = Color.White,
                fontSize = 14.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            if (group.isSeries) {
                val count = group.items.size
                Text(
                    "$count Episode${if (count > 1) "s" else ""} | ${formatSize(totalBytes)}",
                    color = DlSecondary,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val status = groupStatus(group.items)
                if (status != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        status.first,
                        color = status.second,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            } else {
                Text(
                    formatSize(totalBytes),
                    color = DlSecondary,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                val status = entryStatus(first)
                if (status != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        status.first,
                        color = status.second,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            when {
                editing -> DlCheckbox(checked)
                group.isSeries -> DlChevronRight()
                else -> DownloadStateIcon(first)
            }
        }
    }
}

@Composable
private fun EpisodeDownloadRow(
    entry: DlEntry,
    editing: Boolean,
    checked: Boolean,
    onClick: () -> Unit,
) {
    val pct = entry.percent()
    Row(
        Modifier.fillMaxWidth().height(ThumbH).noRippleClick(onClick)
            .padding(start = 12.dp, end = 21.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(ThumbW).height(ThumbH).clip(RoundedCornerShape(4.dp)),
        ) {
            val art = entry.meta.still.ifBlank {
                entry.meta.backdrop.ifBlank { entry.meta.poster }
            }
            Poster(art, Modifier.fillMaxSize(), 4.dp)
            if (entry.isCompleted()) {
                PlayOverlay(Modifier.align(Alignment.Center))
            } else if (pct > 0) {
                EpisodeProgressBar(pct, Modifier.align(Alignment.BottomCenter))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(
            Modifier.weight(1f).padding(end = 12.dp),
        ) {
            val epNum = episodeNumberOf(entry.meta)
            val label = if (epNum != null) "$epNum. ${episodeTitleOf(entry.meta)}" else episodeTitleOf(entry.meta)
            Text(
                label,
                color = Color.White,
                fontSize = 14.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            if (editing) DlCheckbox(checked) else DownloadStateIcon(entry)
        }
    }
}

@Composable
private fun SeasonHeading(title: String, season: Int) {
    Box(
        Modifier.fillMaxWidth().height(32.dp).padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            if (season > 0) "$title $season" else title,
            color = Color.White,
            fontSize = 18.5.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun entryStatus(entry: DlEntry): Pair<String, Color>? = when {
    entry.isActive() -> "Downloading…" to Color.White
    entry.isPaused() -> "Paused" to Color.White
    entry.isFailed() -> "Download failed" to DlAmber
    else -> null
}

private fun groupStatus(items: List<DlEntry>): Pair<String, Color>? {
    val active = items.count { it.isActive() }
    val paused = items.count { it.isPaused() }
    val failed = items.count { it.isFailed() }
    return when {
        active > 0 -> "Downloading…" to Color.White
        paused > 0 -> "$paused Paused" to Color.White
        failed > 0 -> "Download failed" to DlAmber
        else -> null
    }
}

@Composable
private fun DownloadStateIcon(entry: DlEntry) {
    val pct = entry.percent()
    val active = entry.isActive()
    NetflixDownloadStatusIcon(
        completed = entry.isCompleted(),
        paused = entry.isPaused(),
        queued = active && pct <= 0,
        failed = entry.isFailed(),
        box = 24.dp,
        percent = pct,
    )
}

@Composable
private fun PlayOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier.size(38.dp).clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.38f))
            .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            NfIcons.NfPlaySmall, "Play", tint = Color.White,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Red progress fill + 2.5 dp gap + translucent grey remainder, 4 dp tall. */
@Composable
private fun EpisodeProgressBar(percent: Int, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(4.dp)) {
        val fraction = percent.coerceIn(0, 100) / 100f
        val w = size.width
        val redW = w * fraction
        if (redW > 0f) {
            drawRect(DlRed, Offset(0f, 0f), Size(redW, size.height))
        }
        val gap = 2.6.dp.toPx()
        val trackStart = (redW + gap).coerceAtMost(w)
        if (trackStart < w) {
            drawRect(Color.White.copy(alpha = 0.42f), Offset(trackStart, 0f), Size(w - trackStart, size.height))
        }
    }
}

@Composable
private fun SmartSectionHeading() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DlSmartDownloadsIcon()
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                "SMART DOWNLOADS",
                color = DlSmallCaps,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "Downloads for You",
                color = Color.White,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun DownloadsForYouBox() {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 11.dp).height(101.dp)
            .drawBehind {
                val stroke = 1.2.dp.toPx()
                drawRoundRect(
                    color = DlDashed,
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(8.dp.toPx()),
                    style = Stroke(
                        width = stroke,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(4.2.dp.toPx(), 3.dp.toPx()), 0f,
                        ),
                    ),
                )
            }
            .padding(start = 21.dp, end = 21.dp, top = 19.dp, bottom = 12.dp),
    ) {
        Text(
            "This is where you'll see the shows and movies we download for you. Check back later to see what we've found.",
            color = DlSecondary,
            fontSize = 13.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ActionPill(label: String, onClick: () -> Unit) {
    Box(
        Modifier.height(40.dp).clip(RoundedCornerShape(4.dp)).background(DlButtonBg)
            .noRippleClick(onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = Color.White,
            fontSize = 16.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Traced icons (Canvas, 24 dp grid) — measured off the real downloads page.

@Composable
private fun DlGearIcon(modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val u = size.minDimension / 24f
        val cx = size.width / 2f
        val cy = size.height / 2f
        fun pt(deg: Float, r: Float): Offset {
            val a = Math.toRadians(deg.toDouble())
            return Offset(cx + cos(a).toFloat() * r, cy + sin(a).toFloat() * r)
        }
        val path = Path()
        for (i in 0 until 8) {
            val base = i * 45f - 90f
            val p1 = pt(base - 20f, 8.7f * u)
            val p2 = pt(base - 13f, 8.7f * u)
            val p3 = pt(base - 9.5f, 10.9f * u)
            val p4 = pt(base + 9.5f, 10.9f * u)
            val p5 = pt(base + 13f, 8.7f * u)
            val p6 = pt(base + 20f, 8.7f * u)
            if (i == 0) path.moveTo(p1.x, p1.y) else path.lineTo(p1.x, p1.y)
            path.lineTo(p2.x, p2.y)
            path.lineTo(p3.x, p3.y)
            path.lineTo(p4.x, p4.y)
            path.lineTo(p5.x, p5.y)
            path.lineTo(p6.x, p6.y)
        }
        path.close()
        drawPath(
            path, Color.White,
            style = Stroke(width = 2.0f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(
            color = Color.White, radius = 3.4f * u,
            center = Offset(cx, cy),
            style = Stroke(width = 2.0f * u),
        )
    }
}

/**
 * Real Netflix download-page pencil, traced pixel-for-pixel from the phone
 * frame and drawn upright in a 32 x 81 unit space, then rotated 45 degrees:
 * rounded-top outline with pointed tip, hollow eraser slot, full-width
 * separator band, hollow two-slot body with the 2 dp centre bar, and the
 * domed solid tip. Sits in the standard 24 dp box (72 px @ 3x, so 1 unit is
 * exactly one phone pixel).
 */
@Composable
private fun DlPencilIcon(modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val k = size.minDimension / 72f

        fun roundedRect(l: Float, t: Float, r: Float, b: Float, rad: Float): Path {
            val p = Path()
            p.moveTo(l + rad, t)
            p.lineTo(r - rad, t)
            p.quadraticBezierTo(r, t, r, t + rad)
            p.lineTo(r, b - rad)
            p.quadraticBezierTo(r, b, r - rad, b)
            p.lineTo(l + rad, b)
            p.quadraticBezierTo(l, b, l, b - rad)
            p.lineTo(l, t + rad)
            p.quadraticBezierTo(l, t, l + rad, t)
            p.close()
            return p
        }

        // Outer silhouette (white body + solid tip) with eraser slot and body
        // hollow punched out through the even-odd fill rule.
        val shell = Path().apply {
            fillType = PathFillType.EvenOdd
            // outer contour, width 32 (x 0..32), top y=0 -> rounded point y=81.2
            moveTo(10f, 0f)
            lineTo(22f, 0f)
            cubicTo(27.5f, 0f, 32f, 4.5f, 32f, 10f)
            lineTo(32f, 66.5f)
            lineTo(19.4f, 79.2f)
            quadraticBezierTo(18.2f, 80.5f, 16f, 81.0f)
            quadraticBezierTo(13.8f, 80.5f, 12.6f, 79.2f)
            lineTo(0f, 66.5f)
            lineTo(0f, 10f)
            cubicTo(0f, 4.5f, 4.5f, 0f, 10f, 0f)
            close()
            // eraser slot (hollow)
            addPath(roundedRect(6.4f, 6.4f, 25.6f, 12.8f, 3.2f))
            // body hollow: two slots + gap under the centre bar; the curved
            // bottom edge leaves the domed solid tip in the middle
            moveTo(6.4f, 19.0f)
            lineTo(25.6f, 19.0f)
            lineTo(25.6f, 65.0f)
            lineTo(24.0f, 67.2f)
            lineTo(22.0f, 69.2f)
            quadraticBezierTo(21.2f, 70.2f, 19.6f, 70.2f)
            cubicTo(18.6f, 69.4f, 17.4f, 68.85f, 16f, 68.85f)
            cubicTo(14.6f, 68.85f, 13.4f, 69.4f, 12.4f, 70.2f)
            quadraticBezierTo(10.8f, 70.2f, 10.0f, 69.2f)
            lineTo(8.0f, 67.2f)
            lineTo(6.4f, 65.0f)
            close()
        }
        // Centre bar inside the hollow (white): 6.2 wide, round bottom at y 63.2.
        val centreBar = Path().apply {
            moveTo(12.9f, 18.8f)
            lineTo(19.1f, 18.8f)
            lineTo(19.1f, 59.8f)
            quadraticBezierTo(19.1f, 63.0f, 16f, 63.0f)
            quadraticBezierTo(12.9f, 63.0f, 12.9f, 59.8f)
            close()
        }

        withTransform({
            translate(size.width / 2f, size.height / 2f)
            rotate(45f, pivot = Offset.Zero)
            scale(k, k, pivot = Offset.Zero)
            translate(-16f, -40.5f)
        }) {
            drawPath(shell, Color.White)
            drawPath(centreBar, Color.White)
        }
    }
}

/**
 * Real Netflix cast mark from the downloads header, traced from the phone
 * frame: 20 x 16 dp screen outline inside the 24 dp box (open lower-left),
 * 2 dp stroke, with the corner dot and two quarter-ring waves measured at
 * radii 2.7 / 5.8 / 9.7 dp around the screen's lower-left corner.
 */
@Composable
private fun DlCastIcon(modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val u = size.minDimension / 24f
        fun ox(x: Float) = x * u
        fun oy(y: Float) = y * u

        // Screen outline: outer bounds x 2..22, y 4..20, r_out 2.17, 2 dp stroke
        // => centreline x 3..21, y 5..19, r 1.17; open from left edge y 7 to
        // bottom edge x 15 (flat butt caps, as measured).
        val r = 0.95f
        val screen = Path().apply {
            moveTo(ox(3f), oy(7f))
            lineTo(ox(3f), oy(5f + r))
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(ox(3f), oy(5f), ox(3f + 2 * r), oy(5f + 2 * r)),
                startAngleDegrees = 180f, sweepAngleDegrees = 90f, forceMoveTo = false,
            )
            lineTo(ox(21f - r), oy(5f))
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(ox(21f - 2 * r), oy(5f), ox(21f), oy(5f + 2 * r)),
                startAngleDegrees = 270f, sweepAngleDegrees = 90f, forceMoveTo = false,
            )
            lineTo(ox(21f), oy(19f - r))
            arcTo(
                rect = androidx.compose.ui.geometry.Rect(ox(21f - 2 * r), oy(19f - 2 * r), ox(21f), oy(19f)),
                startAngleDegrees = 0f, sweepAngleDegrees = 90f, forceMoveTo = false,
            )
            lineTo(ox(15f), oy(19f))
        }
        drawPath(
            screen, Color.White,
            style = Stroke(width = 2.0f * u, cap = StrokeCap.Butt, join = StrokeJoin.Round),
        )

        val cx = ox(2.0f)
        val cy = oy(20.0f)
        // origin dot (quarter disc, 3.0 dp)
        val dot = 3.0f
        drawArc(
            color = Color.White,
            startAngle = -90f, sweepAngle = 90f, useCenter = true,
            topLeft = Offset(cx - dot * u, cy - dot * u),
            size = Size(dot * 2 * u, dot * 2 * u),
        )
        // inner wave ring: centreline 6.02 dp, 2.05 dp stroke
        val r1 = 6.02f
        drawArc(
            color = Color.White,
            startAngle = -90f, sweepAngle = 90f, useCenter = false,
            topLeft = Offset(cx - r1 * u, cy - r1 * u),
            size = Size(r1 * 2 * u, r1 * 2 * u),
            style = Stroke(width = 2.05f * u, cap = StrokeCap.Butt),
        )
        // outer wave ring: centreline 9.95 dp, 2.05 dp stroke
        val r2 = 9.95f
        drawArc(
            color = Color.White,
            startAngle = -90f, sweepAngle = 90f, useCenter = false,
            topLeft = Offset(cx - r2 * u, cy - r2 * u),
            size = Size(r2 * 2 * u, r2 * 2 * u),
            style = Stroke(width = 2.05f * u, cap = StrokeCap.Butt),
        )
    }
}

@Composable
private fun DlSmartDownloadsIcon(modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val u = size.minDimension / 24f
        for (i in 0 until 3) {
            val top = (2.5f + i * 5.0f) * u
            val chevron = Path().apply {
                moveTo(6.1f * u, top)
                lineTo(12f * u, top + 3.0f * u)
                lineTo(17.9f * u, top)
            }
            drawPath(
                chevron, Color.White,
                style = Stroke(width = 2.2f * u, cap = StrokeCap.Butt, join = StrokeJoin.Miter),
            )
        }
        val underline = Path().apply {
            moveTo(1.0f * u, 20.3f * u)
            quadraticBezierTo(12f * u, 22.4f * u, 23.0f * u, 20.3f * u)
        }
        drawPath(
            underline, Color.White,
            style = Stroke(width = 2.4f * u, cap = StrokeCap.Butt),
        )
    }
}

@Composable
private fun DlXIcon(modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val u = size.minDimension / 24f
        drawLine(Color.White, Offset(4.0f * u, 4.0f * u), Offset(20.0f * u, 20.0f * u), 2.4f * u, StrokeCap.Round)
        drawLine(Color.White, Offset(20.0f * u, 4.0f * u), Offset(4.0f * u, 20.0f * u), 2.4f * u, StrokeCap.Round)
    }
}

@Composable
private fun DlTrashIcon(modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val u = size.minDimension / 24f
        // handle
        val handle = Path().apply {
            moveTo(9.0f * u, 4.6f * u)
            lineTo(9.0f * u, 2.0f * u)
            quadraticBezierTo(9.0f * u, 1.0f * u, 10.0f * u, 1.0f * u)
            lineTo(14.0f * u, 1.0f * u)
            quadraticBezierTo(15.0f * u, 1.0f * u, 15.0f * u, 2.0f * u)
            lineTo(15.0f * u, 4.6f * u)
        }
        drawPath(handle, Color.White, style = Stroke(2.0f * u, cap = StrokeCap.Butt, join = StrokeJoin.Round))
        // curved lid
        val lid = Path().apply {
            moveTo(2.8f * u, 4.8f * u)
            quadraticBezierTo(12f * u, 6.2f * u, 21.2f * u, 4.8f * u)
        }
        drawPath(lid, Color.White, style = Stroke(2.1f * u, cap = StrokeCap.Round))
        // body
        val body = Path().apply {
            moveTo(4.8f * u, 7.6f * u)
            lineTo(5.5f * u, 21.4f * u)
            quadraticBezierTo(5.6f * u, 23.0f * u, 7.2f * u, 23.0f * u)
            lineTo(16.8f * u, 23.0f * u)
            quadraticBezierTo(18.4f * u, 23.0f * u, 18.5f * u, 21.4f * u)
            lineTo(19.2f * u, 7.6f * u)
        }
        drawPath(body, Color.White, style = Stroke(2.1f * u, cap = StrokeCap.Butt, join = StrokeJoin.Round))
        // inner ribs
        drawLine(Color.White, Offset(9.3f * u, 10.6f * u), Offset(9.3f * u, 18.2f * u), 2.0f * u, StrokeCap.Butt)
        drawLine(Color.White, Offset(14.7f * u, 10.6f * u), Offset(14.7f * u, 18.2f * u), 2.0f * u, StrokeCap.Butt)
    }
}

@Composable
private fun DlChevronRight(modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val u = size.minDimension / 24f
        val p = Path().apply {
            moveTo(6.4f * u, 4.3f * u)
            lineTo(13.8f * u, 12f * u)
            lineTo(6.4f * u, 19.7f * u)
        }
        drawPath(
            p, Color.White,
            style = Stroke(width = 2.1f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun DlCheckbox(checked: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val u = size.minDimension / 24f
        if (checked) {
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(2.0f * u, 2.0f * u),
                size = Size(20.0f * u, 20.0f * u),
                cornerRadius = CornerRadius(2.6f * u),
            )
            val check = Path().apply {
                moveTo(6.2f * u, 12.2f * u)
                lineTo(9.6f * u, 15.6f * u)
                lineTo(16.9f * u, 7.9f * u)
            }
            drawPath(
                check, Color(0xFF0A0A0A),
                style = Stroke(width = 2.5f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        } else {
            drawRoundRect(
                color = DlCheckGrey,
                topLeft = Offset(3.1f * u, 3.1f * u),
                size = Size(17.8f * u, 17.8f * u),
                cornerRadius = CornerRadius(2.2f * u),
                style = Stroke(width = 2.2f * u),
            )
        }
    }
}
