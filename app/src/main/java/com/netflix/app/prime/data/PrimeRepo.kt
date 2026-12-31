package com.netflix.app.prime.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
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

    /** Seasons currently fetching their full episode list, keyed `"titleId|seasonNumber"`. */
    val seasonLoading = mutableStateMapOf<String, Boolean>()
    private val seasonLocks = HashMap<String, Mutex>()

    private fun seasonLock(titleId: String, seasonNumber: Int): Mutex =
        synchronized(seasonLocks) { seasonLocks.getOrPut("$titleId|$seasonNumber") { Mutex() } }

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
            val s = title.seasons.firstOrNull { it.number == season }
            val ep = s?.episodes?.firstOrNull { it.number == episode }
                ?: s?.episodes?.getOrNull(episode - 1)
            ep?.videoUrl?.takeIf { it.isNotBlank() }?.let { return it }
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
     * post.php returns page 1 (10 items) of the current season's episodes plus
     * the `season[]` index (`s` = number, `id` = season id, `ep` = total count).
     * Every season's full page range is fetched from episodes.php so counts and
     * lists are complete (e.g. 24 episodes, not 10) and the picker is reliable.
     */
    private suspend fun seasonList(id: String, post: JSONObject): List<Season> {
        val refs = post.optJSONArray("season")
        val inlineObjs = post.optJSONArray("episodes")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        }.orEmpty()
        if (refs == null && inlineObjs.isEmpty()) return emptyList()

        data class Ref(val num: Int, val sid: String, val expected: Int)

        val numbers = ArrayList<Ref>()
        if (refs != null) {
            for (i in 0 until refs.length()) {
                val o = refs.optJSONObject(i) ?: continue
                val sid = o.optString("id")
                val num = seasonNumberOf(o.optString("s")) ?: (i + 1)
                val expected = o.optString("ep").filter { it.isDigit() }.toIntOrNull() ?: 0
                if (sid.isNotBlank() && numbers.none { it.num == num }) {
                    numbers += Ref(num, sid, expected)
                }
            }
        }
        if (numbers.isEmpty()) {
            if (inlineObjs.isEmpty()) return emptyList()
            val currentNumber = seasonNumberOf(inlineObjs.firstOrNull()?.optString("s").orEmpty()) ?: 1
            val sid = post.optString("nextPageSeason").ifBlank { id }
            val eps = if (post.optInt("nextPageShow", 0) == 1) {
                val full = runCatching { PrimeSite.episodes(id, sid) }.getOrDefault(emptyList())
                parseEpisodes(if (full.isNotEmpty()) full else inlineObjs, currentNumber)
            } else parseEpisodes(inlineObjs, currentNumber)
            return listOf(Season(currentNumber, eps, sid, eps.size, complete = eps.isNotEmpty()))
        }

        // Inline episodes belong to the season named by nextPageSeason (or s="S<n>").
        val inlineHint = post.optString("nextPageSeason")
        val currentNumber = numbers.firstOrNull { it.sid == inlineHint }?.num
            ?: seasonNumberOf(inlineObjs.firstOrNull()?.optString("s").orEmpty())
            ?: numbers.last().num
        val inlineEps = parseEpisodes(inlineObjs, currentNumber)
        val inlineComplete = inlineEps.isNotEmpty() &&
            post.optInt("nextPageShow", 0) != 1 &&
            (numbers.first { it.num == currentNumber }.expected == 0 ||
                inlineEps.size >= numbers.first { it.num == currentNumber }.expected)

        val fetched = java.util.concurrent.ConcurrentHashMap<Int, List<Episode>>()
        val doneComplete = java.util.concurrent.ConcurrentHashMap<Int, Boolean>()
        if (inlineEps.isNotEmpty()) {
            fetched[currentNumber] = inlineEps
            doneComplete[currentNumber] = inlineComplete
        }

        coroutineScope {
            val gate = Semaphore(2)
            numbers.map { ref ->
                async(Dispatchers.IO) {
                    if (ref.num == currentNumber && inlineComplete) return@async
                    val list = gate.withPermit {
                        runCatching { PrimeSite.episodes(id, ref.sid) }.getOrDefault(emptyList())
                    }
                    if (list.isNotEmpty()) {
                        val eps = parseEpisodes(list, ref.num)
                        fetched[ref.num] = eps
                        doneComplete[ref.num] = ref.expected == 0 || eps.size >= ref.expected
                    }
                }
            }.awaitAll()
        }

        return numbers.sortedBy { it.num }.map { ref ->
            val eps = fetched[ref.num].orEmpty()
            Season(
                number = ref.num,
                episodes = eps,
                id = ref.sid,
                expectedCount = if (ref.expected > 0) ref.expected else eps.size,
                complete = doneComplete[ref.num] ?: (eps.isNotEmpty() && ref.expected == 0),
            )
        }
    }

    private fun seasonNumberOf(raw: String): Int? {
        if (raw.isBlank()) return null
        Regex("""Season\s*(\d+)""", RegexOption.IGNORE_CASE).find(raw)
            ?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return Regex("""\d+""").find(raw)?.value?.toIntOrNull()
    }

    private fun cleanHtml(s: String): String = s
        .replace("&#34;", "\"")
        .replace("&#39;", "'")
        .replace("&quot;", "\"")
        .replace("&#038;", "&")
        .replace("&amp;", "&")

    /** One episodes.php record list -> [Episode]s owned by [seasonNumber]. */
    private fun parseEpisodes(objs: List<JSONObject>, seasonNumber: Int): List<Episode> {
        val out = ArrayList<Episode>(objs.size)
        objs.forEachIndexed { i, o ->
            val epId = o.optString("id")
            if (epId.isBlank()) return@forEachIndexed
            val epNo = seasonNumberOf(o.optString("ep")) ?: (i + 1)
            val info = o.optJSONArray("info")
            val lastInfo = if (info != null && info.length() > 0) info.optString(info.length() - 1).orEmpty() else ""
            val firstInfo = if (info != null && info.length() > 0) info.optString(0).orEmpty() else ""
            out += Episode(
                season = seasonNumber,
                number = epNo,
                title = cleanHtml(o.optString("t").ifBlank { "Episode $epNo" }),
                minutes = parseDuration(o.optString("time").ifBlank { lastInfo }),
                synopsis = cleanHtml(o.optString("ep_desc")),
                videoUrl = epId,
                airDate = o.optString("r_date").ifBlank {
                    if (firstInfo.any { ch -> ch.isLetter() }) firstInfo else ""
                },
            )
        }
        return out.sortedBy { it.number }
    }

    /**
     * Fetches all pages of a season on demand and caches the result. Guarded per
     * (title, season) so concurrent taps never fire duplicate requests, and
     * partial seasons (fewer episodes than the season index reports) are topped up.
     */
    suspend fun loadSeason(titleId: String, seasonNumber: Int, force: Boolean = false): Title? =
        withContext(Dispatchers.IO) {
            val key = "$titleId|$seasonNumber"
            seasonLock(titleId, seasonNumber).withLock {
                val known = cache[titleId] ?: return@withLock null
                val season = known.seasons.firstOrNull { it.number == seasonNumber } ?: return@withLock known
                if (!force && season.complete && season.episodes.isNotEmpty()) return@withLock known

                seasonLoading[key] = true
                try {
                    val sid = season.id.ifBlank { titleId }
                    val objs = runCatching { PrimeSite.episodes(titleId, sid) }.getOrDefault(emptyList())
                    if (objs.isEmpty()) return@withLock known
                    val eps = parseEpisodes(objs, seasonNumber)
                    val expected = if (season.expectedCount > 0) season.expectedCount else eps.size
                    val updated = known.copy(
                        seasons = known.seasons.map { s ->
                            if (s.number == seasonNumber) {
                                s.copy(
                                    episodes = eps,
                                    expectedCount = maxOf(expected, eps.size),
                                    complete = eps.size >= expected,
                                )
                            } else s
                        },
                    )
                    cache[titleId] = updated
                    updated
                } finally {
                    seasonLoading[key] = false
                }
            }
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
