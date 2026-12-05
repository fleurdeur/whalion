package com.whalion.deep.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.whalion.deep.BuildConfig
import java.io.File
import java.io.FileOutputStream

data class LibraryArticle(
    val title: String,
    val summary: String,
    val url: String,
    val genre: String?,
    val subgenre: String?,
)

/**
 * Bundled reference corpus. It never contributes to scoring: it is a searchable,
 * offline field guide used for research and post-answer learning cards.
 */
class LibraryDb(private val context: Context) {
    private var db: SQLiteDatabase? = null
    var integrityOk: Boolean = true
        private set

    val isOpen: Boolean get() = db != null

    fun open() {
        if (db != null) return
        val target = File(context.filesDir, "content/whalion_library.db")
        target.parentFile?.mkdirs()
        val stamp = File(target.parentFile, target.name + ".stamp")
        val wanted = BuildConfig.BUNDLED_CONTENT_VERSION.toString()
        val needsCopy = !target.exists() || target.length() == 0L ||
            runCatching { stamp.readText() }.getOrNull() != wanted
        if (needsCopy) {
            val copied = runCatching {
                context.assets.open(LIBRARY_ASSET).use { input ->
                    FileOutputStream(target).use { out -> input.copyTo(out, 1 shl 16) }
                }
                stamp.writeText(wanted)
                true
            }.getOrDefault(false)
            integrityOk = copied
            if (!copied) return
        }
        db = runCatching {
            SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY)
        }.getOrNull()
        integrityOk = db != null
    }

    fun search(raw: String, limit: Int = 12): List<LibraryArticle> {
        val q = raw.trim()
        if (q.length < 2) return emptyList()
        val database = db ?: return emptyList()
        val tokens = q.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }.take(6)
        if (tokens.isEmpty()) return emptyList()
        val fts = tokens.joinToString(" ") { it.replace("\"", "") + "*" }
        val results = runCatching {
            val out = ArrayList<LibraryArticle>()
            database.rawQuery(
                "SELECT a.title, a.summary, a.url, a.genre, a.subgenre FROM articles_fts f " +
                    "JOIN articles a ON a.id = f.rowid WHERE articles_fts MATCH ? " +
                    "ORDER BY bm25(articles_fts, 4.0, 1.0) LIMIT ?",
                arrayOf(fts, limit.toString()),
            ).use { c ->
                while (c.moveToNext()) {
                    out.add(LibraryArticle(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4)))
                }
            }
            out
        }.getOrDefault(emptyList())
        if (results.isNotEmpty()) return results
        val like = "%" + q.replace("%", "").replace("_", "") + "%"
        return runCatching {
            val out = ArrayList<LibraryArticle>()
            database.rawQuery(
                "SELECT title, summary, url, genre, subgenre FROM articles " +
                    "WHERE title LIKE ? OR summary LIKE ? LIMIT ?",
                arrayOf(like, like, limit.toString()),
            ).use { c ->
                while (c.moveToNext()) {
                    out.add(LibraryArticle(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4)))
                }
            }
            out
        }.getOrDefault(emptyList())
    }

    fun articleFor(raw: String): LibraryArticle? {
        val exact = db ?: return null
        return runCatching {
            exact.rawQuery(
                "SELECT title, summary, url, genre, subgenre FROM articles WHERE norm_title = ? LIMIT 1",
                arrayOf(Normalizer.normalize(raw)),
            ).use { c ->
                if (c.moveToFirst()) LibraryArticle(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4)) else null
            }
        }.getOrNull() ?: search(raw, 1).firstOrNull()
    }

    fun close() {
        db?.close()
        db = null
    }

    companion object {
        private const val LIBRARY_ASSET = "whalion_library.db"
    }
}
