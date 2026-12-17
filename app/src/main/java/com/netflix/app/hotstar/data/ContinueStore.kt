package com.netflix.app.hotstar.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

/**
 * One in-progress title: the post id, the play id to resume, how far in and
 * where it was left. Season/episode are 0 for a movie.
 */
data class ContinueEntry(
    val itemId: String,
    val title: String,
    val playId: String,
    val season: Int,
    val episode: Int,
    val date: String,
    val position: Float,
    val duration: Float,
    val updatedAt: Long,
) {
    val fraction: Float get() = if (duration > 0f) (position / duration).coerceIn(0f, 1f) else 0f
}

/**
 * Continue Watching, partitioned by the profile selected at the gate — the same
 * per-profile model Prime uses. Each profile keeps its own list (keyed by the
 * profile id), persisted separately under `entries_<profileId>`.
 */
object ContinueStore {
    private const val PREFS = "hotstar_continue"
    private const val LEGACY_KEY = "entries"
    private const val MAX = 20

    private var appContext: Context? = null
    private val lists = HashMap<String, MutableList<ContinueEntry>>()
    private val loaded = HashSet<String>()

    /** Profile selected at the gate; "guest" keeps the store usable without one. */
    val profileId: String
        get() = com.netflix.app.data.AppState.profile.value?.id ?: "guest"

    /** Saved rows for the active profile (observable). */
    val entries: MutableList<ContinueEntry>
        get() {
            val id = profileId
            val list = lists[id] ?: mutableStateListOf<ContinueEntry>().also { lists[id] = it }
            ensureLoaded(id)
            return list
        }

    fun init(context: Context) {
        appContext = context.applicationContext
        migrateLegacy()
        ensureLoaded(profileId)
    }

    private fun key(id: String) = "entries_$id"

    /** The old single-list store belongs to the account's first profile. */
    private fun migrateLegacy() {
        val prefs = appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE) ?: return
        val legacy = prefs.getString(LEGACY_KEY, null) ?: return
        val owner = com.netflix.app.data.Repository.profiles.firstOrNull()?.id
            ?: com.netflix.app.data.AppState.profile.value?.id ?: "guest"
        if (prefs.getString(key(owner), null) == null) {
            prefs.edit().putString(key(owner), legacy).apply()
        }
        prefs.edit().remove(LEGACY_KEY).apply()
    }

    /** Where to pick up a title, in seconds (0 when it has no saved row). */
    fun resumeFor(playId: String): Float = entries.firstOrNull { it.playId == playId }?.position ?: 0f

    fun record(
        itemId: String,
        title: String,
        playId: String,
        season: Int,
        episode: Int,
        date: String,
        position: Float,
        duration: Float,
    ) {
        if (itemId.isBlank() || playId.isBlank() || duration <= 0f || position < 2f) return
        val id = profileId
        val list = entries
        // Finished inside the last 20 s (or 97%): it's done, drop the row.
        if (position >= duration - 20f || position / duration >= 0.97f) {
            if (list.removeAll { it.itemId == itemId }) persist(id)
            return
        }
        val entry = ContinueEntry(
            itemId = itemId,
            title = title,
            playId = playId,
            season = season,
            episode = episode,
            date = date,
            position = position,
            duration = duration,
            updatedAt = System.currentTimeMillis(),
        )
        list.removeAll { it.itemId == itemId }
        list.add(0, entry)
        while (list.size > MAX) list.removeAt(list.size - 1)
        persist(id)
    }

    fun remove(itemId: String) {
        val id = profileId
        if (entries.removeAll { it.itemId == itemId }) persist(id)
    }

    private fun ensureLoaded(id: String) {
        // Not initialised yet (first composition runs before init): don't mark
        // the profile loaded, or the persisted rows would never be read.
        val ctx = appContext ?: return
        if (!loaded.add(id)) return
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key(id), null) ?: return
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return
        val list = lists[id] ?: mutableStateListOf<ContinueEntry>().also { lists[id] = it }
        list.clear()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val itemId = o.optString("itemId")
            val playId = o.optString("playId")
            if (itemId.isBlank() || playId.isBlank()) continue
            list += ContinueEntry(
                itemId = itemId,
                title = o.optString("title"),
                playId = playId,
                season = o.optInt("season", 0),
                episode = o.optInt("episode", 0),
                date = o.optString("date"),
                position = o.optDouble("position", 0.0).toFloat(),
                duration = o.optDouble("duration", 0.0).toFloat(),
                updatedAt = o.optLong("updatedAt", 0L),
            )
        }
    }

    private fun persist(id: String) {
        val ctx = appContext ?: return
        val arr = JSONArray()
        lists[id]?.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("itemId", e.itemId)
                    put("title", e.title)
                    put("playId", e.playId)
                    put("season", e.season)
                    put("episode", e.episode)
                    put("date", e.date)
                    put("position", e.position.toDouble())
                    put("duration", e.duration.toDouble())
                    put("updatedAt", e.updatedAt)
                },
            )
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(key(id), arr.toString()).apply()
    }
}
