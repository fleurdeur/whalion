package com.whalion.deep.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.whalion.deep.BuildConfig
import com.whalion.deep.WhaleCrypto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

class ContentDb(private val context: Context) {
    private var db: SQLiteDatabase? = null
    private var salt: ByteArray = ByteArray(0)
    private var master: ByteArray = ByteArray(0)
    private val metaCache = HashMap<String, String>()
    var integrityOk: Boolean = true
        private set
    var contentVersion: Int = BuildConfig.BUNDLED_CONTENT_VERSION
        private set

    val isOpen: Boolean get() = db != null

    fun open() {
        if (db != null) return
        val target = File(context.filesDir, "content/whalion_content.db")
        target.parentFile?.mkdirs()
        val manifestText = runCatching {
            context.assets.open(MANIFEST).bufferedReader().use { it.readText() }
        }.getOrNull()
        val manifest = runCatching {
            if (manifestText == null) null else Json.parseToJsonElement(manifestText) as? JsonObject
        }.getOrNull()
        val manifestVersion = manifest?.get("contentVersion")?.jsonPrimitive?.content?.toIntOrNull() ?: 1
        val expectedSha = manifest?.get("sha256")?.jsonPrimitive?.content
        val needsCopy = !target.exists() ||
            readStamp(target) != manifestVersion.toString() + ":" + expectedSha ||
            target.length() == 0L
        if (needsCopy) {
            copyAsset(target)
        }
        integrityOk = verifyManifest(manifest, target)
        if (!integrityOk) return
        master = WhaleCrypto.base64(BuildConfig.CONTENT_KEY)
        db = SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY)
        loadMeta()
        contentVersion = metaCache["content_version"]?.toIntOrNull() ?: manifestVersion
        salt = WhaleCrypto.base64(metaCache["answer_salt"] ?: "")
        Schedule.configure(metaCache["launch_date"], metaCache["schedule_days"]?.toIntOrNull())
        Profile.todayIndexCached = Schedule.todayIndex()
    }

    private fun copyAsset(target: File) {
        context.assets.open(DB_ASSET).use { input ->
            FileOutputStream(target).use { out -> input.copyTo(out, 1 shl 16) }
        }
        writeStamp(target)
    }

    private fun stampFile(target: File) = File(target.parentFile, target.name + ".stamp")

    private fun readStamp(target: File): String? =
        runCatching { stampFile(target).readText() }.getOrNull()

    private fun writeStamp(target: File) {
        val manifest = runCatching {
            context.assets.open(MANIFEST).bufferedReader().use { it.readText() }
        }.getOrNull() ?: return
        val obj = runCatching { Json.parseToJsonElement(manifest) as JsonObject }.getOrNull() ?: return
        val v = obj["contentVersion"]?.jsonPrimitive?.content ?: "1"
        val sha = obj["sha256"]?.jsonPrimitive?.content ?: ""
        runCatching { stampFile(target).writeText(v + ":" + sha) }
    }

    private fun verifyManifest(manifest: JsonObject?, target: File): Boolean {
        if (manifest == null) return false
        val version = manifest["contentVersion"]?.jsonPrimitive?.content?.toIntOrNull() ?: return false
        val sha = manifest["sha256"]?.jsonPrimitive?.content ?: return false
        val sig = WhaleCrypto.base64(manifest["signature"]?.jsonPrimitive?.content ?: "")
        val expected = WhaleCrypto.manifestSignature(WhaleCrypto.base64(BuildConfig.CONTENT_KEY), version, sha)
        if (!WhaleCrypto.constantTimeEquals(sig, expected)) return false
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            target.inputStream().use { input ->
                val buf = ByteArray(1 shl 16)
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    digest.update(buf, 0, n)
                }
            }
            digest.digest().joinToString("") { b -> "%02x".format(b) } == sha
        }.getOrDefault(false)
    }

    private fun loadMeta() {
        db?.rawQuery("SELECT key, value FROM meta", null)?.use { c ->
            while (c.moveToNext()) metaCache[c.getString(0)] = c.getString(1)
        }
    }

    fun meta(key: String): String? = metaCache[key]

    private fun requireDb(): SQLiteDatabase = db ?: error("content database is closed")

    fun genres(): List<Genre> {
        val list = ArrayList<Genre>()
        requireDb().rawQuery(
            "SELECT g.id,g.name,g.short,g.color,g.accent,g.subtitle,g.icon,g.region,g.region_desc,g.legendary," +
                "(SELECT COUNT(*) FROM prompts p WHERE p.genre_id=g.id)," +
                "(SELECT COUNT(*) FROM subgenres s WHERE s.genre_id=g.id) FROM genres g ORDER BY g.sort", null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    Genre(
                        c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4),
                        c.getString(5), c.getInt(6), c.getString(7), c.getString(8), c.getString(9),
                        c.getInt(10), c.getInt(11)
                    )
                )
            }
        }
        return list
    }

    fun prompt(id: String): Prompt? {
        requireDb().rawQuery(
            "SELECT p.id,p.genre_id,s.name,p.text,p.kind,p.target,p.hint,p.valid_count,p.difficulty,p.is_new " +
                "FROM prompts p LEFT JOIN subgenres s ON s.id=p.subgenre_id WHERE p.id=?", arrayOf(id)
        ).use { c ->
            if (!c.moveToNext()) return null
            return Prompt(
                c.getString(0), c.getString(1), c.getString(2) ?: "Dive", c.getString(3),
                c.getString(4), c.getString(5) ?: "", c.getString(6) ?: "", c.getInt(7),
                c.getInt(8), c.getInt(9) == 1
            )
        }
    }

    fun promptIdsForDay(day: Int): List<String> {
        val list = ArrayList<String>()
        requireDb().rawQuery("SELECT prompt_id FROM schedule WHERE day=? ORDER BY slot", arrayOf(day.toString())).use { c ->
            while (c.moveToNext()) list.add(c.getString(0))
        }
        return list
    }

    fun allPromptIds(): List<String> {
        val list = ArrayList<String>()
        requireDb().rawQuery("SELECT id FROM prompts ORDER BY id", null).use { c ->
            while (c.moveToNext()) list.add(c.getString(0))
        }
        return list
    }

    fun promptIdsForGenre(genreId: String): List<String> {
        val list = ArrayList<String>()
        requireDb().rawQuery("SELECT id FROM prompts WHERE genre_id=? ORDER BY id", arrayOf(genreId)).use { c ->
            while (c.moveToNext()) list.add(c.getString(0))
        }
        return list
    }

    fun randomPromptIds(count: Int, difficulty: Int?, genres: Set<String>, exclude: Set<String>): List<String> {
        val where = StringBuilder("1=1")
        val args = ArrayList<String>()
        if (difficulty != null) {
            where.append(" AND difficulty<=?")
            args.add(difficulty.toString())
        }
        if (genres.isNotEmpty()) {
            where.append(" AND genre_id IN (")
            where.append(genres.joinToString(",") { "?" })
            genres.forEach { args.add(it) }
            where.append(")")
        }
        val sql = "SELECT id FROM prompts WHERE " + where + " ORDER BY RANDOM() LIMIT 80"
        val candidates = ArrayList<String>()
        requireDb().rawQuery(sql, args.toTypedArray()).use { c ->
            while (c.moveToNext()) candidates.add(c.getString(0))
        }
        val filtered = candidates.filterNot { exclude.contains(it) }.toMutableList()
        if (filtered.size < count) {
            candidates.forEach { if (!filtered.contains(it)) filtered.add(it) }
        }
        return filtered.take(count)
    }

    fun lookup(promptId: String, normalized: String): AnswerHit? {
        if (normalized.isBlank()) return null
        val hash = WhaleCrypto.answerHash(salt, promptId, normalized)
        queryAnswer(promptId, hash, viaAlias = false)?.let { return it }
        var canonical: ByteArray? = null
        requireDb().rawQuery("SELECT canonical_hash FROM aliases WHERE prompt_id=? AND hash=x'" + hash.toHex() + "'", arrayOf(promptId)).use { c ->
            if (c.moveToNext()) canonical = c.getBlob(0)
        }
        val canon = canonical ?: return null
        return queryAnswer(promptId, canon, viaAlias = true)
    }

    private fun queryAnswer(promptId: String, hash: ByteArray, viaAlias: Boolean): AnswerHit? {
        requireDb().rawQuery(
            "SELECT rank,tier,points,enc,iv,gem_fact FROM answers WHERE prompt_id=? AND hash=x'" + hash.toHex() + "'",
            arrayOf(promptId)
        ).use { c ->
            if (!c.moveToNext()) return null
            val text = WhaleCrypto.decrypt(master, promptId, c.getBlob(3), c.getBlob(4)) ?: return null
            return AnswerHit(
                text, c.getInt(0), c.getInt(1), c.getInt(2),
                if (c.isNull(5)) null else c.getString(5), viaAlias
            )
        }
    }

    fun examples(promptId: String, tier: Int? = null, limit: Int = 3): List<AnswerExample> {
        val where = if (tier != null) " AND tier=" + tier else ""
        val list = ArrayList<AnswerExample>()
        requireDb().rawQuery(
            "SELECT enc,iv,points,tier,gem_fact FROM answers WHERE prompt_id=?" + where + " ORDER BY rank LIMIT ?",
            arrayOf(promptId, limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val text = WhaleCrypto.decrypt(master, promptId, c.getBlob(0), c.getBlob(1)) ?: continue
                list.add(AnswerExample(text, c.getInt(2), c.getInt(3), if (c.isNull(4)) null else c.getString(4)))
            }
        }
        return list
    }

    fun gems(promptId: String, limit: Int = 3): List<AnswerExample> = examples(promptId, 6, limit)

    fun creatures(): List<Creature> {
        val list = ArrayList<Creature>()
        requireDb().rawQuery("SELECT id,name,zone,sprite,fact FROM creatures ORDER BY zone,name", null).use { c ->
            while (c.moveToNext()) list.add(Creature(c.getString(0), c.getString(1), c.getInt(2), c.getString(3), c.getString(4)))
        }
        return list
    }

    fun facts(): List<OceanFact> {
        val list = ArrayList<OceanFact>()
        requireDb().rawQuery("SELECT id,text FROM facts ORDER BY id", null).use { c ->
            while (c.moveToNext()) list.add(OceanFact(c.getInt(0), c.getString(1)))
        }
        return list
    }

    fun totalAnswers(): Int = metaCache["answer_count"]?.toIntOrNull() ?: 0

    fun close() {
        db?.close()
        db = null
    }

    companion object {
        private const val DB_ASSET = "whalion_content.db"
        private const val MANIFEST = "content_manifest.json"
    }

private fun ByteArray.toHex(): String = joinToString("") { b ->
    val v = b.toInt() and 0xff
    val hex = Integer.toHexString(v)
    if (hex.length == 1) "0" + hex else hex
}
}