package com.netflix.app.prime.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Prime catalogue, read from the same endpoints the website uses (the /pv endpoints).
 *
 * The home rails are the site's own rows, in the site's order, with the site's
 * artwork: `/pv/341/<id>.jpg` for the 16:9 cards. Nothing is generated here.
 */
object PrimeRepo {
    const val OTT = "pv"

    val rails = mutableStateListOf<Rail>()
    val hero = mutableStateListOf<Title>()

    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private val cache = LinkedHashMap<String, Title>()
    private val detailed = HashSet<String>()
    private var loaded = false

    /** Compact post.php metadata used to rank related titles. */
    private data class RelatedMeta(
        val title: String,
        val type: String,
        val genres: List<String>,
        val suggest: List<String>,
    )

    private val meta = HashMap<String, RelatedMeta>()
    private val relatedCache = HashMap<String, List<Title>>()

    /** Genre names that mean the same thing across the site's tagging. */
    private val genreAliases = mapOf(
        "anime" to listOf("animation"),
        "animation" to listOf("anime"),
        "suspense" to listOf("thriller"),
        "thriller" to listOf("suspense"),
        "science fiction" to listOf("sci-fi", "sci fi"),
        "military and war" to listOf("war"),
        "kids" to listOf("family"),
    )

    /**
     * Genre specificity: distinctive tags (Anime, Horror, Science Fiction) carry
     * far more "relatedness" than broad ones (Drama, Comedy, International).
     */
    private val genreWeight = mapOf(
        "anime" to 5.0,
        "animation" to 4.0,
        "horror" to 3.5,
        "science fiction" to 3.5,
        "sci-fi" to 3.5,
        "fantasy" to 2.5,
        "mystery" to 2.5,
        "crime" to 2.5,
        "suspense" to 2.0,
        "thriller" to 2.0,
        "documentary" to 2.0,
        "kids" to 2.0,
        "family" to 1.5,
        "action" to 1.5,
        "adventure" to 1.5,
        "military and war" to 1.5,
        "war" to 1.5,
        "historical" to 1.5,
        "sports" to 1.5,
        "comedy" to 1.2,
        "drama" to 1.0,
        "romance" to 1.0,
        "unscripted" to 0.5,
        "young adult audience" to 0.5,
        "international" to 0.3,
        "adult interest" to 0.3,
    )

    private fun genreWeightOf(g: String): Double = genreWeight[g] ?: 1.0

    suspend fun load(force: Boolean = false) {
        if (loading || (loaded && !force)) return
        loading = true
        error = null
        try {
            val home = PrimeSite.home()
            if (home.rails.isEmpty() && home.slides.isEmpty()) throw PrimeSite.SiteException("No Prime titles returned")

            // Hero: the site's slider. Artwork is Amazon's own banner + logo PNG.
            val slides = home.slides.map { s ->
                val base = cache[s.id] ?: stub(s.id, s.title, PrimeSite.portrait(s.id))
                base.copy(
                    name = s.title.ifBlank { base.name },
                    synopsis = s.synopsis.ifBlank { base.synopsis },
                    maturity = s.maturity.ifBlank { base.maturity },
                    backdrop = s.image.ifBlank { PrimeSite.backdrop(s.id) },
                    logo = s.logo,
                ).also { cache[s.id] = it }
            }
            hero.clear()
            hero.addAll(slides)

            rails.clear()
            home.rails.forEach { r ->
                val items = r.ids.distinct().map { id ->
                    cache[id] ?: stub(id, "", PrimeSite.portrait(id)).also { cache[id] = it }
                }
                if (items.isNotEmpty()) rails += Rail(r.title, RailStyle.Portrait, items)
            }

            // The slider gives ids and copy but no names; the site shows a logo
            // image there. Resolve the names for the few hero cards so the app
            // has something to show until the logo loads.
            resolveHeroNames(slides.map { it.id })
            loaded = true
        } catch (e: Exception) {
            error = e.message ?: "Couldn't load Prime"
        } finally {
            loading = false
        }
    }

    private suspend fun resolveHeroNames(ids: List<String>) {
        if (ids.isEmpty()) return
        val posts = coroutineScope {
            ids.map { id ->
                async(Dispatchers.IO) { runCatching { PrimeSite.post(id) }.getOrNull() }
            }.awaitAll()
        }
        posts.filterNotNull().forEach { json ->
            val id = json.optString("id").ifBlank { return@forEach }
            val t = toTitle(id, json)
            cache[id] = t
            val i = hero.indexOfFirst { it.id == id }
            if (i >= 0) {
                hero[i] = hero[i].copy(name = t.name, kind = t.kind, year = t.year, minutes = t.minutes, genres = t.genres)
            }
        }
    }

    fun byId(id: String): Title? = cache[id]

    /** Never crashes on an id that has not been resolved yet. */
    fun titleOrStub(id: String): Title = cache[id] ?: stub(id, "", PrimeSite.portrait(id)).also { cache[id] = it }

    /** Full metadata for the details page (post.php), cached. */
    suspend fun details(id: String): Title? = withContext(Dispatchers.IO) {
        val known = cache[id]
        if (known != null && id in detailed) return@withContext known
        val json = runCatching { PrimeSite.post(id) }.getOrNull() ?: return@withContext known
        val t = toTitle(id, json)
        cache[id] = t
        detailed += id
        val i = hero.indexOfFirst { it.id == id }
        if (i >= 0) hero[i] = hero[i].copy(kind = t.kind, year = t.year, minutes = t.minutes, genres = t.genres)
        t
    }

    suspend fun search(query: String): List<Title> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        PrimeSite.search(query).map { hit ->
            val kind = if (hit.runtime.contains("season", true) || hit.runtime.equals("series", true)) Kind.Series else Kind.Movie
            val year = hit.year.filter { it.isDigit() }.toIntOrNull() ?: 0
            val minutes = parseDuration(hit.runtime)
            val existing = cache[hit.id]
            if (existing != null && existing.name.isNotBlank()) existing
            else Title(
                id = hit.id,
                name = hit.title.ifBlank { "Untitled" },
                kind = kind,
                year = year,
                maturity = "",
                minutes = minutes,
                rating = 0.0,
                genres = emptyList(),
                synopsis = "",
                c1 = 0xFF0B2A33,
                c2 = 0xFF1399FF,
                motif = hit.id.hashCode().and(0x7fffffff) % 8,
                original = false,
                videoUrl = hit.id,
                cast = emptyList(),
                director = "",
                poster = PrimeSite.portrait(hit.id),
                backdrop = PrimeSite.backdrop(hit.id),
            ).also { cache[hit.id] = it }
        }
    }

    /**
     * Related titles for [t], built by similarity — never the unrelated random
     * `suggest[]` ids the site returns:
     *   1. candidate ids from the search API: each of the title's genres (and
     *      genre aliases, e.g. Anime ⇄ Animation, Suspense ⇄ Thriller) plus the
     *      title itself (sequels / same franchise),
     *   2. each candidate's post.php metadata is checked: only titles sharing a
     *      genre, a director/cast member or the franchise name are kept,
     *   3. ranked by shared-genre count, franchise, same kind and release year.
     */
    suspend fun related(t: Title): List<Title> = withContext(Dispatchers.IO) {
        relatedCache[t.id]?.let { return@withContext it }
        if (t.id !in detailed) details(t.id)
        val tm = meta[t.id]
        val targetTitleRaw = (tm?.title?.takeIf { it.isNotBlank() } ?: t.name).trim()
        val targetNorm = normalizeName(targetTitleRaw)
        val targetGenresRaw = tm?.genres?.takeIf { it.isNotEmpty() } ?: t.genres
        val targetGenres = targetGenresRaw.map { it.lowercase() }
        val expanded = HashSet<String>(targetGenres)
        targetGenres.forEach { g -> genreAliases[g]?.let { expanded.addAll(it) } }

        // Query plan: genre/alias searches first, then the title search.
        val genreQueries = LinkedHashSet<String>()
        for (g in targetGenresRaw.take(4)) {
            if (g.isNotBlank()) genreQueries += g
            genreAliases[g.lowercase()]?.forEach { genreQueries += it }
        }
        val titleQuery = targetTitleRaw.takeIf { it.length >= 3 }?.let { listOf(it) }.orEmpty()
        val queries = genreQueries.toList() + titleQuery
        val searched: Map<String, List<String>> = coroutineScope {
            queries.map { q ->
                async(Dispatchers.IO) {
                    q to runCatching { PrimeSite.search(q).map { it.id } }.getOrDefault(emptyList())
                }
            }.awaitAll().toMap()
        }
        val candidateIds = LinkedHashSet<String>()
        genreQueries.forEach { q -> searched[q].orEmpty().forEach { if (it != t.id) candidateIds += it } }
        titleQuery.forEach { q -> searched[q].orEmpty().forEach { if (it != t.id) candidateIds += it } }
        // The site's suggest list is random per request; use it only as a last
        // candidate source — the similarity filter below rejects anything off.
        tm?.suggest.orEmpty().forEach { if (it.isNotBlank() && it != t.id) candidateIds += it }

        val ids = candidateIds.take(72)
        val posts = coroutineScope {
            val gate = Semaphore(16)
            ids.map { id ->
                async(Dispatchers.IO) {
                    gate.withPermit { id to runCatching { PrimeSite.post(id) }.getOrNull() }
                }
            }.awaitAll()
        }

        val seenTitles = HashSet<String>()
        val scored = ArrayList<Pair<Double, Title>>()
        val targetCast = t.cast.map { normalizeName(it) }.filter { it.isNotBlank() }.toSet()
        val targetDirector = normalizeName(t.director)
        val targetIsAnimated = expanded.any { it == "anime" || it == "animation" }
        val identityGenres = targetGenres.filter { it == "anime" || it == "animation" }
        for ((id, p) in posts) {
            val post = p ?: continue
            val pTitle = post.optString("title").trim()
            val pNorm = normalizeName(pTitle)
            if (pNorm.isBlank() || pNorm == targetNorm || !seenTitles.add(pNorm)) continue
            val pGenresRaw = post.optString("genre").split(',')
                .map { it.trim() }.filter { it.isNotBlank() }
            val pGenres = pGenresRaw.map { it.lowercase() }
            val pGenreSet = pGenres.toSet()
            val shared = expanded.filter { it in pGenreSet }
            val sharedWeight = shared.sumOf { genreWeightOf(it) }
            val candidateAnimated = pGenreSet.any { it == "anime" || it == "animation" }
            val kind = if (post.optString("type") == "m") Kind.Movie else Kind.Series
            val sameKind = kind == t.kind
            val franchise = targetNorm.length >= 5 && pNorm.startsWith(targetNorm)
            val keyword = targetIsAnimated && !pGenreSet.contains("documentary") &&
                identityGenres.any { g -> Regex("\\b" + Regex.escape(g) + "\\b").containsMatchIn(pNorm) }
            val pCast = post.optString("cast").split(',')
                .map { normalizeName(it) }.filter { it.isNotBlank() }.toSet()
            val samePeople = (targetDirector.isNotBlank() && normalizeName(post.optString("director")) == targetDirector) ||
                (targetCast.isNotEmpty() && pCast.any { it in targetCast })

            // Must have a real link to the title.
            if (shared.isEmpty() && !franchise && !keyword && !samePeople) continue
            // Never cross into (or out of) anime/animation on genre alone.
            if (candidateAnimated && !targetIsAnimated && !franchise && !samePeople) continue
            if (targetIsAnimated && !candidateAnimated && shared.isEmpty() && !franchise && !keyword && !samePeople) continue
            // Broad single-tag hits (Drama only, etc.) are not related enough.
            if (sameKind && !franchise && !keyword && !samePeople && sharedWeight < 2.5) continue
            if (!sameKind && !franchise && !samePeople && sharedWeight < 5.0) continue

            val score = sharedWeight * 10.0 +
                (if (sameKind) 10.0 else 0.0) +
                (if (franchise) 8.0 else 0.0) +
                (if (keyword) 4.0 else 0.0) +
                (if (samePeople) 5.0 else 0.0)
            if (id !in detailed) {
                cache[id] = lightTitle(id, post, kind, pGenresRaw, pTitle)
            }
            meta[id] = RelatedMeta(pTitle, post.optString("type"), pGenresRaw, emptyList())
            scored += score to cache[id]!!
        }
        val ordered = scored
            .sortedWith(
                compareByDescending<Pair<Double, Title>> { it.first }
                    .thenBy { kotlin.math.abs(it.second.year - t.year) },
            )
            .map { it.second }
            .distinctBy { it.id }
            .take(18)
        val result = ordered.ifEmpty { fallbackRelated(t) }
        if (result.isNotEmpty()) relatedCache[t.id] = result
        result
    }

    /** Last resort when nothing scores: same-genre titles from the loaded rails. */
    private fun fallbackRelated(t: Title): List<Title> {
        val seen = HashSet<String>().apply { add(t.id) }
        val picks = ArrayList<Title>()
        val genres = t.genres.map { it.lowercase() }.toSet()
        val items = rails.flatMap { it.items }
        if (genres.isNotEmpty()) {
            items.filter { item -> item.genres.any { it.lowercase() in genres } }
                .forEach { if (seen.add(it.id)) picks += it }
        }
        if (picks.size < 18) items.forEach { if (it.id !in seen && seen.add(it.id)) picks += it }
        return picks.take(18)
    }

    private fun lightTitle(id: String, post: JSONObject, kind: Kind, genres: List<String>, title: String): Title {
        val hash = id.hashCode().and(0x7fffffff)
        val rating = Regex("([0-9]+(?:\\.[0-9]+)?)").find(post.optString("match"))
            ?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 0.0
        return Title(
            id = id,
            name = title.ifBlank { "Untitled" },
            kind = kind,
            year = post.optString("year").filter { it.isDigit() }.toIntOrNull() ?: 0,
            maturity = post.optString("ua"),
            minutes = parseDuration(post.optString("runtime")),
            rating = rating,
            genres = genres.ifEmpty { listOf("Drama") },
            synopsis = post.optString("desc"),
            c1 = 0xFF0B2A33 or (hash % 0x00FFFFFF).toLong(),
            c2 = 0xFF1399FF.toLong(),
            motif = hash % 8,
            original = false,
            videoUrl = id,
            cast = post.optString("cast").split(',').map { it.trim() }.filter { it.isNotBlank() },
            director = post.optString("director"),
            poster = PrimeSite.portrait(id),
            backdrop = PrimeSite.backdrop(id),
        )
    }

    private fun normalizeName(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9 ]+"), " ").replace(Regex("\\s+"), " ").trim()

    /** Episode id for a series episode, otherwise the title id the site plays. */
    fun playId(title: Title, season: Int, episode: Int): String {
        if (title.kind == Kind.Series && season > 0) {
            title.seasons.getOrNull(season - 1)?.episodes?.getOrNull(episode - 1)
                ?.videoUrl?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return title.id
    }

    suspend fun playerUrl(playId: String): String = PrimeSite.playerUrl(playId)

    // ---------------------------------------------------------------- mapping

    private fun stub(id: String, name: String, poster: String): Title = Title(
        id = id,
        name = name.ifBlank { "" },
        kind = Kind.Movie,
        year = 0,
        maturity = "",
        minutes = 0,
        rating = 0.0,
        genres = emptyList(),
        synopsis = "",
        c1 = 0xFF0B2A33,
        c2 = 0xFF1399FF,
        motif = id.hashCode().and(0x7fffffff) % 8,
        original = false,
        videoUrl = id,
        cast = emptyList(),
        director = "",
        poster = poster,
        backdrop = PrimeSite.backdrop(id),
    )

    private suspend fun toTitle(id: String, post: JSONObject): Title {
        val kind = if (post.optString("type") == "m") Kind.Movie else Kind.Series
        val rawGenres = post.optString("genre")
            .split(',').map { it.trim() }.filter { it.isNotBlank() }
        val genres = rawGenres.ifEmpty { listOf("Drama") }
        val cast = post.optString("cast")
            .split(',').map { it.trim() }.filter { it.isNotBlank() }
        val rating = Regex("([0-9]+(?:\\.[0-9]+)?)").find(post.optString("match"))
            ?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 0.0
        val minutes = parseDuration(post.optString("runtime"))
        val hash = id.hashCode().and(0x7fffffff)

        val suggest = post.optJSONArray("suggest")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                arr.optJSONObject(i)?.optString("id")?.takeIf { it.isNotBlank() }
            }
        }.orEmpty()
        meta[id] = RelatedMeta(post.optString("title"), post.optString("type"), rawGenres, suggest)

        val seasons = if (kind == Kind.Series) seasonList(id, post) else emptyList()

        return Title(
            id = id,
            name = post.optString("title").ifBlank { "Untitled" },
            kind = kind,
            year = post.optString("year").filter { it.isDigit() }.toIntOrNull() ?: 0,
            maturity = post.optString("ua"),
            minutes = minutes,
            rating = rating,
            genres = genres,
            synopsis = post.optString("desc"),
            c1 = 0xFF0B2A33 or (hash % 0x00FFFFFF).toLong(),
            c2 = 0xFF1399FF.toLong(),
            motif = hash % 8,
            original = false,
            videoUrl = id,
            cast = cast,
            director = post.optString("director"),
            seasons = seasons,
            progress = null,
            poster = PrimeSite.portrait(id),
            backdrop = PrimeSite.backdrop(id),
        )
    }

    /**
     * post.php returns one season of episodes plus the `season[]` index. Older
     * seasons are fetched from episodes.php; a series opens with every season
     * populated so the season picker works.
     */
    private suspend fun seasonList(id: String, post: JSONObject): List<Season> {
        val refs = post.optJSONArray("season")
        val inlineObjs = post.optJSONArray("episodes")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        }.orEmpty()
        if (refs == null && inlineObjs.isEmpty()) return emptyList()

        fun episodesOf(objs: List<JSONObject>): List<Episode> = parseEpisodes(objs)

        // The post's own episodes are the current season, matched by their `s`.
        val current = episodesOf(inlineObjs)
        val currentNumber = current.firstOrNull()?.season ?: 1

        val numbers = ArrayList<Pair<Int, String>>() // season number -> season id
        if (refs != null) {
            for (i in 0 until refs.length()) {
                val o = refs.optJSONObject(i) ?: continue
                val sid = o.optString("id")
                val num = o.optString("s").filter { it.isDigit() }.toIntOrNull() ?: (i + 1)
                if (sid.isNotBlank()) numbers += num to sid
            }
        }
        if (numbers.isEmpty()) return listOf(Season(currentNumber, current))

        val fetched = HashMap<Int, List<Episode>>()
        if (current.isNotEmpty()) fetched[currentNumber] = current
        val rest = numbers.filter { it.first != currentNumber }.take(12)

        coroutineScope {
            val gate = Semaphore(3)
            rest.map { (num, sid) ->
                async(Dispatchers.IO) {
                    gate.withPermit {
                        val objs = runCatching { PrimeSite.episodes(id, sid) }.getOrDefault(emptyList())
                        num to episodesOf(objs)
                    }
                }
            }.awaitAll()
        }.forEach { (num, eps) -> fetched[num] = eps }

        val ids = numbers.toMap()
        return numbers.sortedBy { it.first }.map { (num, _) -> Season(num, fetched[num].orEmpty(), ids[num].orEmpty()) }
    }

    /** One episodes.php record list -> [Episode]s. */
    private fun parseEpisodes(objs: List<JSONObject>): List<Episode> {
        val out = ArrayList<Episode>(objs.size)
        objs.forEachIndexed { i, o ->
            val epId = o.optString("id")
            if (epId.isBlank()) return@forEachIndexed
            val epNo = o.optString("ep").filter { it.isDigit() }.toIntOrNull() ?: (i + 1)
            val seasonNo = o.optString("s").filter { it.isDigit() }.toIntOrNull() ?: 1
            out += Episode(
                season = seasonNo,
                number = epNo,
                title = o.optString("t").ifBlank { "Episode $epNo" },
                minutes = parseDuration(o.optString("time")),
                synopsis = o.optString("ep_desc"),
                videoUrl = epId,
                airDate = o.optString("r_date"),
            )
        }
        return out
    }

    /**
     * Fetches a season's episodes on demand when the details page only carried
     * the latest one (older seasons can fail their first request under load).
     */
    suspend fun loadSeason(titleId: String, seasonNumber: Int): Title? = withContext(Dispatchers.IO) {
        val known = cache[titleId] ?: return@withContext null
        val season = known.seasons.firstOrNull { it.number == seasonNumber } ?: return@withContext known
        if (season.episodes.isNotEmpty() || season.id.isBlank()) return@withContext known
        val objs = runCatching { PrimeSite.episodes(titleId, season.id) }.getOrNull().orEmpty()
        if (objs.isEmpty()) return@withContext known
        val updated = known.copy(
            seasons = known.seasons.map { s ->
                if (s.number == seasonNumber) s.copy(episodes = parseEpisodes(objs)) else s
            },
        )
        cache[titleId] = updated
        updated
    }

    private fun parseDuration(label: String): Int {
        if (label.isBlank()) return 0
        if (label.contains("Season", true) || label.contains("episode", true)) return 0
        val hours = Regex("(\\d+)\\s*h", RegexOption.IGNORE_CASE)
            .find(label)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val minutes = Regex("(\\d+)\\s*m", RegexOption.IGNORE_CASE)
            .find(label)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        return hours * 60 + minutes
    }
}
