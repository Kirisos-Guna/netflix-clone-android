package com.netflix.app.data

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.netflix.app.util.runCatchingCancellable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/**
 * NetMirror-backed catalog. There is no local/offline catalog anymore: every
 * row, poster, title, season and episode in this object came from the live
 * NetMirror mobile API (see [NetMirrorApi]) and every play action resolves to
 * a real HLS stream through player.php.
 */
object Repository {

    /** Empty on a fresh install: the operator creates the first profile. */
    val profiles = mutableStateListOf<Profile>()

    /** Profiles the previous build shipped with, used when upgrading an install. */
    private fun legacyProfiles() = listOf(
        Profile("p1", "Guna", Color(0xFF2B7BF5), 0),
        Profile("p2", "Priya", Color(0xFFE5B80B), 1),
        Profile("p3", "Arun", Color(0xFFD32F2F), 2),
        Profile("p4", "Kids", Color(0xFF7E57C2), 3, isKids = true),
    )

    fun loadProfiles() {
        loadNames()
        val raw = AppStore.profilesJson()
        if (raw == null) {
            // Fresh install: no profiles until the operator creates one. An upgraded
            // install keeps the profiles it was using, now written to disk.
            if (AppStore.hasState()) {
                profiles.clear()
                profiles.addAll(legacyProfiles())
                persistProfiles()
            }
            return
        }
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return
        val parsed = ArrayList<Profile>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val name = o.optString("name")
            if (id.isBlank() || name.isBlank()) continue
            parsed += Profile(
                id = id,
                name = name,
                color = Color(o.optInt("color", 0xFF2B7BF5.toInt())),
                face = o.optInt("face", 0).coerceIn(0, 3),
                isKids = o.optBoolean("kids", false),
                avatarUrl = o.optString("avatar"),
                autoplayNext = o.optBoolean("autoplayNext", true),
                autoplayPreviews = o.optBoolean("autoplayPreviews", true),
                pin = o.optString("pin"),
            )
        }
        if (parsed.isNotEmpty()) {
            profiles.clear()
            profiles.addAll(parsed)
        }
    }

    fun upsertProfile(profile: Profile) {
        val index = profiles.indexOfFirst { it.id == profile.id }
        if (index >= 0) profiles[index] = profile else profiles.add(profile)
        persistProfiles()
    }

    /** Removes a profile and its library. Refuses to remove the final profile. */
    fun deleteProfile(id: String): Boolean {
        if (profiles.size <= 1) return false
        val index = profiles.indexOfFirst { it.id == id }
        if (index < 0) return false
        profiles.removeAt(index)
        AppStore.clear(id)
        persistProfiles()
        return true
    }

    fun newProfileId(): String = "p" + System.currentTimeMillis()

    private fun persistProfiles() {
        val arr = JSONArray()
        profiles.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("color", p.color.toArgb())
                    put("face", p.face)
                    put("kids", p.isKids)
                    put("avatar", p.avatarUrl)
                    put("autoplayNext", p.autoplayNext)
                    put("autoplayPreviews", p.autoplayPreviews)
                    put("pin", p.pin)
                },
            )
        }
        AppStore.setProfilesJson(arr.toString())
    }

    private val cache = mutableStateMapOf<String, Title>()
    private val origins = mutableStateMapOf<String, String>()
    private val detailed = mutableSetOf<String>()
    private val rowMap = LinkedHashMap<String, Row>()
    private val loadMutex = Mutex()

    /**
     * Post id → title name, persisted. The home feed only carries ids, so this
     * is what lets a rail paint real names on the first frame instead of a
     * placeholder that has to be corrected after the detail calls come back.
     */
    private val names = LinkedHashMap<String, String>()
    private val namesScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Rows currently rendered by Home / New & Hot. */
    val rows = mutableStateListOf<Row>()

    val loading = mutableStateOf(false)
    val error = mutableStateOf<String?>(null)
    val loaded = mutableStateOf(false)

    /** Everything currently known, for search suggestions and browse pages. */
    val catalog: List<Title>
        get() = rows.flatMap { it.items }.distinctBy { it.id }

    val genres: List<String>
        get() = catalog.flatMap { it.genres }.distinct().sorted()

    fun byId(id: String): Title? = cache[id]

    /** True while the rows on screen are the website's own home rows. */
    @Volatile
    var fromWebHome: Boolean = false
        private set

    fun originOf(id: String): String = origins[id] ?: NetMirrorApi.DEFAULT_ORIGIN

    // ------------------------------------------------------------------ home

    suspend fun loadHome(force: Boolean = false) {
        if (!force && rows.isEmpty() && !loaded.value) restoreHomeCache()
        if (!force && (loading.value || loaded.value)) return
        // Home, New & Hot, Search and My all call this on first composition. Without
        // the lock two of them see loading=false on the same frame and fire the whole
        // feed twice, doubling the requests that NetMirror already rate-limits.
        loadMutex.withLock {
            if (!force && (loading.value || loaded.value)) return@withLock
            loadHomeLocked()
        }
    }

    private suspend fun loadHomeLocked() {
        loading.value = true
        error.value = null
        try {
            // The site's own home first: same rows, same order, same card ids.
            val web = runCatchingCancellable { NfHome.rails() }.getOrNull().orEmpty()
            if (web.isNotEmpty()) {
                fromWebHome = true
                rowMap.clear()
                rows.clear()
                rowMap["Continue Watching"] = Row("Continue Watching", emptyList(), RowStyle.CONTINUE)
                // Rank is a property of today's rail position, not of the title:
                // number every Top 10 rail 1..10 from its own order and reuse that
                // map for the TOP 10 badge on the regular rails. Keeping a stale
                // rank on the shared cache entry is what scrambled the numerals
                // (2, 7, 4, 3, 1 ...) whenever the rail order moved between loads.
                val topRails = web.filter { it.title.startsWith("Top 10", true) }
                val rankById = HashMap<String, Int>()
                topRails.forEach { rail ->
                    rail.ids.forEachIndexed { i, id -> rankById.putIfAbsent(id, i + 1) }
                }
                web.forEach { rail ->
                    val top = rail.title.startsWith("Top 10", true)
                    val items = rail.ids.mapIndexed { index, id ->
                        val known = cache[id] ?: Title(
                            id = id,
                            name = names[id].orEmpty(),
                            type = TitleType.MOVIE,
                            year = 0,
                            maturity = "",
                            synopsis = "",
                            genres = emptyList(),
                            cast = emptyList(),
                            creators = "",
                            poster = NetMirrorApi.poster(id),
                            backdrop = NetMirrorApi.backdrop(id),
                            matchPct = 90,
                        ).also { cache[id] = it; origins[id] = NetMirrorApi.DEFAULT_ORIGIN }
                        known.copy(top10Rank = if (top) index + 1 else rankById[id])
                            .also { cache[id] = it }
                    }
                    rowMap[rail.title] = Row(rail.title, items, if (top) RowStyle.TOP10 else RowStyle.POSTER)
                }
                publish()
                loaded.value = true
                saveHomeCache()
                // The ids are known now; resolve their names in the background so
                // Search / My List never have to paint a placeholder.
                val warm = rowMap["Top Searches"]?.items?.map { it.id }
                    ?.takeIf { it.isNotEmpty() } ?: rows.firstOrNull()?.items?.take(20)?.map { it.id }
                warmNames(warm.orEmpty())
                return
            }
            // No website rows means no home. The old API-built feed is gone on
            // purpose: it showed a different catalogue and different artwork.
            rowMap.clear()
            rows.clear()
            publish()
            fromWebHome = false
            loaded.value = false
            error.value = "Couldn't load the NetMirror home from the site. Check the connection and tap Retry."
            return
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            NetMirrorApi.reset()
            error.value = when ((e as? NetMirrorApi.NetException)?.code) {
                403, 429, 503 -> "NetMirror is busy right now. Wait a minute and retry."
                else -> "Check the connection and retry."
            }
        } finally {
            loading.value = false
        }
    }

    private fun publish() {
        rows.clear()
        rows.addAll(rowMap.values.filter { it.items.isNotEmpty() || it.style == RowStyle.CONTINUE })
    }

    // ------------------------------------------------------------- home cache

    private fun titleToJson(t: Title) = JSONObject().apply {
        put("id", t.id)
        put("name", t.name)
        put("type", t.type.name)
        put("year", t.year)
        put("maturity", t.maturity)
        put("synopsis", t.synopsis)
        put("genres", JSONArray(t.genres))
        put("cast", JSONArray(t.cast))
        put("creators", t.creators)
        put("poster", t.poster)
        put("backdrop", t.backdrop)
        put("durationMin", t.durationMin)
        put("defaultSeason", t.defaultSeason)
        put("matchPct", t.matchPct)
        put("isOriginal", t.isOriginal)
        put("isNew", t.isNew)
        t.top10Rank?.let { put("top10Rank", it) }
        put("tags", JSONArray(t.tags))
        put("details", JSONObject(t.details))
    }

    private fun titleFromJson(o: JSONObject): Title? {
        val id = o.optString("id")
        if (id.isBlank()) return null
        fun strings(key: String): List<String> {
            val arr = o.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                arr.optString(i).takeIf { it.isNotBlank() }
            }
        }
        fun map(key: String): Map<String, String> {
            val obj = o.optJSONObject(key) ?: return emptyMap()
            return buildMap {
                obj.keys().forEach { k ->
                    val v = obj.optString(k)
                    if (v.isNotBlank()) put(k, v)
                }
            }
        }
        return Title(
            id = id,
            name = o.optString("name").takeUnless { it == "Untitled" }.orEmpty(),
            type = runCatching { TitleType.valueOf(o.optString("type")) }
                .getOrDefault(TitleType.MOVIE),
            year = o.optInt("year", 0),
            maturity = o.optString("maturity"),
            synopsis = o.optString("synopsis"),
            genres = strings("genres"),
            cast = strings("cast"),
            creators = o.optString("creators"),
            poster = o.optString("poster"),
            backdrop = o.optString("backdrop"),
            durationMin = o.optInt("durationMin", 0),
            defaultSeason = o.optInt("defaultSeason", 1),
            matchPct = o.optInt("matchPct", 95),
            isOriginal = o.optBoolean("isOriginal", false),
            isNew = o.optBoolean("isNew", false),
            top10Rank = if (o.has("top10Rank")) o.optInt("top10Rank") else null,
            tags = strings("tags"),
            details = map("details"),
        )
    }

    private fun saveHomeCache() {
        AppStore.setHomeFromWeb(fromWebHome)
        val out = JSONArray()
        rowMap.values.forEach { row ->
            if (row.style == RowStyle.CONTINUE || row.items.isEmpty()) return@forEach
            val items = JSONArray()
            row.items.forEach { items.put(titleToJson(it)) }
            out.put(
                JSONObject().apply {
                    put("title", row.title)
                    put("style", row.style.name)
                    put("items", items)
                },
            )
        }
        AppStore.setHomeCache(out.toString())
    }

    private fun restoreHomeCache() {
        fromWebHome = AppStore.homeFromWeb()
        // A cache written by the old API feed is dropped instead of shown.
        if (!fromWebHome) {
            AppStore.setHomeCache("")
            return
        }
        val raw = AppStore.homeCache() ?: return
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return
        if (arr.length() == 0) return
        rowMap.clear()
        rows.clear()
        rowMap["Continue Watching"] = Row("Continue Watching", emptyList(), RowStyle.CONTINUE)
        val restored = ArrayList<Row>()
        for (i in 0 until arr.length()) {
            val rowJson = arr.optJSONObject(i) ?: continue
            val title = rowJson.optString("title")
            if (title.isBlank()) continue
            val style = runCatching { RowStyle.valueOf(rowJson.optString("style")) }
                .getOrDefault(RowStyle.POSTER)
            val itemArr = rowJson.optJSONArray("items") ?: continue
            val items = ArrayList<Title>(itemArr.length())
            for (j in 0 until itemArr.length()) {
                val t = titleFromJson(itemArr.optJSONObject(j) ?: continue) ?: continue
                items += t
                cache[t.id] = t
                NetMirrorApi.originOf(t.backdrop)?.let { origins[t.id] = it }
            }
            if (items.isNotEmpty()) restored += Row(title, items, style)
        }
        // Snapshots written before the rank fix (or before the rail reordered)
        // carry per-title stale numerals: renumber every Top 10 rail 1..10 from
        // its saved order, and drive the regular-rail badges from that map.
        val rankById = HashMap<String, Int>()
        restored.forEach { row ->
            if (row.style != RowStyle.TOP10) return@forEach
            row.items.forEachIndexed { idx, t -> rankById.putIfAbsent(t.id, idx + 1) }
        }
        restored.forEach { row ->
            val fixed = if (row.style == RowStyle.TOP10) {
                row.copy(items = row.items.mapIndexed { idx, t -> t.copy(top10Rank = idx + 1) })
            } else {
                row.copy(items = row.items.map { t -> t.copy(top10Rank = rankById[t.id]) })
            }
            fixed.items.forEach { cache[it.id] = it }
            rowMap[fixed.title] = fixed
        }
        publish()
    }

    private fun cacheTitle(post: NetMirrorApi.Post, rank: Int? = null): Title {
        val title = toTitle(post, rank ?: cache[post.id]?.top10Rank)
        cache[post.id] = title
        origins[post.id] = post.origin
        detailed += post.id
        return title
    }

    // ---------------------------------------------------------------- detail

    suspend fun detail(id: String): Title {
        if (id in detailed) cache[id]?.let { return it }
        val post = NetMirrorApi.post(id)
        val title = toTitle(post, cache[id]?.top10Rank)
        cache[id] = title
        origins[id] = post.origin
        detailed += id
        return title
    }

    // ------------------------------------------------------------------- names

    private fun loadNames() {
        if (names.isNotEmpty()) return
        names.putAll(AppStore.titleNames())
    }

    /** Cached name for an id, or null when it has never been resolved. */
    fun nameOf(id: String): String? =
        names[id] ?: cache[id]?.name?.takeIf { it.isNotBlank() && it != "Untitled" }

    fun knownNames(ids: List<String>): Map<String, String> =
        ids.distinct().mapNotNull { id -> nameOf(id)?.let { id to it } }.toMap()

    /** One parallel metadata burst; results are kept in memory and on disk. */
    suspend fun fetchNames(
        ids: List<String>,
        onName: ((String, String) -> Unit)? = null,
    ): Map<String, String> {
        if (ids.isEmpty()) return emptyMap()
        val got = NetMirrorApi.names(ids) { id, name ->
            names[id] = name
            cache[id] = cache[id]?.copy(name = name) ?: stubTitle(id, name)
            onName?.invoke(id, name)
            // A caller that leaves mid-batch keeps what already resolved
            // instead of paying for it again on the next visit.
            AppStore.setTitleNames(names)
        }
        if (got.isNotEmpty()) AppStore.setTitleNames(names)
        return got
    }

    /** Cached first, network for the rest. Never returns a placeholder name. */
    suspend fun resolveNames(
        ids: List<String>,
        onName: ((String, String) -> Unit)? = null,
    ): Map<String, String> {
        val out = HashMap<String, String>()
        val missing = ArrayList<String>()
        for (id in ids.distinct()) {
            val known = nameOf(id)
            if (known != null) {
                out[id] = known
                onName?.invoke(id, known)
            } else {
                missing += id
            }
        }
        if (missing.isNotEmpty()) out.putAll(fetchNames(missing, onName))
        return out
    }

    /** Warms names in the background so a rail is already labelled when opened. */
    fun warmNames(ids: List<String>) {
        if (ids.isEmpty()) return
        namesScope.launch { runCatching { resolveNames(ids) } }
    }

    /** A card that exists before its detail call: id, name, derived artwork. */
    fun stubTitle(id: String, name: String): Title = Title(
        id = id,
        name = name,
        type = TitleType.MOVIE,
        year = 0,
        maturity = "",
        synopsis = "",
        genres = emptyList(),
        cast = emptyList(),
        creators = "",
        poster = NetMirrorApi.poster(id),
        backdrop = NetMirrorApi.backdrop(id),
        matchPct = 90,
    ).also {
        cache[id] = it
        origins[id] = NetMirrorApi.DEFAULT_ORIGIN
    }

    /** Fetches a title once; false when the request failed (or was cancelled). */
    suspend fun ensure(id: String): Boolean {
        if (id in detailed) return true
        return runCatchingCancellable { detail(id) }.isSuccess
    }

    private fun toTitle(post: NetMirrorApi.Post, rank: Int?): Title {
        val type = if (post.type == "m") TitleType.MOVIE else TitleType.SERIES
        val selectedSeason = post.seasons.firstOrNull { it.selected }?.number
            ?: post.seasons.firstOrNull()?.number ?: 1

        val seasons = post.seasons.map { season ->
            Season(
                id = season.id,
                number = season.number,
                episodes = if (season.number == selectedSeason) {
                    post.episodes.map { it.toEpisode(season.number, post.origin) }
                } else emptyList(),
            )
        }

        val genres = genresOf(post.details)
        val cast = post.details["Cast"]
            ?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.take(8)
            .orEmpty()
        val creators = listOfNotNull(
            post.details["Director"], post.details["Creator"], post.details["Writer"],
        ).firstOrNull().orEmpty()
        val tags = post.details["This Movie Is"]
            ?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.take(6)
            .orEmpty()

        return Title(
            id = post.id,
            name = post.title,
            type = type,
            year = post.year,
            maturity = post.maturity,
            synopsis = post.synopsis,
            genres = genres,
            cast = cast,
            creators = creators,
            poster = NetMirrorApi.poster(post.id, post.origin),
            backdrop = NetMirrorApi.backdrop(post.id, post.origin),
            durationMin = if (type == TitleType.MOVIE) NetMirrorApi.parseDuration(post.runtime) else 0,
            seasons = seasons,
            defaultSeason = selectedSeason,
            matchPct = 82 + abs(post.id.hashCode()) % 17,
            isNew = post.year >= 2025,
            top10Rank = rank,
            tags = tags,
            details = post.details,
        )
    }

    private fun genresOf(details: Map<String, String>): List<String> {
        val raw = details["Genre"] ?: return emptyList()
        return raw.split(",")
            .map { it.trim() }
            .filterNot { it.contains("-language", ignoreCase = true) }
            .map {
                it.replace(
                    Regex(
                        "(?i)\\s+(movies|tv shows|tv serials|serials|tv|shows)$",
                    ),
                    "",
                ).trim()
            }
            .filter { it.isNotBlank() }
            .distinct()
            .take(5)
    }

    private fun NetMirrorApi.EpisodeRef.toEpisode(seasonNumber: Int, origin: String) = Episode(
        id = id,
        number = number,
        title = title,
        synopsis = synopsis,
        durationMin = durationMin,
        still = NetMirrorApi.still(id, origin),
    )

    // -------------------------------------------------------------- episodes

    suspend fun seasonEpisodes(titleId: String, seasonId: String): List<Episode> {
        val title = cache[titleId] ?: detail(titleId)
        val season = title.seasons.firstOrNull { it.id == seasonId } ?: return emptyList()
        if (season.episodes.isNotEmpty()) return season.episodes

        val origin = originOf(titleId)
        val episodes = NetMirrorApi.seasonEpisodes(seasonId)
            .distinctBy { it.id }
            .map { it.toEpisode(season.number, origin) }
        cache[titleId] = title.copy(
            seasons = title.seasons.map { if (it.id == seasonId) it.copy(episodes = episodes) else it },
        )
        return episodes
    }

    // --------------------------------------------------------------- related

    suspend fun related(id: String): List<Title> {
        val post = runCatchingCancellable { NetMirrorApi.post(id) }.getOrNull() ?: return emptyList()
        val titles = NetMirrorApi.posts(post.suggest.take(6)).map { cacheTitle(it) }
        return titles.filter { it.id != id }
    }

    // ---------------------------------------------------------------- search

    suspend fun search(query: String): List<Title> {
        if (query.isBlank()) return emptyList()
        val result = NetMirrorApi.search(query)
        return result.hits.mapNotNull { hit ->
            cache[hit.id] ?: Title(
                id = hit.id,
                name = hit.title.trim(),
                type = TitleType.MOVIE,
                year = 0,
                maturity = "",
                synopsis = "",
                genres = emptyList(),
                cast = emptyList(),
                creators = "",
                poster = NetMirrorApi.poster(hit.id, result.origin),
                backdrop = NetMirrorApi.backdrop(hit.id, result.origin),
                matchPct = 90,
            ).also {
                cache[hit.id] = it
                origins[hit.id] = result.origin
            }
        }.distinctBy { it.id }
    }

    // ---------------------------------------------------------------- stream

    suspend fun streamFor(playId: String): NetMirrorApi.Stream = NetMirrorApi.stream(playId)
}

/**
 * Per-profile library state: My List, ratings, and watch marks.
 *
 * The lists/maps are Compose state so screens recompose, and every mutation is
 * written through [AppStore] immediately — a process death loses at most the
 * seconds since the last progress flush, never the whole library. Selecting a
 * profile swaps the in-memory bundle for that profile's persisted one.
 */
object AppState {
    val profile = mutableStateOf<Profile?>(null)
    val myList = mutableStateListOf<String>()
    val liked = mutableStateMapOf<String, Int>() // 1 = like, 2 = love, -1 = not for me
    val progress = mutableStateMapOf<String, Float>()

    /** Which play id (episode or movie) each title's mark belongs to. */
    private val lastPlay = mutableStateMapOf<String, String>()

    /**
     * titleId → the season number that episode sits in. The detail page and
     * the player need it to reopen a series on the season the viewer was
     * actually watching (Netflix does this), not the site's "latest season".
     */
    private val lastSeason = mutableStateMapOf<String, Int>()
    private var loadedFor: String? = null

    /** Reopens the profile whose library was last in use. */
    fun restore() {
        val id = AppStore.lastProfile() ?: return
        Repository.profiles.firstOrNull { it.id == id }?.let(::selectProfile)
    }

    /** Re-reads the current profile after a name/icon/color edit. */
    fun refreshProfile() {
        val current = profile.value ?: return
        Repository.profiles.firstOrNull { it.id == current.id }?.let { profile.value = it }
    }

    fun selectProfile(p: Profile) {
        profile.value = p
        loadedFor = p.id
        AppStore.setLastProfile(p.id)
        myList.clear(); myList.addAll(AppStore.myList(p.id))
        liked.clear(); liked.putAll(AppStore.liked(p.id))
        progress.clear(); progress.putAll(AppStore.progress(p.id))
        lastPlay.clear(); lastPlay.putAll(AppStore.lastPlay(p.id))
        lastSeason.clear(); lastSeason.putAll(AppStore.lastSeason(p.id))
    }

    private fun pid(): String =
        loadedFor ?: profile.value?.id ?: Repository.profiles.firstOrNull()?.id.orEmpty()

    fun toggleMyList(id: String) {
        if (id in myList) myList.remove(id) else myList.add(0, id)
        AppStore.setMyList(pid(), myList.toList())
    }

    /** Sets or clears (value = null) a rating. */
    fun rate(id: String, value: Int?) {
        if (value == null) liked.remove(id) else liked[id] = value
        AppStore.setLiked(pid(), liked.toMap())
    }

    /** Records a watch mark against the exact play id it was captured on. */
    fun setProgress(titleId: String, playId: String, fraction: Float) {
        if (!fraction.isFinite()) return
        val f = fraction.coerceIn(0f, 1f)
        // Finished: drop the mark so Continue Watching does not resurrect it.
        if (f >= 0.95f) {
            clearProgress(titleId)
            return
        }
        if (f <= 0f) return
        // Resume must not be destroyed by the first media tick of the session.
        // When the same play id already has a mark, keep the furthest point: the
        // site starts at 0 and the seek to the saved position lands a moment later.
        val marked = lastPlay[titleId]
        val existing = progress[titleId]
        if (marked == playId && existing != null && f < existing) return
        progress[titleId] = f
        lastPlay[titleId] = playId
        AppStore.setProgress(pid(), progress.toMap())
        AppStore.setLastPlay(pid(), lastPlay.toMap())
    }

    /**
     * Claims the title for a newly selected episode before the first media state
     * arrives. Without this, switching episodes and leaving within a few seconds
     * kept the previous episode as the resume target.
     */
    fun beginPlayback(titleId: String, playId: String) {
        progress[titleId] = 0.001f
        lastPlay[titleId] = playId
        AppStore.setProgress(pid(), progress.toMap())
        AppStore.setLastPlay(pid(), lastPlay.toMap())
    }

    fun clearProgress(titleId: String) {
        if (titleId !in progress && titleId !in lastPlay) return
        progress.remove(titleId)
        lastPlay.remove(titleId)
        AppStore.setProgress(pid(), progress.toMap())
        AppStore.setLastPlay(pid(), lastPlay.toMap())
    }

    /** The play id (episode or movie) of the last watch mark, if any. */
    fun resumePlayId(titleId: String): String? = lastPlay[titleId]

    /** Records which season the title's current episode belongs to. */
    fun rememberSeason(titleId: String, season: Int) {
        if (titleId.isBlank() || season <= 0 || lastSeason[titleId] == season) return
        lastSeason[titleId] = season
        AppStore.setLastSeason(pid(), lastSeason.toMap())
    }

    /** The season the title's watch mark was last playing, if known. */
    fun seasonOf(titleId: String): Int? = lastSeason[titleId]

    /**
     * The fraction to resume at, or null when the mark belongs to a different
     * episode than the one about to play.
     */
    fun resumeFraction(titleId: String, playId: String?): Float? {
        val p = progress[titleId]?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: return null
        if (p <= 0f || p >= 0.95f) return null
        val marked = lastPlay[titleId] ?: return p
        return if (playId == null || marked == playId) p else null
    }

    fun continueWatching(): List<ContinueItem> = progress.entries
        .filter { it.value > 0f && it.value < 0.95f }
        .sortedByDescending { it.value }
        .mapNotNull { (id, p) ->
            val title = Repository.byId(id) ?: return@mapNotNull null
            val label = if (title.type == TitleType.SERIES) {
                "Resume"
            } else {
                "${((1 - p) * title.durationMin).toInt()}m left"
            }
            ContinueItem(title, p, label)
        }
}
