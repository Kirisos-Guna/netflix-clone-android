package com.netflix.app.prime.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class DlStatus { Queued, Downloading, Paused, Done }

data class DlState(val progress: Float, val status: DlStatus, val sizeMb: Int)

/** In-memory UI state only. Nothing is persisted or sent anywhere; downloads are simulated. */
object AppState {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val jobs = mutableMapOf<String, Job>()

    val watchlist = mutableStateListOf("t2", "t13", "t19", "t4")
    val liked = mutableStateListOf<String>()

    /** Titles removed from Continue watching. */
    val hiddenContinue = mutableStateListOf<String>()
    fun hideContinue(id: String) { if (id !in hiddenContinue) hiddenContinue.add(id) }

    // Dummy profiles (no accounts, nothing stored).
    val profiles = mutableStateListOf("Guest", "Family", "Kids")
    val profile = mutableStateOf("Guest")

    /** Leagues and teams picked on the Favorites tab. */
    val leagues = mutableStateListOf<String>()

    /** Settings choices: label -> selected option. */
    val choices = mutableStateMapOf(
        "Streaming quality" to "Better",
        "Download quality" to "Good",
        "Download audio language" to "Original language only",
        "Auto Downloads" to "On",
        "Cast data usage" to "Unlimited",
        "Notifications" to "Off",
        "Autoplay" to "On",
        "Home region" to "India",
        "Languages" to "English",
        "Viewing restrictions" to "U/A 16+",
    )

    /** Settings switches. */
    val toggles = mutableStateMapOf(
        "Download on wifi only" to true,
        "Stream on wifi only" to false,
        "Notify when watching on mobile data" to true,
        "Use hardware acceleration" to true,
        "Show live scores" to true,
        "Hide spoilers" to false,
        "Require PIN for purchases" to false,
        "Personalised recommendations" to true,
        "Share usage data (demo, nothing is sent)" to false,
    )
    val disliked = mutableStateListOf<String>()

    fun toggleDislike(id: String) {
        if (id in disliked) disliked.remove(id) else { disliked.add(id); liked.remove(id) }
    }

    /** Starts every episode of a season that isn't already downloaded or downloading. */
    fun downloadSeason(id: String, season: Int, episodes: Int) {
        for (e in 1..episodes) {
            val k = epKey(id, season, e)
            if (!downloads.containsKey(k)) start(k)
        }
    }

    /** Key: title id for movies, "titleId:s:e" for episodes. */
    val downloads = mutableStateMapOf(
        "t1" to DlState(1f, DlStatus.Done, 1840),
        "t8" to DlState(1f, DlStatus.Done, 1320),
        "t0:1:1" to DlState(1f, DlStatus.Done, 410),
    )

    fun epKey(id: String, s: Int, e: Int) = "$id:$s:$e"

    /** Extra audio track chosen in the download sheet, keyed like [downloads]. */
    val downloadAudio = mutableStateMapOf<String, String>()

    /** Starts a download with the chosen extra track (null = primary only). */
    fun beginDownload(key: String, extraLanguage: String?) {
        if (extraLanguage.isNullOrBlank()) downloadAudio.remove(key) else downloadAudio[key] = extraLanguage
        onDownloadTap(key)
    }

    fun toggleWatchlist(id: String) {
        if (id in watchlist) watchlist.remove(id) else watchlist.add(0, id)
    }

    fun toggleLike(id: String) {
        if (id in liked) liked.remove(id) else { liked.add(id); disliked.remove(id) }
    }

    /** Tap behaviour of a download button: start -> pause -> resume. Done is handled by the caller. */
    fun onDownloadTap(key: String) {
        val d = downloads[key]
        when (d?.status) {
            null -> start(key)
            DlStatus.Queued, DlStatus.Downloading -> pause(key)
            DlStatus.Paused -> resume(key)
            DlStatus.Done -> Unit
        }
    }

    private fun start(key: String) {
        val size = 300 + (key.hashCode() and 0x7fffffff) % 1500
        downloads[key] = DlState(0f, DlStatus.Queued, size)
        run(key, queueDelay = 900)
    }

    fun pause(key: String) {
        jobs.remove(key)?.cancel()
        downloads[key]?.let { downloads[key] = it.copy(status = DlStatus.Paused) }
    }

    fun resume(key: String) {
        downloads[key]?.let { downloads[key] = it.copy(status = DlStatus.Queued) }
        run(key, queueDelay = 500)
    }

    fun delete(key: String) {
        jobs.remove(key)?.cancel()
        downloads.remove(key)
    }

    private fun run(key: String, queueDelay: Long) {
        jobs[key]?.cancel()
        jobs[key] = scope.launch {
            delay(queueDelay)
            var d = downloads[key] ?: return@launch
            d = d.copy(status = DlStatus.Downloading)
            downloads[key] = d
            while (d.progress < 1f) {
                delay(100)
                d = d.copy(progress = (d.progress + 0.012f).coerceAtMost(1f))
                downloads[key] = d
            }
            downloads[key] = d.copy(status = DlStatus.Done)
            jobs.remove(key)
        }
    }
}
