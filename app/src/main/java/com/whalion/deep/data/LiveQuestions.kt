package com.whalion.deep.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.whalion.deep.data.Schedule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.min
import kotlin.random.Random

@Serializable
data class LiveAnswer(
    val name: String,
    val aliases: List<String> = emptyList(),
    val views: Long = -1L,
    val population: Long = 0L,
    val tier: Int = 4,
)

@Serializable
data class CountryConstraint(
    val region: String? = null,
    val subregion: String? = null,
    val language: String? = null,
    val currency: String? = null,
    val landlocked: Boolean? = null,
    val minPopulation: Long? = null,
    val maxPopulation: Long? = null,
    val capitalLetter: String? = null,
)

@Serializable
data class LiveQuestion(
    val id: String,
    val prompt: Prompt,
    val answers: List<LiveAnswer>,
    val expected: String? = null,
    val kind: String = "entity",
    val source: String = "WIKIMEDIA",
    val sourceUrl: String = "",
    val constraint: CountryConstraint? = null,
    val fetchedAt: Long = 0L,
)

/** The answer check, with a third state for a live lookup that never reached the network. */
data class LiveVerdict(val hit: AnswerHit?, val unreachable: Boolean = false)

@Serializable
private data class Country(
    val common: String,
    val official: String,
    val aliases: List<String>,
    val capital: String,
    val region: String,
    val subregion: String,
    val population: Long,
    val currencies: List<String>,
    val languages: List<String>,
    val landlocked: Boolean,
    val area: Double,
)

@Serializable
private data class CachedCountries(val at: Long, val countries: List<Country>)

private data class Clause(
    val text: String,
    val test: (Country) -> Boolean,
    val constraint: CountryConstraint,
)

private const val COUNTRIES_URL =
    "https://cdn.jsdelivr.net/gh/mledoze/countries@master/dist/countries.json"
private const val POPULATION_URL =
    "https://api.worldbank.org/v2/country/all/indicator/SP.POP.TOTL?format=json&date=2023&per_page=400"

/**
 * The living side of Whalion.
 *
 * Questions are assembled from public, real-world data (Wikimedia's On This Day
 * feed, live Wikipedia articles, and an open country atlas paired with World Bank
 * population data). Answers are ranked by actual Wikipedia attention, not a
 * hand-written rarity list. A guess that is not in the live answer set is checked
 * against the source before it is rejected.
 *
 * Every network call is best-effort and bounded. The signed offline database remains
 * the fallback, so a tunnel, a plane or a bad hotel Wi-Fi never blocks the game.
 */
class LiveQuestionRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(3600, TimeUnit.MILLISECONDS)
        .callTimeout(4800, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()
    private val countriesFile = File(context.filesDir, "live_countries.json")
    private val viewCache = HashMap<String, Long>()
    private val otdCache = HashMap<String, List<JsonObject>>()
    private var countries: List<Country> = emptyList()
    private var countriesAt = 0L
    private var lastBuildNote: String? = null
    @Volatile private var lastNetworkFailure = false

    fun isOnline(): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    suspend fun buildDaily(day: Int): List<LiveQuestion> = withContext(Dispatchers.IO) {
        val cache = File(context.filesDir, "live_daily_$day.json")
        if (cache.exists() && System.currentTimeMillis() - cache.lastModified() < 18L * 60 * 60 * 1000) {
            runCatching { json.decodeFromString<List<LiveQuestion>>(cache.readText()) }
                .getOrNull()?.takeIf { it.size == 7 }?.let { return@withContext it }
        }
        if (!isOnline()) return@withContext emptyList()
        val date = Schedule.dateFor(day)
        val seed = ("whalion-live-" + day).hashCode().toLong()
        val built = withTimeoutOrNull(12_000) {
            supervisorScope {
                val countriesJob = async { loadCountries() }
                val eventsJob = async { fetchOnThisDay(date) }
                val randomJob = async { fetchRandomPages(12) }
                val pool = countriesJob.await()
                val events = eventsJob.await()
                val pages = randomJob.await()
                if (pool.isEmpty() && events.isEmpty() && pages.isEmpty()) return@supervisorScope emptyList<LiveQuestion>()
                val out = ArrayList<LiveQuestion>()
                out += otdQuestions(events, 3, seed * 31 + 7)
                out += randomQuestions(pages, 2, seed * 53 + 11, emptySet())
                out += countryQuestions(pool, 7 - out.size, seed + 17)
                if (out.size < 7) out += countryQuestions(pool, 7 - out.size, seed + 41)
                enrich(out).distinctBy { it.prompt.text }.take(7)
            }
        } ?: emptyList()
        if (built.size == 7) {
            runCatching { cache.writeText(json.encodeToString(built)) }
            lastBuildNote = "7 prompts assembled live from Wikimedia and the Country Atlas"
        }
        built
    }

    suspend fun buildUnlimited(seed: Long, recent: Set<String> = emptySet()): List<LiveQuestion> = withContext(Dispatchers.IO) {
        if (!isOnline()) return@withContext emptyList()
        val today = Schedule.dateFor(Schedule.todayIndex())
        val built = withTimeoutOrNull(12_000) {
            supervisorScope {
                val countriesJob = async { loadCountries() }
                val eventsJob = async { fetchOnThisDay(today) }
                val randomJob = async { fetchRandomPages(24) }
                val pool = countriesJob.await()
                val events = eventsJob.await()
                val pages = randomJob.await()
                val out = ArrayList<LiveQuestion>()
                out += randomQuestions(pages, 3, seed + 3, recent)
                out += otdQuestions(events, 2, seed + 11)
                out += countryQuestions(pool, 7 - out.size, seed + 29)
                if (out.size < 7) out += countryQuestions(pool, 7 - out.size, seed + 53)
                enrich(out).distinctBy { it.prompt.text }.take(7)
            }
        } ?: emptyList()
        if (built.size == 7) lastBuildNote = "Fresh live set · ${built.joinToString(", ") { it.source }.split(", ").distinct().joinToString(" + ")}"
        built
    }

    private suspend fun enrich(questions: List<LiveQuestion>): List<LiveQuestion> {
        if (questions.isEmpty()) return questions
        val names = questions.filter { it.kind != "set" }
            .flatMap { q -> q.answers.map { it.name } }
            .distinct()
        val views = fetchPageviews(names)
        return questions.map { q ->
            val enriched = q.answers.map { a ->
                a.copy(views = views[Normalizer.normalize(a.name)] ?: a.views)
            }.sortedWith(compareBy<LiveAnswer> { if (it.views >= 0) it.views else Long.MAX_VALUE / 2 }.thenBy { it.population })
            val withTiers = if (q.kind == "set") {
                val n = enriched.size.coerceAtLeast(1)
                enriched.mapIndexed { i, a -> a.copy(tier = setTier(i, n)) }
            } else {
                enriched.map { a -> a.copy(tier = entityTier(a.views)) }
            }
            val prompt = q.prompt.copy(validCount = withTiers.size)
            q.copy(answers = withTiers, prompt = prompt)
        }
    }

    /**
     * Online verification. The generated set is the first authority; a mistyped or
     * alternative entity spelling is then resolved through Wikipedia, while country
     * sets are checked against the live country atlas held in memory.
     */
    suspend fun validate(question: LiveQuestion, raw: String): LiveVerdict = withContext(Dispatchers.IO) {
        val norm = Normalizer.normalize(raw)
        if (norm.length < 2) return@withContext LiveVerdict(null)
        val direct = question.answers.firstOrNull { answer ->
            Normalizer.normalize(answer.name) == norm || answer.aliases.any { Normalizer.normalize(it) == norm }
        }
        if (direct != null) {
            val rank = question.answers.indexOf(direct)
            return@withContext LiveVerdict(
                AnswerHit(
                    answer = direct.name,
                    rank = rank,
                    tier = direct.tier.coerceIn(1, 6),
                    points = pointsFor(direct.tier),
                    gemFact = null,
                    viaAlias = Normalizer.normalize(direct.name) != norm,
                )
            )
        }
        if (question.kind == "set") {
            val set = verifyCountry(raw, question.constraint)
            if (set != null) {
                return@withContext LiveVerdict(
                    AnswerHit(
                        answer = set,
                        rank = question.answers.size,
                        tier = 2,
                        points = 15,
                        gemFact = "Checked against the current country atlas. It had not listed this spelling.",
                        viaAlias = true,
                    )
                )
            }
            return@withContext LiveVerdict(null)
        }
        if (!isOnline()) return@withContext LiveVerdict(null, unreachable = true)
        lastNetworkFailure = false
        val expected = question.expected ?: question.answers.firstOrNull()?.name ?: return@withContext LiveVerdict(null)
        val resolved = resolveWikipediaTitle(raw)
        if (resolved != null && Normalizer.normalize(resolved) == Normalizer.normalize(expected)) {
            val answer = question.answers.firstOrNull()
            val tier = answer?.tier ?: 4
            return@withContext LiveVerdict(
                AnswerHit(
                    answer = expected,
                    rank = 0,
                    tier = tier,
                    points = pointsFor(tier),
                    gemFact = null,
                    viaAlias = true,
                )
            )
        }
        LiveVerdict(null, unreachable = lastNetworkFailure)
    }

    fun topAnswers(q: LiveQuestion, count: Int = 3): List<AnswerExample> =
        q.answers.sortedBy { it.tier }.take(count).map { AnswerExample(it.name, pointsFor(it.tier), it.tier) }

    fun gemAnswers(q: LiveQuestion, count: Int = 2): List<AnswerExample> =
        q.answers.sortedByDescending { it.tier }.take(count).map { AnswerExample(it.name, pointsFor(it.tier), it.tier) }

    fun note(): String? = lastBuildNote

    // ------------------------------------------------------------------ country sets
    private fun countryQuestions(pool: List<Country>, wanted: Int, seed: Long): List<LiveQuestion> {
        if (wanted <= 0 || pool.isEmpty()) return emptyList()
        val rng = Random(seed)
        val out = ArrayList<LiveQuestion>()
        val seen = HashSet<String>()
        val grouped = pool.filter { it.subregion.isNotBlank() }.groupBy { it.subregion }
            .filterValues { it.size >= 7 }
            .toList().sortedBy { it.first }
        if (grouped.isEmpty()) return emptyList()
        var guard = 0
        while (out.size < wanted && guard++ < 90) {
            val (place, base) = grouped[rng.nextInt(grouped.size)]
            val clauses = ArrayList<Clause>()
            val languageCounts = base.flatMap { it.languages }.groupingBy { it }.eachCount()
                .filterValues { it in 4 until base.size - 2 }.toList().sortedBy { it.first }
            languageCounts.shuffled(rng).take(4).forEach { (language, _) ->
                clauses += Clause(
                    "${language} is an official language",
                    { language in it.languages },
                    CountryConstraint(language = language),
                )
            }
            val currencyCounts = base.flatMap { it.currencies }.groupingBy { it }.eachCount()
                .filterValues { it in 4 until base.size - 2 }.toList().sortedBy { it.first }
            currencyCounts.shuffled(rng).take(3).forEach { (currency, _) ->
                clauses += Clause(
                    "the currency is the ${currency}",
                    { currency in it.currencies },
                    CountryConstraint(currency = currency),
                )
            }
            val sortedPop = base.map { it.population }.sorted()
            listOf(0.25, 0.4, 0.55, 0.7).forEach { q ->
                val cut = sortedPop[(sortedPop.size * q).toInt().coerceIn(0, sortedPop.lastIndex)]
                clauses += Clause(
                    "the population is under ${populationLabel(cut)}",
                    { it.population < cut },
                    CountryConstraint(maxPopulation = cut),
                )
                clauses += Clause(
                    "the population is at least ${populationLabel(cut)}",
                    { it.population >= cut },
                    CountryConstraint(minPopulation = cut),
                )
            }
            val capitalCounts = base.filter { it.capital.isNotBlank() }.groupBy { it.capital.first().uppercaseChar() }
                .filterValues { it.size in 3 until base.size - 2 }.toList().sortedBy { it.first }
            capitalCounts.shuffled(rng).take(3).forEach { (letter, _) ->
                clauses += Clause(
                    "the capital begins with “$letter”",
                    { it.capital.startsWith(letter.toString(), ignoreCase = true) },
                    CountryConstraint(capitalLetter = letter.toString()),
                )
            }
            if (base.any { it.landlocked } && base.any { !it.landlocked }) {
                if (base.count { it.landlocked } >= 4) clauses += Clause(
                    "it is landlocked", { it.landlocked }, CountryConstraint(landlocked = true)
                )
                if (base.count { !it.landlocked } >= 4) clauses += Clause(
                    "it has a coastline", { !it.landlocked }, CountryConstraint(landlocked = false)
                )
            }
            val pairs = ArrayList<Pair<Clause, Clause>>()
            for (i in clauses.indices) for (j in i + 1 until clauses.size) pairs += clauses[i] to clauses[j]
            pairs.shuffle(rng)
            var chosen: Pair<Clause, Clause>? = null
            var matches: List<Country> = emptyList()
            for (pair in pairs) {
                if (pair.first.text == pair.second.text) continue
                val found = base.filter { pair.first.test(it) && pair.second.test(it) }
                if (found.size in 5..28) {
                    chosen = pair
                    matches = found
                    break
                }
            }
            if (chosen == null) continue
            val c = mergeConstraints(chosen.first.constraint, chosen.second.constraint)
            val valid = matches.map { country ->
                LiveAnswer(
                    name = country.common,
                    aliases = (listOf(country.common, country.official) + country.aliases).distinct()
                        .filter { it.length >= 3 },
                    population = country.population,
                )
            }.sortedBy { it.name }.distinctBy { Normalizer.normalize(it.name) }
            if (valid.size !in 5..28) continue
            val key = Normalizer.normalize(place + "|" + valid.joinToString("|") { it.name })
            if (!seen.add(key)) continue
            val first = chosen.first.text
            val second = chosen.second.text
            val text = when (rng.nextInt(4)) {
                0 -> "Name a country in $place where $first and $second."
                1 -> "In $place, find a country where $first and $second."
                2 -> "Which country in $place can say both: $first, and $second?"
                else -> "The atlas hides a country in $place where $first and $second. Name it."
            }
            val id = "live-country-" + digest(text + seed + out.size)
            val hint = "Live country atlas · ${valid.size} countries satisfy both clues."
            val prompt = Prompt(
                id = id,
                genreId = "live",
                subgenre = "LIVE ATLAS",
                text = text,
                kind = "live_country",
                target = "",
                hint = hint,
                validCount = valid.size,
                difficulty = 3,
                isNew = true,
                live = true,
                source = "COUNTRY ATLAS",
                sourceUrl = "https://github.com/mledoze/countries",
            )
            out += LiveQuestion(
                id = id,
                prompt = prompt,
                answers = valid,
                kind = "set",
                source = "COUNTRY ATLAS",
                sourceUrl = "https://github.com/mledoze/countries",
                constraint = mergeConstraints(c, CountryConstraint(subregion = place)),
                fetchedAt = System.currentTimeMillis(),
            )
        }
        return out
    }

    private fun mergeConstraints(a: CountryConstraint, b: CountryConstraint): CountryConstraint = CountryConstraint(
        region = a.region ?: b.region,
        subregion = a.subregion ?: b.subregion,
        language = a.language ?: b.language,
        currency = a.currency ?: b.currency,
        landlocked = a.landlocked ?: b.landlocked,
        minPopulation = maxOf(a.minPopulation ?: 0L, b.minPopulation ?: 0L).takeIf { it > 0L },
        maxPopulation = minOf(a.maxPopulation ?: Long.MAX_VALUE, b.maxPopulation ?: Long.MAX_VALUE).takeIf { it < Long.MAX_VALUE },
        capitalLetter = a.capitalLetter ?: b.capitalLetter,
    )

    private fun verifyCountry(raw: String, constraint: CountryConstraint?): String? {
        if (constraint == null) return null
        val norm = Normalizer.normalize(raw)
        val hit = countries.firstOrNull { country ->
            (listOf(country.common, country.official) + country.aliases)
                .any { Normalizer.normalize(it) == norm }
        } ?: return null
        fun same(a: String?, b: String) = a == null || a.equals(b, ignoreCase = true)
        val passes = (constraint.subregion == null || same(constraint.subregion, hit.subregion)) &&
            (constraint.region == null || same(constraint.region, hit.region)) &&
            (constraint.language == null || hit.languages.any { it.equals(constraint.language, true) }) &&
            (constraint.currency == null || hit.currencies.any { it.equals(constraint.currency, true) }) &&
            (constraint.landlocked == null || constraint.landlocked == hit.landlocked) &&
            (constraint.minPopulation == null || hit.population >= constraint.minPopulation) &&
            (constraint.maxPopulation == null || hit.population <= constraint.maxPopulation) &&
            (constraint.capitalLetter == null || hit.capital.startsWith(constraint.capitalLetter, true))
        return if (passes) hit.common else null
    }

    // ------------------------------------------------------------------ on this day
    private suspend fun fetchOnThisDay(date: LocalDate): List<JsonObject> {
        val key = "%02d/%02d".format(date.monthValue, date.dayOfMonth)
        otdCache[key]?.let { return it }
        val url = "https://api.wikimedia.org/feed/v1/wikipedia/en/onthisday/events/$key"
        val body = get(url) ?: return emptyList()
        val root = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return emptyList()
        val events = root["events"]?.jsonArray?.mapNotNull { it as? JsonObject } ?: emptyList()
        otdCache[key] = events
        return events
    }

    private fun otdQuestions(events: List<JsonObject>, wanted: Int, seed: Long): List<LiveQuestion> {
        if (wanted <= 0) return emptyList()
        val rng = Random(seed)
        val safe = events.filter { event ->
            val text = event.str("text") ?: return@filter false
            val lower = text.lowercase(Locale.ROOT)
            text.length in 60..420 && listOf("killed", "massacre", "murder", "genocide", "rape", "suicide", "shooting", "bombing", "terror", "executed").none { it in lower }
        }
        val out = ArrayList<LiveQuestion>()
        for (event in safe.shuffled(rng)) {
            if (out.size >= wanted) break
            val year = event.str("year") ?: continue
            val pages = event["pages"]?.jsonArray?.mapNotNull { it as? JsonObject } ?: continue
            val page = pages.firstOrNull { p -> p.str("title") != null && (p.str("extract")?.length ?: 0) > 60 } ?: continue
            val title = page.str("title")?.replace('_', ' ') ?: continue
            if (title.length < 5 || title.startsWith("List of")) continue
            val description = page.str("description")?.trim().orEmpty()
            if (description.lowercase().contains("disambiguation")) continue
            var clue = cleanText(event.str("text") ?: continue)
            val titleRegex = Regex(Regex.escape(title), RegexOption.IGNORE_CASE)
            clue = clue.replace(titleRegex, "this subject")
            clue = clue.trim().trimEnd('.', '!', '?')
            if (clue.length < 45) continue
            val type = articleWord(description)
            val promptText = "On this day in $year: $clue.\n\nName the $type."
            val aliases = listOf(title, title.replace(Regex("^\\d{4}\\s+"), ""), title.substringBefore(" (")).distinct()
            val id = "live-otd-" + digest(promptText + title)
            val answer = LiveAnswer(title, aliases.filter { it.length >= 3 }, -1L)
            val prompt = Prompt(
                id, "live", "ON THIS DAY · $year", promptText, "live_entity", title.first().uppercaseChar().toString(),
                "One live answer from Wikimedia. First letter ${title.first().uppercaseChar()}. ${letterCount(title)} letters.",
                1, 4, true, true, "WIKIMEDIA ON THIS DAY",
                page.obj("content_urls")?.obj("desktop")?.str("page") ?: "https://en.wikipedia.org/wiki/" + URLEncoder.encode(title.replace(' ', '_'), "UTF-8"),
            )
            if (out.any { Normalizer.normalize(it.expected ?: "") == Normalizer.normalize(title) }) continue
            out += LiveQuestion(
                id = id,
                prompt = prompt,
                answers = listOf(answer),
                expected = title,
                kind = "entity",
                source = "WIKIMEDIA ON THIS DAY",
                sourceUrl = prompt.sourceUrl,
                fetchedAt = System.currentTimeMillis(),
            )
        }
        return out
    }

    // ------------------------------------------------------------------ live Wikipedia
    private suspend fun fetchRandomPages(limit: Int): List<JsonObject> {
        val url = "https://en.wikipedia.org/w/api.php?action=query&generator=random&grnnamespace=0&grnlimit=$limit&prop=extracts%7Cdescription&exintro=1&explaintext=1&exsentences=5&format=json&formatversion=2"
        val body = get(url) ?: return emptyList()
        return runCatching {
            Json.parseToJsonElement(body).jsonObject.obj("query")?.get("pages")?.jsonArray
                ?.mapNotNull { it as? JsonObject } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private fun randomQuestions(pages: List<JsonObject>, wanted: Int, seed: Long, recent: Set<String>): List<LiveQuestion> {
        if (wanted <= 0) return emptyList()
        val rng = Random(seed)
        val out = ArrayList<LiveQuestion>()
        for (page in pages.shuffled(rng)) {
            if (out.size >= wanted) break
            val title = page.str("title")?.replace('_', ' ') ?: continue
            val extract = page.str("extract")?.let(::cleanText) ?: continue
            val description = page.str("description")?.trim().orEmpty()
            if (title.length < 3 || title.startsWith("List of") || title.contains(" (")) continue
            if (description.isBlank() || description.lowercase().contains("disambiguation")) continue
            if (extract.length !in 180..900) continue
            if (recent.any { Normalizer.normalize(it) == Normalizer.normalize(title) }) continue
            var clue = extract.replace(Regex(Regex.escape(title), RegexOption.IGNORE_CASE), "this subject")
            clue = clue.trim().trimEnd('.', '!', '?')
            if (clue.length > 560) clue = clue.take(560).substringBeforeLast(' ', clue).trimEnd(',', ';', ':') + "…"
            val noun = articleWord(description)
            val promptText = when (rng.nextInt(3)) {
                0 -> "${articleFor(noun)} leaves this trail in the encyclopedia:\n\n“$clue”\n\nWho or what is it?"
                1 -> "One $noun is hiding behind this excerpt:\n\n“$clue”\n\nName it."
                else -> "The encyclopedia opens a file on one $noun:\n\n“$clue”\n\nWhich one is it?"
            }
            val id = "live-wiki-" + digest(promptText)
            val aliases = listOf(title, title.substringBefore(" (")).distinct().filter { it.length >= 3 }
            val answer = LiveAnswer(title, aliases, -1L)
            val prompt = Prompt(
                id, "live", "LIVE WIKIPEDIA", promptText, "live_entity", title.first().uppercaseChar().toString(),
                "First letter ${title.first().uppercaseChar()} · ${letterCount(title)} letters · one answer.",
                1, 4, true, true, "WIKIPEDIA", "https://en.wikipedia.org/wiki/" + URLEncoder.encode(title.replace(' ', '_'), "UTF-8"),
            )
            out += LiveQuestion(id, prompt, listOf(answer), title, "entity", "WIKIPEDIA", prompt.sourceUrl, fetchedAt = System.currentTimeMillis())
        }
        return out
    }

    private suspend fun resolveWikipediaTitle(raw: String): String? {
        val q = URLEncoder.encode(raw.trim(), "UTF-8")
        val body = get("https://en.wikipedia.org/w/api.php?action=query&titles=$q&redirects=1&format=json&formatversion=2") ?: return null
        val root = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val pages = root.obj("query")?.get("pages")?.jsonArray ?: return null
        val page = pages.firstOrNull()?.jsonObject ?: return null
        if (page["missing"] != null) return null
        return page.str("title")
    }

    // ------------------------------------------------------------------ live attention
    private suspend fun fetchPageviews(names: List<String>): Map<String, Long> {
        val result = HashMap<String, Long>()
        val wanted = names.map { it.replace('_', ' ') }.distinct().take(240)
        for (chunk in wanted.chunked(40)) {
            val encoded = URLEncoder.encode(chunk.joinToString("|"), "UTF-8")
            val body = get("https://en.wikipedia.org/w/api.php?action=query&prop=pageviews&pvipdays=30&redirects=1&titles=$encoded&format=json&formatversion=2") ?: continue
            val root = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull() ?: continue
            val pages = root.obj("query")?.get("pages")?.jsonArray ?: continue
            for (element in pages) {
                val page = element as? JsonObject ?: continue
                val title = page.str("title") ?: continue
                val total = page.obj("pageviews")?.values?.sumOf { v ->
                    v.jsonPrimitive.contentOrNull?.toLongOrNull() ?: 0L
                } ?: 0L
                if (total > 0) {
                    result[Normalizer.normalize(title)] = total
                    viewCache[Normalizer.normalize(title)] = total
                }
            }
        }
        return result
    }

    // ------------------------------------------------------------------ data loading
    private suspend fun loadCountries(): List<Country> {
        if (countries.isNotEmpty() && System.currentTimeMillis() - countriesAt < 12L * 60 * 60 * 1000) return countries
        if (countriesFile.exists() && System.currentTimeMillis() - countriesFile.lastModified() < 24L * 60 * 60 * 1000) {
            runCatching {
                val cached = json.decodeFromString<CachedCountries>(countriesFile.readText())
                if (cached.countries.isNotEmpty()) {
                    countries = cached.countries; countriesAt = cached.at; return cached.countries
                }
            }
        }
        val fetched = supervisorScope {
            val atlas = async { get(COUNTRIES_URL) }
            val population = async { get(POPULATION_URL) }
            atlas.await() to population.await()
        }
        val body = fetched.first ?: return countries
        val populations = fetched.second?.let { parsePopulations(it) }.orEmpty()
        if (populations.isEmpty()) return countries
        val parsed = runCatching { parseCountries(body, populations) }.getOrDefault(emptyList())
        if (parsed.isNotEmpty()) {
            countries = parsed
            countriesAt = System.currentTimeMillis()
            runCatching { countriesFile.writeText(json.encodeToString(CachedCountries(countriesAt, parsed))) }
        }
        return parsed
    }

    private fun parsePopulations(body: String): Map<String, Long> {
        val rows = runCatching {
            Json.parseToJsonElement(body).jsonArray.getOrNull(1) as? JsonArray
        }.getOrNull() ?: return emptyMap()
        return rows.mapNotNull { node ->
            val o = node as? JsonObject ?: return@mapNotNull null
            val iso3 = o.str("countryiso3code") ?: return@mapNotNull null
            val population = o.str("value")?.toLongOrNull() ?: return@mapNotNull null
            iso3 to population
        }.toMap()
    }

    private fun parseCountries(body: String, populations: Map<String, Long>): List<Country> {
        val arr = Json.parseToJsonElement(body).jsonArray
        val out = ArrayList<Country>()
        for (el in arr) {
            val o = el as? JsonObject ?: continue
            if (o["unMember"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() != true) continue
            val name = o.obj("name") ?: continue
            val common = name.str("common") ?: continue
            val official = name.str("official") ?: common
            val iso3 = o.str("cca3") ?: continue
            val population = populations[iso3] ?: 0L
            if (population < 30_000L) continue
            val aliases = o.arr("altSpellings")?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
            val capital = o.arr("capital")?.firstOrNull()?.jsonPrimitive?.contentOrNull ?: ""
            val languages = o.obj("languages")?.values?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
            val currencies = o.obj("currencies")?.values?.mapNotNull { it.jsonObject.str("name") } ?: emptyList()
            out += Country(
                common = common,
                official = official,
                aliases = aliases.map { it.replace("’", "'") },
                capital = capital,
                region = o.str("region").orEmpty(),
                subregion = o.str("subregion").orEmpty(),
                population = population,
                currencies = currencies,
                languages = languages,
                landlocked = o["landlocked"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false,
                area = o.str("area")?.toDoubleOrNull() ?: 0.0,
            )
        }
        return out
    }

    private fun get(url: String): String? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Whalion/2.0 (Android; daily reverse-trivia; contact: fleurdeur@users.noreply.github.com)")
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                response.body?.string()
            } else {
                if (response.code == 408 || response.code == 429 || response.code >= 500) {
                    lastNetworkFailure = true
                }
                null
            }
        }
    }.onFailure { lastNetworkFailure = true }.getOrNull()

    private fun setTier(index: Int, total: Int): Int {
        val p = index.toDouble() / total.coerceAtLeast(1)
        return when {
            p < 0.06 -> 6
            p < 0.18 -> 5
            p < 0.42 -> 4
            p < 0.72 -> 3
            else -> 1
        }
    }

    private fun entityTier(views: Long): Int = when {
        views < 0 -> 4
        views < 4_000 -> 6
        views < 14_000 -> 5
        views < 55_000 -> 4
        views < 220_000 -> 3
        else -> 1
    }

    private fun pointsFor(tier: Int): Int = when (tier) {
        1 -> 10; 2 -> 15; 3 -> 30; 4 -> 60; 5 -> 85; 6 -> 100; else -> 10
    }

    private fun cleanText(raw: String): String = raw
        .replace(Regex("<[^>]+>"), " ")
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")
        .replace(Regex("\\s+"), " ").trim()

    private fun articleWord(description: String): String {
        val d = description.lowercase(Locale.ROOT)
        return when {
            listOf("singer", "actor", "actress", "politician", "writer", "author", "artist", "scientist", "athlete", "player", "composer", "director", "poet", "philosopher", "monarch", "emperor", "queen", "king").any { it in d } -> "person"
            "film" in d -> "film"
            "album" in d -> "album"
            "song" in d || "single" in d -> "song"
            "novel" in d || "book" in d -> "book"
            "video game" in d || "game" in d -> "game"
            "band" in d || "musical group" in d -> "band"
            "company" in d || "business" in d || "corporation" in d -> "company"
            "city" in d || "town" in d -> "place"
            "country" in d -> "country"
            "species" in d || "animal" in d || "plant" in d || "fish" in d || "bird" in d -> "species"
            "ship" in d -> "ship"
            "battle" in d || "war" in d || "attack" in d || "disaster" in d || "election" in d -> "event"
            "television" in d || "series" in d -> "series"
            else -> description.lowercase(Locale.ROOT).ifBlank { "subject" }
        }
    }

    private fun letterCount(s: String): Int = s.count { it.isLetter() }

    private fun articleFor(phrase: String): String {
        val clean = phrase.trim().replaceFirstChar { it.uppercase() }
        val vowel = clean.firstOrNull()?.lowercaseChar() in setOf('a', 'e', 'i', 'o', 'u')
        return (if (vowel) "An " else "A ") + clean
    }

    private fun populationLabel(value: Long): String = when {
        value >= 1_000_000_000 -> String.format(Locale.US, "%.1f billion", value / 1_000_000_000.0)
        value >= 1_000_000 -> String.format(Locale.US, "%.1f million", value / 1_000_000.0)
        value >= 1_000 -> String.format(Locale.US, "%d thousand", value / 1_000)
        else -> value.toString()
    }

    private fun digest(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }.take(14)
    }

    private fun JsonObject.obj(name: String): JsonObject? = get(name) as? JsonObject
    private fun JsonObject.arr(name: String): JsonArray? = get(name) as? JsonArray
    private fun JsonObject.str(name: String): String? = get(name)?.jsonPrimitive?.contentOrNull
}
