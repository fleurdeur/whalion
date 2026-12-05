package com.whalion.deep.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.min

@Serializable
data class ResearchSnippet(
    val title: String,
    val body: String,
    val url: String,
    val source: String,
)

@Serializable
data class ResearchResult(
    val query: String,
    val local: List<ResearchSnippet> = emptyList(),
    val web: List<ResearchSnippet> = emptyList(),
    val candidates: List<String> = emptyList(),
    val cached: Boolean = false,
    val offline: Boolean = false,
    val tookMs: Long = 0,
    val note: String? = null,
)

@Serializable
private data class CachedResearch(val at: Long, val result: ResearchResult)

/**
 * Local-first research. The bundled library answers instantly; when the player
 * chooses Open Water, a bounded fan-out asks several public sources in parallel
 * and caches the merged result. Nothing here touches scoring or other players.
 */
class ResearchRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val library = LibraryDb(context)
    private val cacheFile = File(context.filesDir, "research_cache.json")
    private val memory = object : LinkedHashMap<String, CachedResearch>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedResearch>?): Boolean = size > 36
    }
    private val client = OkHttpClient.Builder()
        .connectTimeout(1200, TimeUnit.MILLISECONDS)
        .readTimeout(1800, TimeUnit.MILLISECONDS)
        .callTimeout(2300, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun warm() {
        runCatching { library.open() }
        runCatching { loadCache() }
    }

    suspend fun search(raw: String, online: Boolean, genreId: String? = null): ResearchResult = withContext(Dispatchers.IO) {
        val query = raw.trim().take(90)
        if (query.length < 2) return@withContext ResearchResult(query = query, note = "Type at least two characters.")
        val started = System.nanoTime()
        runCatching { library.open() }
        val local = runCatching { library.search(query, 8) }.getOrDefault(emptyList()).map {
            ResearchSnippet(it.title, clean(it.summary, 360), it.url, "DEEP LIBRARY")
        }
        val key = query.lowercase()
        val cached = memory[key]?.takeIf { System.currentTimeMillis() - it.at < 30 * 60 * 1000L }
        if (cached != null) {
            return@withContext cached.result.copy(
                local = local.ifEmpty { cached.result.local },
                cached = true,
                tookMs = (System.nanoTime() - started) / 1_000_000,
            )
        }
        if (!online) {
            return@withContext ResearchResult(
                query = query,
                local = local,
                offline = true,
                tookMs = (System.nanoTime() - started) / 1_000_000,
                note = if (local.isEmpty()) "Open Water is off. Turn it on in Settings, or search a broader word." else null,
            )
        }
        if (!isOnline()) {
            return@withContext ResearchResult(
                query = query,
                local = local,
                offline = true,
                tookMs = (System.nanoTime() - started) / 1_000_000,
                note = "No network. The Deep Library is fully available offline.",
            )
        }
        val outcome = withTimeoutOrNull(2900) { fanOut(query, genreId) } ?: emptyList()
        val remote = outcome.sortedBy { it.order }.flatMap { it.snippets }
        val candidates = outcome.sortedBy { it.order }.flatMap { it.candidates }.distinct().take(10)
        val seen = HashSet<String>()
        val web = remote.filter { seen.add(it.url + "|" + it.title) }.take(12)
        val result = ResearchResult(
            query = query,
            local = local,
            web = web,
            candidates = candidates,
            offline = false,
            tookMs = (System.nanoTime() - started) / 1_000_000,
            note = when {
                web.isEmpty() && outcome.any { !it.ok } -> "The open web did not answer in time. Try a broader phrase."
                outcome.any { !it.ok } -> "Some sources were slow or unreachable; the rest are below."
                else -> null
            },
        )
        memory[key] = CachedResearch(System.currentTimeMillis(), result)
        runCatching { saveCache() }
        result
    }

    private data class SourceOutcome(
        val order: Int,
        val ok: Boolean,
        val snippets: List<ResearchSnippet> = emptyList(),
        val candidates: List<String> = emptyList(),
    )

    private suspend fun fanOut(query: String, genreId: String?): List<SourceOutcome> = supervisorScope {
        val oneWord = query.trim().matches(Regex("[A-Za-z][A-Za-z'’ -]{0,40}")) && !query.contains(' ')
        val tasks = listOf(
            async { wrap(0) { wikipedia(query) } },
            async { wrap(1) { duckDuckGo(query) } },
            async { wrap(2) { datamuse(query) } },
            async { wrap(3) { openLibrary(query) } },
            async { wrap(4) { musicBrainz(query) } },
            async { wrap(5) { internetArchive(query) } },
            async { SourceOutcome(6, true) },
            async { wrap(7) { fandom(query, genreId) } },
            async { if (oneWord) wrap(8) { wiktionary(query) } else SourceOutcome(8, true) },
        )
        tasks.awaitAll()
    }

    private suspend fun wrap(order: Int, block: suspend () -> SourceOutcome): SourceOutcome {
        return withTimeoutOrNull(2100) {
            runCatching { block() }.getOrElse { SourceOutcome(order, false) }
        } ?: SourceOutcome(order, false)
    }

    private suspend fun wikipedia(query: String): SourceOutcome {
        val url = "https://en.wikipedia.org/w/api.php?action=query&generator=search" +
            "&gsrsearch=" + enc(query) + "&gsrlimit=5&prop=extracts&exintro=1&explaintext=1" +
            "&exsentences=3&format=json&formatversion=2&redirects=1"
        val root = getJson(url) ?: return SourceOutcome(0, false)
        val pages = root.obj("query")?.arr("pages") ?: return SourceOutcome(0, true)
        val snippets = pages.mapNotNull { node ->
            val o = node as? JsonObject ?: return@mapNotNull null
            val title = o.str("title") ?: return@mapNotNull null
            val text = o.str("extract").orEmpty().trim()
            if (text.isBlank()) return@mapNotNull null
            ResearchSnippet(title, clean(text, 460), "https://en.wikipedia.org/wiki/" + title.replace(' ', '_'), "WIKIPEDIA")
        }
        return SourceOutcome(0, true, snippets)
    }

    private suspend fun wiktionary(query: String): SourceOutcome {
        val url = "https://en.wiktionary.org/api/rest_v1/page/definition/" + enc(query.replace(' ', '_'))
        val root = getJson(url) ?: return SourceOutcome(8, false)
        val english = root["en"]?.jsonArray ?: return SourceOutcome(8, true)
        val defs = english.flatMap { entry ->
            entry.jsonObject["definitions"]?.jsonArray?.mapNotNull { d ->
                d.jsonObject["definition"]?.jsonPrimitive?.content?.let { stripHtml(it) }
            } ?: emptyList()
        }.filter { it.isNotBlank() }.take(2)
        if (defs.isEmpty()) return SourceOutcome(8, true)
        val snippet = ResearchSnippet(
            query.replaceFirstChar { it.uppercase() },
            defs.joinToString(" "),
            "https://en.wiktionary.org/wiki/" + query.replace(' ', '_'),
            "WIKTIONARY",
        )
        return SourceOutcome(8, true, listOf(snippet))
    }

    private suspend fun duckDuckGo(query: String): SourceOutcome {
        val url = "https://api.duckduckgo.com/?q=" + enc(query) + "&format=json&no_html=1&skip_disambig=1"
        val root = getJson(url) ?: return SourceOutcome(1, false)
        val out = ArrayList<ResearchSnippet>()
        val abstract = root.str("AbstractText").orEmpty().trim()
        if (abstract.isNotBlank()) {
            out.add(ResearchSnippet(root.str("Heading") ?: query, clean(abstract, 420), root.str("AbstractURL") ?: "https://duckduckgo.com/?q=" + enc(query), "DUCKDUCKGO"))
        }
        collectDdgTopics(root.arr("RelatedTopics"), out)
        return SourceOutcome(1, true, out.take(3))
    }

    private fun collectDdgTopics(nodes: List<JsonElement>?, out: MutableList<ResearchSnippet>) {
        nodes?.forEach { node ->
            val o = node as? JsonObject ?: return@forEach
            val text = o.str("Text").orEmpty()
            val link = o.str("FirstURL")
            if (text.isNotBlank() && link != null && out.size < 3) {
                out.add(ResearchSnippet(text.substringBefore(" - ").take(80), clean(text, 300), link, "DUCKDUCKGO"))
            }
            collectDdgTopics(o.arr("Topics"), out)
        }
    }

    private suspend fun datamuse(query: String): SourceOutcome {
        val url = "https://api.datamuse.com/words?ml=" + enc(query) + "&max=10"
        val arr = getJsonArray(url) ?: return SourceOutcome(2, false)
        val words = arr.mapNotNull { (it as? JsonObject)?.str("word") }
            .filter { it.length in 2..36 && it.any { c -> c.isLetter() } }
            .distinct().take(10)
        return SourceOutcome(2, true, candidates = words)
    }

    private suspend fun openLibrary(query: String): SourceOutcome {
        val url = "https://openlibrary.org/search.json?q=" + enc(query) + "&limit=3&fields=title,author_name,first_publish_year,key"
        val root = getJson(url) ?: return SourceOutcome(3, false)
        val docs = root.arr("docs") ?: return SourceOutcome(3, true)
        val snippets = docs.mapNotNull { node ->
            val o = node as? JsonObject ?: return@mapNotNull null
            val title = o.str("title") ?: return@mapNotNull null
            val author = o.arr("author_name")?.firstOrNull()?.jsonPrimitive?.content
            val year = o["first_publish_year"]?.jsonPrimitive?.content
            val key = o.str("key") ?: ("/search?q=" + enc(title))
            ResearchSnippet(
                title,
                listOfNotNull(author?.let { "by " + it }, year?.let { "first published " + it }, "Open Library catalogue record.").joinToString(" · "),
                "https://openlibrary.org" + key,
                "OPEN LIBRARY",
            )
        }
        return SourceOutcome(3, true, snippets)
    }

    private suspend fun musicBrainz(query: String): SourceOutcome {
        val url = "https://musicbrainz.org/ws/2/artist/?query=" + enc(query) + "&fmt=json&limit=3"
        val root = getJson(url) ?: return SourceOutcome(4, false)
        val artists = root.arr("artists") ?: return SourceOutcome(4, true)
        val snippets = artists.mapNotNull { node ->
            val o = node as? JsonObject ?: return@mapNotNull null
            val name = o.str("name") ?: return@mapNotNull null
            val country = o.str("country")
            val type = o.str("type")
            val dis = o.str("disambiguation")
            val body = listOfNotNull(type?.let { "MusicBrainz artist" }, country, dis).joinToString(" · ").ifBlank { "MusicBrainz artist" }
            val id = o.str("id")
            ResearchSnippet(name, body, if (id != null) "https://musicbrainz.org/artist/" + id else "https://musicbrainz.org/", "MUSICBRAINZ")
        }
        return SourceOutcome(4, true, snippets)
    }

    private suspend fun internetArchive(query: String): SourceOutcome {
        val url = "https://archive.org/advancedsearch.php?q=" + enc(query) +
            "&fl[]=identifier&fl[]=title&rows=3&page=1&output=json"
        val root = getJson(url) ?: return SourceOutcome(5, false)
        val docs = root.obj("response")?.arr("docs") ?: return SourceOutcome(5, true)
        val snippets = docs.mapNotNull { node ->
            val o = node as? JsonObject ?: return@mapNotNull null
            val title = o.str("title") ?: o.str("identifier") ?: return@mapNotNull null
            val id = o.str("identifier") ?: return@mapNotNull null
            ResearchSnippet(title, "Internet Archive item · " + id, "https://archive.org/details/" + id, "INTERNET ARCHIVE")
        }
        return SourceOutcome(5, true, snippets)
    }

    private suspend fun fandom(query: String, genreId: String?): SourceOutcome {
        val wiki = fandomWiki(genreId) ?: return SourceOutcome(7, true)
        val url = "https://" + wiki + ".fandom.com/api.php?action=query&list=search&srsearch=" +
            enc(query) + "&srlimit=3&format=json&formatversion=2"
        val root = getJson(url) ?: return SourceOutcome(7, false)
        val results = root.obj("query")?.arr("search") ?: return SourceOutcome(7, true)
        val snippets = results.mapNotNull { node ->
            val o = node as? JsonObject ?: return@mapNotNull null
            val title = o.str("title") ?: return@mapNotNull null
            val snippet = stripHtml(o.str("snippet").orEmpty())
            if (snippet.isBlank()) return@mapNotNull null
            ResearchSnippet(
                title,
                clean(snippet, 300),
                "https://" + wiki + ".fandom.com/wiki/" + title.replace(' ', '_'),
                "FANDOM",
            )
        }
        return SourceOutcome(7, true, snippets)
    }

    private fun fandomWiki(genreId: String?): String? = when (genreId) {
        "starwars" -> "starwars"
        "harry_potter" -> "harrypotter"
        "lotr" -> "lotr"
        "marvel" -> "marvel"
        "dc" -> "dc"
        "zelda" -> "zelda"
        "mario" -> "mario"
        "pokemon" -> "pokemon"
        "minecraft" -> "minecraft"
        "spongebob" -> "spongebob"
        "disney" -> "disney"
        "anime_characters" -> "anime"
        "video_games" -> "gaming"
        "tv_shows" -> "tv"
        "movies" -> "movies"
        "bands", "solo_artists", "albums", "songs" -> "music"
        else -> null
    }

    private suspend fun getJson(url: String): JsonObject? {
        val text = getText(url) ?: return null
        return runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()
    }

    private suspend fun getJsonArray(url: String): JsonArray? {
        val text = getText(url) ?: return null
        return runCatching { json.parseToJsonElement(text) as? JsonArray }.getOrNull()
    }

    private suspend fun getText(url: String): String? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Whalion/1.1 (Android; offline-first research; no tracking)")
            .header("Accept", "application/json")
            .build()
        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.string()
            }
        }.getOrNull()
    }

    private fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun clean(text: String, max: Int): String {
        val one = stripHtml(text).replace(Regex("\\s+"), " ").trim()
        return if (one.length <= max) one else one.take(max).trimEnd() + "…"
    }

    private fun stripHtml(text: String): String = text
        .replace(Regex("<[^>]+>"), " ")
        .replace("&quot;", "\"")
        .replace("&amp;", "&")
        .replace("&#39;", "'")
        .replace("&nbsp;", " ")

    private fun JsonElement.obj(name: String): JsonObject? = (this as? JsonObject)?.get(name) as? JsonObject
    private fun JsonObject.obj(name: String): JsonObject? = get(name) as? JsonObject
    private fun JsonObject.arr(name: String): JsonArray? = get(name) as? JsonArray
    private fun JsonObject.str(name: String): String? = get(name)?.jsonPrimitive?.content

    @Synchronized
    private fun loadCache() {
        if (memory.isNotEmpty() || !cacheFile.exists()) return
        val list = runCatching { json.decodeFromString<List<CachedResearch>>(cacheFile.readText()) }.getOrDefault(emptyList())
        list.sortedByDescending { it.at }.take(36).forEach { memory[it.result.query.lowercase()] = it }
    }

    @Synchronized
    private fun saveCache() {
        val now = System.currentTimeMillis()
        val list = memory.values.filter { now - it.at < 7L * 24 * 60 * 60 * 1000 }.sortedByDescending { it.at }.take(36)
        runCatching { cacheFile.writeText(json.encodeToString<List<CachedResearch>>(list)) }
    }
}