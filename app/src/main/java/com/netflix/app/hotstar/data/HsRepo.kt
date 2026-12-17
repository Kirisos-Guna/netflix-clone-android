package com.netflix.app.hotstar.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/** A card on the Hotstar side: id, display name, metadata line, optional badge. */
data class HsTitle(
    val id: String,
    val title: String,
    val meta: String = "",
    val badge: String? = null,
) {
    /** Portrait card art the site's webview loads (`/hs/v/{id}.jpg`). */
    fun poster() = HsSite.card(id)

    /** The title's hero art from the site's webview modal (`/hs/h/1080/{id}.jpg`). */
    fun wide() = HsSite.hero(id)

    /** The site's 16:9 landscape card art (`/hs/h/700/{id}.jpg`) for continue cards. */
    fun hover() = HsSite.hover(id)
}

data class HsRow(val title: String, val items: List<HsTitle>)

data class HsSeason(
    val id: String,
    val label: String,
    val number: Int,
    val selected: Boolean,
)

data class HsEpisode(
    val id: String,
    val season: Int,
    val number: Int,
    val title: String,
    val date: String,
    val minutes: String,
) {
    val meta: String
        get() = "S$season E$number" + (if (date.isNotBlank()) " · $date" else "") +
            (if (minutes.isNotBlank()) " · $minutes" else "")
}

data class HsShow(
    val id: String,
    val title: String,
    val year: Int,
    val runtime: String,
    val isSeries: Boolean,
    val ua: String,
    val hd: String,
    val desc: String,
    val genres: List<String>,
    val cast: List<String>,
    val director: String,
    val seasons: List<HsSeason>,
    val episodes: List<HsEpisode>,
    val suggest: List<String>,
    val languages: List<String>,
) {
    fun toItem(badge: String? = null): HsTitle {
        val meta = buildList {
            if (year > 0) add(year.toString())
            genres.take(3).forEach(::add)
        }.joinToString(" · ")
        return HsTitle(id, title, meta, badge)
    }
}

/**
 * Hotstar catalogue read from the site itself ([HsSite]): home rows from the
 * site HTML, details from post.php, episodes from episodes.php and playback
 * from the site player URL minted by play.php.
 */
object HsRepo {

    val loading = mutableStateOf(false)
    val error = mutableStateOf<String?>(null)

    val hero = mutableStateListOf<HsTitle>()
    val rows = mutableStateListOf<HsRow>()
    val topSearches = mutableStateListOf<HsTitle>()

    // ------------------------------------------------- per-profile watchlist
    // Keyed by the profile selected at the gate and persisted per profile
    // (`w_<profileId>`), the same partition Prime's watchlist uses.
    private var prefs: android.content.SharedPreferences? = null
    private val watchlists = HashMap<String, MutableList<String>>()
    private val watchLoaded = HashSet<String>()

    fun init(context: android.content.Context) {
        prefs = context.applicationContext
            .getSharedPreferences("hotstar_watchlist", android.content.Context.MODE_PRIVATE)
    }

    private val profileId: String
        get() = com.netflix.app.data.AppState.profile.value?.id ?: "guest"

    val watchlist: MutableList<String>
        get() {
            val id = profileId
            val list = watchlists[id] ?: mutableStateListOf<String>().also { watchlists[id] = it }
            ensureWatchLoaded(id)
            return list
        }

    fun watchlisted(id: String): Boolean = watchlist.contains(id)

    fun toggleWatchlist(id: String) {
        val list = watchlist
        if (!list.remove(id)) list.add(0, id)
        val arr = org.json.JSONArray()
        list.forEach { arr.put(it) }
        prefs?.edit()?.putString("w_$profileId", arr.toString())?.apply()
    }

    private fun ensureWatchLoaded(id: String) {
        val p = prefs ?: return
        if (!watchLoaded.add(id)) return
        val raw = p.getString("w_$id", null) ?: return
        val arr = runCatching { org.json.JSONArray(raw) }.getOrNull() ?: return
        val list = watchlists[id] ?: mutableStateListOf<String>().also { watchlists[id] = it }
        list.clear()
        for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let { list.add(it) }
    }

    private val cache = ConcurrentHashMap<String, HsShow>()
    private var loaded = false

    fun cached(id: String): HsShow? = cache[id]

    suspend fun load(force: Boolean = false) {
        if (loading.value || (loaded && !force)) return
        loading.value = true
        error.value = null
        try {
            val home = HsSite.home()
            if (home.rails.isEmpty() && home.slides.isEmpty()) {
                throw HsSite.SiteException("No Hotstar rows on the site home")
            }
            hero.clear()
            hero.addAll(home.slides.take(6).map { s ->
                HsTitle(s.id, s.title, s.meta, s.badge.takeIf { it.isNotBlank() })
            })
            rows.clear()
            home.rails.forEach { rail ->
                val items = rail.ids.distinct().map { id -> HsTitle(id, "") }
                if (items.isNotEmpty()) rows += HsRow(rail.title, items)
            }
            topSearches.clear()
            val gridIds = home.rails.drop(1).flatMap { it.ids }.distinct().take(24)
            topSearches.addAll((home.slides.map { it.id } + gridIds).distinct().take(12).map { id ->
                val slide = home.slides.firstOrNull { it.id == id }
                HsTitle(id, slide?.title.orEmpty(), slide?.meta.orEmpty())
            })
            loaded = true
        } catch (e: Exception) {
            error.value = e.message ?: "Couldn't load Hotstar"
        } finally {
            loading.value = false
        }
    }

    suspend fun search(query: String): List<HsTitle> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        runCatching { HsSite.search(query) }.getOrDefault(emptyList())
            .map { HsTitle(it.id, it.title) }
    }

    /** Full detail: metadata plus the selected season's episodes. */
    suspend fun detail(id: String, force: Boolean = false): HsShow? = withContext(Dispatchers.IO) {
        val known = cache[id]
        if (known != null && !force && known.title.isNotBlank()) return@withContext known
        val json = runCatching { HsSite.post(id) }.getOrNull() ?: return@withContext known
        val show = toShow(id, json)
        cache[id] = show
        show
    }

    suspend fun seasonEpisodes(seriesId: String, seasonId: String): List<HsEpisode> =
        withContext(Dispatchers.IO) {
            runCatching { HsSite.episodes(seriesId, seasonId) }.getOrDefault(emptyList())
                .mapNotNull { toEpisode(it) }
        }

    suspend fun playerUrl(playId: String): String? = withContext(Dispatchers.IO) {
        runCatching { HsSite.playerUrl(playId) }.getOrNull()
    }

    // ---------------------------------------------------------------- mapping

    private fun toShow(id: String, json: JSONObject): HsShow {
        val seasons = ArrayList<HsSeason>()
        json.optJSONArray("season")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val sid = o.optString("id")
                if (sid.isBlank()) continue
                val num = o.optString("s").filter { it.isDigit() }.toIntOrNull() ?: (i + 1)
                val selected = o.optString("sele").contains("selected", true)
                seasons += HsSeason(sid, "Season $num", num, selected)
            }
        }
        val episodes = ArrayList<HsEpisode>()
        json.optJSONArray("episodes")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { toEpisode(it) }?.let(episodes::add)
            }
        }
        // The site flags every season with `sele: " selected"`; post.php's
        // episodes array is the real selected season (its `s` field, e.g. S20),
        // so mark that one and clear the rest.
        val epSeason = episodes.firstOrNull()?.season
        val fixedSeasons = if (epSeason != null && seasons.any { it.number == epSeason }) {
            seasons.map { it.copy(selected = it.number == epSeason) }
        } else {
            if (seasons.isNotEmpty() && seasons.none { it.selected }) {
                seasons[0] = seasons[0].copy(selected = true)
            }
            seasons
        }
        val suggest = ArrayList<String>()
        json.optJSONArray("suggest")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.optString("id")?.takeIf { it.isNotBlank() }?.let(suggest::add)
            }
        }
        // Every language the site lists for the title (`lang: [{l, s}]`), in
        // site order; the placeholder "Unknown"/und entry is not a real audio
        // language and is dropped.
        val langs = ArrayList<String>()
        json.optJSONArray("lang")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("l").trim()
                val code = o.optString("s").trim()
                if (name.isBlank() || name.equals("Unknown", true) || code.equals("und", true)) continue
                if (langs.none { it.equals(name, true) }) langs.add(name)
            }
        }
        val genresRaw = json.optString("hs_genre").ifBlank { json.optString("genre") }
        val genres = genresRaw.split(',').map { it.trim() }.filter { it.isNotBlank() }.take(6)
        val cast = json.optString("cast").ifBlank { json.optString("short_cast") }
            .split(',').map { it.trim() }.filter { it.isNotBlank() }.take(8)

        return HsShow(
            id = id,
            title = json.optString("title"),
            year = json.optString("year").filter { it.isDigit() }.toIntOrNull() ?: 0,
            runtime = json.optString("runtime"),
            isSeries = json.optString("type") != "m",
            ua = json.optString("ua"),
            hd = json.optString("hdsd"),
            desc = json.optString("desc"),
            genres = genres,
            cast = cast,
            director = json.optString("director"),
            seasons = fixedSeasons,
            episodes = episodes,
            suggest = suggest,
            languages = langs,
        )
    }

    private fun toEpisode(o: JSONObject): HsEpisode? {
        val id = o.optString("id")
        if (id.isBlank()) return null
        val number = o.optString("ep").filter { it.isDigit() }.toIntOrNull()
            ?: o.optString("ep").removePrefix("E").toIntOrNull() ?: 1
        val season = o.optString("s").filter { it.isDigit() }.toIntOrNull()
            ?: o.optString("s").removePrefix("S").toIntOrNull() ?: 1
        return HsEpisode(
            id = id,
            season = season,
            number = number,
            title = o.optString("t").ifBlank { "Episode $number" },
            date = o.optString("date"),
            minutes = o.optString("time"),
        )
    }
}
