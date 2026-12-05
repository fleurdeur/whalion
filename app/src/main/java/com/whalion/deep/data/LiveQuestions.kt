package com.whalion.deep.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.whalion.deep.data.Schedule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
import java.util.concurrent.ConcurrentHashMap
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
    val nameLetter: String? = null,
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
 * A broad, Krillion-style prompt. The answer set is a real Wikipedia category,
 * not a clue about one obscure article, so a beginner can always name something.
 */
private data class CategoryPrompt(
    val category: String,
    val text: String,
    val genreId: String,
    val exclude: Set<String> = emptySet(),
    val block: Set<String> = emptySet(),
    val listPage: String? = null,
    val seed: List<String> = emptyList(),
)

private val CategoryPrompts = listOf(
    CategoryPrompt("Coffee drinks", "Name a coffee drink.", "food",
        exclude = setOf("coffee", "drink", "caffeine"),
        block = setOf("list of", "coffeehouse", "cafe", "company", "brand"),
        listPage = "List of coffee drinks"),
    CategoryPrompt("Cat breeds", "Name a cat breed.", "nature",
        exclude = setOf("cat", "cat breed", "breed"),
        block = setOf("list of", "experimental"),
        listPage = "List of cat breeds"),
    CategoryPrompt("Board games", "Name a board game.", "games",
        exclude = setOf("board game", "game"),
        block = setOf("list of", "glossary", "publisher", "designer", "convention", "award", "magazine"),
        listPage = "List of board games"),
    CategoryPrompt("Gemstones", "Name a gemstone.", "nature",
        exclude = setOf("gemstone", "gem", "mineral"),
        block = setOf("list of", "gemology"),
        listPage = "List of gemstones by species"),
    CategoryPrompt("Spices", "Name a spice.", "food",
        exclude = setOf("spice", "herb", "condiment"),
        block = setOf("list of", "spice trade"),
        listPage = "List of culinary herbs and spices"),
    CategoryPrompt("Ice cream brands", "Name an ice cream brand.", "food",
        exclude = setOf("ice cream", "brand", "ice cream brand"),
        block = setOf("list of", "affogato", "baked alaska", "banana split", "float", "gelato", "sundae", "milkshake")),
    CategoryPrompt("Chemical elements", "Name a chemical element.", "science",
        exclude = setOf("chemical element", "element", "periodic table", "chemical symbol"),
        block = setOf("list of", "isotope", "compound", "abundance", "symbol", "atomic number", "atomic mass"),
        listPage = "List of chemical elements"),
    CategoryPrompt("DreamWorks Animation films", "Name a DreamWorks Animation film.", "movies",
        exclude = setOf("dreamworks animation", "dreamworks", "film"),
        block = setOf("list of")),
    CategoryPrompt("Music genres", "Name a music genre.", "music",
        exclude = setOf("music genre", "music", "genre"),
        block = setOf("list of", "microgenre", "absolute music", "music theory", "musicology",
            "music of", "music by", "music industry", "music festival", "music award", "music chart",
            "music magazine", "music critic", "music historian"),
        listPage = "List of music genres and styles"),
    CategoryPrompt("Flowers", "Name a flower.", "nature",
        exclude = setOf("flower", "blossom", "plant", "botany"),
        block = setOf("list of", "aestivation", "forage", "pollination", "inflorescence"),
        seed = listOf(
            "Rose", "Tulip", "Daffodil", "Sunflower", "Lavender", "Orchid", "Daisy", "Lily",
            "Hydrangea", "Peony", "Marigold", "Iris", "Jasmine", "Hibiscus", "Poppy", "Begonia",
            "Azalea", "Camellia", "Magnolia", "Wisteria", "Dahlia", "Chrysanthemum", "Geranium",
            "Petunia", "Snapdragon", "Foxglove", "Bluebell", "Crocus", "Hyacinth", "Aster",
            "Zinnia", "Cosmos", "Lupine", "Delphinium", "Ranunculus", "Anemone", "Freesia",
            "Gardenia", "Protea", "Bird of paradise", "Lotus", "Water lily", "Cherry blossom",
        )),
    CategoryPrompt("Trees", "Name a tree.", "nature",
        exclude = setOf("tree", "plants", "forest"),
        block = setOf("list of", "ansi"),
        seed = listOf(
            "Oak", "Pine", "Maple", "Birch", "Willow", "Cedar", "Spruce", "Fir", "Elm", "Ash",
            "Beech", "Poplar", "Aspen", "Redwood", "Sequoia", "Baobab", "Banyan", "Palm",
            "Olive", "Cypress", "Dogwood", "Sycamore", "Walnut", "Chestnut", "Hickory",
            "Alder", "Larch", "Juniper", "Eucalyptus", "Acacia", "Teak", "Mahogany", "Mangrove",
            "Magnolia", "Hawthorn", "Rowan", "Yew", "Hemlock", "Cottonwood", "Pepper tree",
        ),
        listPage = "List of tree genera"),
    CategoryPrompt("Vegetables", "Name a vegetable.", "food",
        exclude = setOf("vegetable", "plant", "food"),
        block = setOf("list of", "vegetarianism"),
        listPage = "List of vegetables"),
    CategoryPrompt("Musical instruments", "Name a musical instrument.", "music",
        exclude = setOf("musical instrument", "instrument", "music"),
        block = setOf("list of", "recording studio", "acoustic resonance", "manufacturer", "company",
            "brand", "museum", "collection"),
        listPage = "List of musical instruments"),
    CategoryPrompt("Tops (clothing)", "Name a type of top.", "everyday",
        exclude = setOf("clothing", "fashion", "garment", "top"),
        block = setOf("list of", "cloth modeling", "fabrik", "company", "brand", "manufacturer", "retailer", "uniform")),
    CategoryPrompt("Pasta", "Name a type of pasta.", "food",
        exclude = setOf("pasta", "noodle", "food"),
        block = setOf("list of", "al dente", "pasta dish", "noodle", "filled pasta"),
        listPage = "List of pasta"),
    CategoryPrompt("Fairy tales", "Name a fairy tale.", "lit",
        exclude = setOf("fairy tale", "folklore", "story"),
        block = setOf("list of", "scholar", "collector", "illustrator"),
        listPage = "List of fairy tales"),
    CategoryPrompt("Dances", "Name a dance.", "music",
        exclude = setOf("dance", "dancing"),
        block = setOf("list of", "erotic", "dance company", "dance troupe", "dance festival",
            "dance competition", "dance school", "dance music"),
        listPage = "List of dances"),
    CategoryPrompt("Art movements", "Name an art movement.", "art",
        exclude = setOf("art movement", "art"),
        block = setOf("list of", "art museum", "art gallery", "art school", "art history",
            "art critic", "art dealer", "art theft", "art of", "art in", "art by"),
        listPage = "List of art movements"),
    CategoryPrompt("Anime series", "Name an anime series.", "anime",
        exclude = setOf("anime", "anime series", "list of anime series by episode count"),
        block = setOf("list of", "manga", "musical", "film", "video game", "novel", "soundtrack", "album"),
        listPage = "List of anime series by episode count"),
    CategoryPrompt("Writing systems", "Name a writing system.", "lang",
        exclude = setOf("writing system", "writing", "orthography"),
        block = setOf("list of", "allograph", "asemic", "isbn", "issn", "doi", "identifier",
            "unicode", "encoding", "markup", "font", "keyboard", "catalog", "library", "standard"),
        listPage = "List of writing systems",
        seed = listOf(
            "Latin alphabet", "Cyrillic script", "Arabic script", "Devanagari", "Greek alphabet",
            "Hebrew alphabet", "Chinese characters", "Hangul", "Thai script", "Ge'ez script",
            "Armenian alphabet", "Georgian scripts", "Bengali alphabet", "Tamil script",
            "Telugu script", "Kannada script", "Malayalam script", "Gujarati script",
            "Gurmukhi", "Burmese script", "Khmer script", "Lao script", "Tibetan script",
            "Mongolian script", "Cherokee syllabary", "Braille",
        )),
    CategoryPrompt("Ball games", "Name a sport played with a ball.", "sports",
        exclude = setOf("ball game", "ball", "sport"),
        block = setOf("list of", "angleball"),
        listPage = "List of ball games"),
    CategoryPrompt("Historical eras", "Name a historical era.", "hist",
        exclude = setOf("historical era", "era", "periodization"),
        block = setOf("list of", "historiography"),
        listPage = "List of time periods"),
    CategoryPrompt("American YouTubers", "Name an American YouTuber.", "celeb",
        exclude = setOf("youtuber", "list of youtubers"),
        block = setOf("list of", "shooting", "murder", "crime")),
    CategoryPrompt("Social networking services", "Name a social network.", "internet",
        exclude = setOf("social networking service", "social network", "social media"),
        block = setOf("list of", "comparison", "privacy", "criticism", "regulation", "censorship",
            "addiction", "use by", "timeline", "history", "law", "litigation", "activism",
            "research", "harassment", "moderation", "verification", "issues", "protocol", "account",
            "application", "software", "website"),
        listPage = "List of social networking services"),
    CategoryPrompt("Video game franchises", "Name a video game series.", "games",
        exclude = setOf("video game", "video game series", "game"),
        block = setOf("list of"),
        listPage = "List of video game franchises"),
    CategoryPrompt("HBO original programming", "Name an HBO original series.", "tv",
        exclude = setOf("hbo", "television show", "television series", "tv series", "television"),
        block = setOf("list of", "episode", "season", "film", "documentary", "special", "television",
            "network", "channel"),
        listPage = "List of HBO original programming"),
    CategoryPrompt("Netflix original programming", "Name a Netflix original series.", "tv",
        exclude = setOf("netflix", "television show", "television series", "tv series", "television"),
        block = setOf("list of", "episode", "season", "film", "documentary", "special", "television",
            "network", "channel"),
        listPage = "List of Netflix original programming"),
    CategoryPrompt("Programming languages", "Name a programming language.", "tech",
        exclude = setOf("programming language", "programming", "language"),
        block = setOf("list of", "comparison", "timeline", "history of"),
        listPage = "List of programming languages"),
)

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
    private val viewCache = ConcurrentHashMap<String, Long>()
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
        // A new cache name retires the old entity-clue generation immediately.
        val cache = File(context.filesDir, "live_daily_v4_$day.json")
        if (cache.exists() && System.currentTimeMillis() - cache.lastModified() < 18L * 60 * 60 * 1000) {
            runCatching { json.decodeFromString<List<LiveQuestion>>(cache.readText()) }
                .getOrNull()?.takeIf { it.size == 7 }?.let { return@withContext it }
        }
        if (!isOnline()) return@withContext emptyList()
        val seed = ("whalion-live-" + day).hashCode().toLong()
        val built = assemble(seed, genreId = null, wanted = 7, recent = emptySet(), categoryCount = 5)
        if (built.size == 7) {
            runCatching { cache.writeText(json.encodeToString(built)) }
            lastBuildNote = "7 prompts assembled live from Wikipedia categories and the Country Atlas"
        }
        built
    }

    suspend fun buildUnlimited(seed: Long, recent: Set<String> = emptySet()): List<LiveQuestion> = withContext(Dispatchers.IO) {
        if (!isOnline()) return@withContext emptyList()
        val built = assemble(seed, genreId = null, wanted = 7, recent = recent, categoryCount = 5)
        if (built.size == 7) lastBuildNote = "Fresh live set · ${built.joinToString(", ") { it.source }.split(", ").distinct().joinToString(" + ")}"
        built
    }

    /**
     * Practice used to be the one static pocket left. It now asks the same live
     * current, narrowed to the chosen region when a category exists for it.
     */
    suspend fun buildPractice(genreId: String, seed: Long): List<LiveQuestion> = withContext(Dispatchers.IO) {
        if (!isOnline()) return@withContext emptyList()
        assemble(seed, genreId = genreId, wanted = 7, recent = emptySet(), categoryCount = 7, countries = genreId == "geo")
    }

    /** Puffer Party gets the same broad, beginner-friendly live sets as the solo dive. */
    suspend fun buildParty(seed: Long): List<LiveQuestion> = withContext(Dispatchers.IO) {
        if (!isOnline()) return@withContext emptyList()
        val built = assemble(seed, genreId = null, wanted = 7, recent = emptySet(), categoryCount = 7, countries = false)
        if (built.size == 7) lastBuildNote = "Party set assembled live from Wikipedia categories"
        built
    }

    private suspend fun assemble(
        seed: Long,
        genreId: String?,
        wanted: Int,
        recent: Set<String>,
        categoryCount: Int,
        countries: Boolean = true,
    ): List<LiveQuestion> {
        val built = withTimeoutOrNull(16_000) {
            supervisorScope {
                val categoryJob = if (categoryCount > 0 && genreId != "geo") {
                    async { categoryQuestions(categoryCount, seed + 13, genreId, recent) }
                } else null
                val countryJob = if (countries) async { loadCountries() } else null
                val categories = categoryJob?.await().orEmpty()
                val pool = countryJob?.await().orEmpty()
                val out = ArrayList<LiveQuestion>(categories)
                if (out.size < wanted && countries) {
                    out += simpleCountryQuestions(pool, wanted - out.size, seed + 37, genreId ?: "geo", recent)
                }
                // If a narrow genre has no matching live category, a broad category
                // still beats dropping the player into static trivia.
                if (out.size < wanted) {
                    out += categoryQuestions(wanted - out.size, seed + 71, genreId = null, recent = recent)
                }
                enrich(out).distinctBy { it.prompt.text }.take(wanted)
            }
        } ?: emptyList()
        return built
    }

    private suspend fun enrich(questions: List<LiveQuestion>): List<LiveQuestion> {
        if (questions.isEmpty()) return questions
        // Round-robin across prompts so one huge category cannot starve the
        // others of pageview data (and therefore of depth tiers).
        val names = LinkedHashSet<String>()
        var rank = 0
        while (names.size < 700) {
            var added = false
            for (question in questions) {
                val answer = question.answers.getOrNull(rank) ?: continue
                if (names.add(answer.name)) added = true
                if (names.size >= 700) break
            }
            if (!added) break
            rank += 1
        }
        // Attention is the rarity signal, just as it is on Krillion: a household
        // name should be Plankton, a specialist answer should sink to the trench.
        val views = withTimeoutOrNull(7_000) { fetchPageviews(names) }.orEmpty()
        return questions.map { q ->
            val withViews = q.answers.map { a ->
                a.copy(views = views[Normalizer.normalize(a.name)] ?: a.views)
            }
            val withTiers = when (q.kind) {
                "set" -> {
                    val n = withViews.size.coerceAtLeast(1)
                    withViews.sortedByDescending { it.population }
                        .mapIndexed { i, a -> a.copy(tier = countryTier(i, n)) }
                }
                "category" -> withViews.sortedByDescending { it.views }
                    .map { a -> a.copy(tier = entityTier(a.views)) }
                else -> withViews.map { a -> a.copy(tier = entityTier(a.views)) }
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
        // Categories are generous: a valid alternate spelling is resolved through
        // Wikipedia redirects, then matched back into the live set. No obscure
        // riddle, no "guess the article" dead end.
        if (question.kind == "category") {
            if (!isOnline()) return@withContext LiveVerdict(null, unreachable = true)
            lastNetworkFailure = false
            val resolved = resolveWikipediaTitle(raw)
            if (resolved != null) {
                val canonical = Normalizer.normalize(resolved)
                val hit = question.answers.firstOrNull { answer ->
                    Normalizer.normalize(answer.name) == canonical ||
                        answer.aliases.any { Normalizer.normalize(it) == canonical }
                }
                if (hit != null) {
                    return@withContext LiveVerdict(
                        AnswerHit(
                            answer = hit.name,
                            rank = question.answers.indexOf(hit),
                            tier = hit.tier.coerceIn(1, 6),
                            points = pointsFor(hit.tier),
                            gemFact = "Matched through a Wikipedia redirect. It counts.",
                            viaAlias = true,
                        )
                    )
                }
            }
            return@withContext LiveVerdict(null, unreachable = lastNetworkFailure)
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
    /**
     * One plain clause, not a two-clause riddle. "Name a country in Europe" is a
     * warm-up; "find a landlocked country whose capital starts with B and whose
     * population is under 3 million" belongs in a puzzle book, not a 25 second dive.
     */
    private fun simpleCountryQuestions(
        pool: List<Country>,
        wanted: Int,
        seed: Long,
        genreId: String = "geo",
        recent: Set<String> = emptySet(),
    ): List<LiveQuestion> {
        if (wanted <= 0 || pool.isEmpty()) return emptyList()
        val rng = Random(seed)
        data class Candidate(val text: String, val constraint: CountryConstraint, val matches: List<Country>)

        val candidates = ArrayList<Candidate>()
        fun add(text: String, constraint: CountryConstraint, matches: List<Country>) {
            if (matches.size in 8..140) candidates += Candidate(text, constraint, matches)
        }

        pool.groupBy { it.region }.filterValues { it.size >= 8 }.forEach { (region, list) ->
            val place = if (region == "Americas") "the Americas" else region
            add("Name a country in $place.", CountryConstraint(region = region), list)
        }
        pool.filter { it.subregion.isNotBlank() }.groupBy { it.subregion }
            .filterValues { it.size >= 8 }.forEach { (subregion, list) ->
                add("Name a country in $subregion.", CountryConstraint(subregion = subregion), list)
            }
        pool.groupBy { it.common.first().uppercaseChar() }
            .filter { (letter, list) -> letter in 'A'..'Z' && list.size >= 8 }
            .forEach { (letter, list) ->
                add("Name a country that starts with the letter $letter.",
                    CountryConstraint(nameLetter = letter.toString()),
                    list.filter { it.common.first().uppercaseChar() == letter })
            }
        pool.filter { it.capital.isNotBlank() }.groupBy { it.capital.first().uppercaseChar() }
            .filter { (letter, list) -> letter in 'A'..'Z' && list.size >= 8 }
            .forEach { (letter, list) ->
                add("Name a country whose capital starts with $letter.",
                    CountryConstraint(capitalLetter = letter.toString()),
                    list)
            }
        pool.flatMap { country -> country.languages.map { it to country } }
            .groupBy { it.first }.filterValues { it.size >= 8 }
            .forEach { (language, pairs) ->
                add("Name a country where $language is an official language.",
                    CountryConstraint(language = language),
                    pairs.map { it.second })
            }
        pool.flatMap { country -> country.currencies.map { it to country } }
            .groupBy { it.first }.filterValues { it.size >= 8 }
            .forEach { (currency, pairs) ->
                add("Name a country that uses the $currency.",
                    CountryConstraint(currency = currency),
                    pairs.map { it.second })
            }
        add("Name a landlocked country.", CountryConstraint(landlocked = true), pool.filter { it.landlocked })
        add("Name a country with a coastline.", CountryConstraint(landlocked = false), pool.filter { !it.landlocked })

        listOf(50_000_000L, 20_000_000L, 5_000_000L).forEach { cut ->
            val above = pool.filter { it.population >= cut }
            val below = pool.filter { it.population < cut }
            add("Name a country with more than ${populationLabel(cut)} people.",
                CountryConstraint(minPopulation = cut), above)
            add("Name a country with fewer than ${populationLabel(cut)} people.",
                CountryConstraint(maxPopulation = cut), below)
        }

        val chosen = ArrayList<Candidate>()
        val prompts = HashSet<String>()
        for (candidate in candidates.shuffled(rng)) {
            if (!prompts.add(candidate.text)) continue
            chosen += candidate
            if (chosen.size >= wanted) break
        }
        return chosen.mapIndexedNotNull { index, candidate ->
            val valid = candidate.matches
                .map { country ->
                    LiveAnswer(
                        name = country.common,
                        aliases = (listOf(country.common, country.official) + country.aliases).distinct()
                            .filter { it.length >= 3 },
                        population = country.population,
                    )
                }
                .sortedByDescending { it.population }
                .distinctBy { Normalizer.normalize(it.name) }
            val id = "live-country-" + digest(candidate.text)
            if (recent.contains(id)) return@mapIndexedNotNull null
            val prompt = Prompt(
                id = id,
                genreId = genreId,
                subgenre = "LIVE ATLAS",
                text = candidate.text,
                kind = "live_country",
                target = "",
                hint = "Any valid country counts. Rarer answers sink deeper.",
                validCount = valid.size,
                difficulty = 1,
                isNew = true,
                live = true,
                source = "COUNTRY ATLAS",
                sourceUrl = "https://github.com/mledoze/countries",
            )
            LiveQuestion(
                id = id,
                prompt = prompt,
                answers = valid,
                kind = "set",
                source = "COUNTRY ATLAS",
                sourceUrl = "https://github.com/mledoze/countries",
                constraint = candidate.constraint,
                fetchedAt = System.currentTimeMillis(),
            )
        }
    }

    // ------------------------------------------------------------------ live categories
    private suspend fun categoryQuestions(
        wanted: Int,
        seed: Long,
        genreId: String?,
        recent: Set<String>,
    ): List<LiveQuestion> {
        if (wanted <= 0) return emptyList()
        val rng = Random(seed)
        val exact = CategoryPrompts.filter { genreId.isNullOrBlank() || it.genreId == genreId }
        val fallback = CategoryPrompts.filter { !exact.contains(it) }
        val chosen = (exact.shuffled(rng) + fallback.shuffled(rng))
            .distinctBy { it.category }
            .take((wanted + 4).coerceAtMost(CategoryPrompts.size))
        if (chosen.isEmpty()) return emptyList()
        // Wikimedia asks clients to be gentle. Three at a time is plenty and
        // keeps a first dive well clear of the rate limiter.
        val fetched = chosen.chunked(3).flatMap { chunk ->
            supervisorScope {
                chunk.map { definition -> async { definition to categoryTitles(definition) } }.awaitAll()
            }
        }
        val out = ArrayList<LiveQuestion>()
        for ((definition, titles) in fetched) {
            if (out.size >= wanted) break
            val answers = ArrayList<LiveAnswer>()
            val seen = HashSet<String>()
            for (title in titles) {
                if (!categoryTitleOk(definition, title)) continue
                val base = title.substringBefore(" (").trim().trimEnd(',', '.')
                if (base.length !in 2..64) continue
                val norm = Normalizer.normalize(base)
                if (norm.length < 2 || !seen.add(norm)) continue
                val aliases = listOf(
                    title, base,
                    title.replace("&", "and"), base.replace("&", "and"),
                    title.replace(" and ", " & "), base.replace(" and ", " & "),
                ).map { it.trim() }.distinct().filter { it.length >= 3 }
                answers += LiveAnswer(name = base, aliases = aliases, tier = 4)
            }
            if (answers.size < 10) continue
            // A list page is often alphabetical. Shuffle before enrichment so a
            // 700-title pageview budget samples the whole category, not just A–M.
            val ordered = answers.shuffled(rng)
            val id = "live-category-" + digest(definition.category)
            if (recent.contains(id)) continue
            val fromList = definition.listPage != null
            val sourceUrl = if (fromList) {
                "https://en.wikipedia.org/wiki/" + URLEncoder.encode(definition.listPage!!.replace(' ', '_'), "UTF-8")
            } else {
                "https://en.wikipedia.org/wiki/Category:" +
                    URLEncoder.encode(definition.category.replace(' ', '_'), "UTF-8")
            }
            val sourceName = if (fromList) "WIKIPEDIA LIST" else "WIKIPEDIA CATEGORIES"
            val prompt = Prompt(
                id = id,
                genreId = if (genreId.isNullOrBlank()) "live" else genreId,
                subgenre = if (fromList) "LIVE LIST" else "LIVE CATEGORY",
                text = definition.text,
                kind = "live_category",
                target = "",
                hint = "Name any answer that fits. Rarer answers sink deeper.",
                validCount = ordered.size,
                difficulty = 1,
                isNew = true,
                live = true,
                source = sourceName,
                sourceUrl = sourceUrl,
            )
            out += LiveQuestion(
                id = id,
                prompt = prompt,
                answers = ordered,
                kind = "category",
                source = sourceName,
                sourceUrl = sourceUrl,
                fetchedAt = System.currentTimeMillis(),
            )
        }
        return out
    }

    private suspend fun categoryTitles(definition: CategoryPrompt): List<String> {
        val live = definition.listPage?.let { fetchListLinks(it, definition) }.orEmpty()
            .ifEmpty { fetchCategoryMembers(definition.category) }
        return (definition.seed + live).distinct()
    }

    private suspend fun fetchListLinks(page: String, definition: CategoryPrompt): List<String> {
        val encoded = URLEncoder.encode(page, "UTF-8")
        val url = "https://en.wikipedia.org/w/api.php?action=parse&page=$encoded" +
            "&prop=links&redirects=1&format=json&formatversion=2"
        val body = get(url) ?: return emptyList()
        return runCatching {
            Json.parseToJsonElement(body).jsonObject.obj("parse")?.get("links")?.jsonArray
                ?.mapNotNull { item ->
                    val obj = item as? JsonObject ?: return@mapNotNull null
                    if (obj["ns"]?.jsonPrimitive?.intOrNull != 0) return@mapNotNull null
                    obj.str("title")
                }
                ?.filter { categoryTitleOk(definition, it) }
                ?.distinct()
                ?.take(1_200)
                ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private suspend fun fetchCategoryMembers(category: String): List<String> {
        val encoded = URLEncoder.encode("Category:$category", "UTF-8")
        val url = "https://en.wikipedia.org/w/api.php?action=query&list=categorymembers" +
            "&cmtitle=$encoded&cmlimit=500&cmtype=page&cmnamespace=0&format=json&formatversion=2"
        val body = get(url) ?: return emptyList()
        return runCatching {
            Json.parseToJsonElement(body).jsonObject.obj("query")?.get("categorymembers")?.jsonArray
                ?.mapNotNull { (it as? JsonObject)?.str("title") }
                ?: emptyList()
        }.getOrDefault(emptyList())
    }

    private fun categoryTitleOk(definition: CategoryPrompt, title: String): Boolean {
        val lower = title.lowercase(Locale.ROOT)
        if (lower.length !in 2..90) return false
        if (listOf("list of", "lists of", "outline of", "index of", "timeline of",
                "glossary", "category:", "portal:", "template:", "wikipedia:", "draft:").any { lower.startsWith(it) }) return false
        if ("disambiguation" in lower) return false
        if (Normalizer.normalize(title) in definition.exclude) return false
        if (definition.block.any { it in lower }) return false
        if (lower.endsWith(" stub")) return false
        return true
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
        nameLetter = a.nameLetter ?: b.nameLetter,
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
            (constraint.capitalLetter == null || hit.capital.startsWith(constraint.capitalLetter, true)) &&
            (constraint.nameLetter == null || hit.common.startsWith(constraint.nameLetter, true))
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
    private suspend fun fetchPageviews(names: Collection<String>): Map<String, Long> {
        val wanted = names.map { it.replace('_', ' ') }.distinct().take(700)
        val unknown = wanted.filter { viewCache[Normalizer.normalize(it)] == null }
        if (unknown.isNotEmpty()) {
            // Four small chunks at a time: 14 parallel calls trip Wikimedia's
            // rate limiter on a cold cache, and a limiter is not a fair way to
            // lose a prompt.
            val parts = unknown.chunked(50).chunked(4).flatMap { wave ->
                supervisorScope {
                    wave.map { chunk -> async { fetchPageviewChunk(chunk) } }.awaitAll()
                }
            }
            parts.forEach { part -> part.forEach { (key, value) -> viewCache[key] = value } }
        }
        return wanted.mapNotNull { name ->
            viewCache[Normalizer.normalize(name)]?.let { Normalizer.normalize(name) to it }
        }.toMap()
    }

    private suspend fun fetchPageviewChunk(chunk: List<String>): Map<String, Long> {
        val encoded = URLEncoder.encode(chunk.joinToString("|"), "UTF-8")
        val body = get("https://en.wikipedia.org/w/api.php?action=query&prop=pageviews&pvipdays=30&redirects=1&titles=$encoded&format=json&formatversion=2")
            ?: return emptyMap()
        val root = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return emptyMap()
        val result = HashMap<String, Long>()
        val pages = root.obj("query")?.get("pages")?.jsonArray ?: return emptyMap()
        for (element in pages) {
            val page = element as? JsonObject ?: continue
            val title = page.str("title") ?: continue
            val total = page.obj("pageviews")?.values?.sumOf { v ->
                v.jsonPrimitive.contentOrNull?.toLongOrNull() ?: 0L
            } ?: 0L
            if (total > 0) result[Normalizer.normalize(title)] = total
        }
        // Redirects let "Labrador" inherit the attention of "Labrador Retriever".
        root.obj("query")?.arr("redirects")?.forEach { redirect ->
            val obj = redirect as? JsonObject ?: return@forEach
            val from = obj.str("from") ?: return@forEach
            val to = obj.str("to") ?: return@forEach
            result[Normalizer.normalize(to)]?.let { result[Normalizer.normalize(from)] = it }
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

    private fun countryTier(index: Int, total: Int): Int {
        val p = index.toDouble() / total.coerceAtLeast(1)
        return when {
            p < 0.06 -> 1
            p < 0.16 -> 2
            p < 0.36 -> 3
            p < 0.64 -> 4
            p < 0.85 -> 5
            else -> 6
        }
    }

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
