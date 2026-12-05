package com.whalion.deep.data

import com.whalion.deep.BuildConfig
import com.whalion.deep.WhaleCrypto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL

/**
 * Signed delta-update contract. The shipped content works offline and leaves
 * CONTENT_BASE_URL empty; when a content server exists this performs a bounded,
 * user-initiated check, verifies the manifest HMAC, and only reports a version.
 * Downloads are intentionally not automatic so the app never uses unbounded data.
 */
object ContentUpdater {
    data class UpdateInfo(val availableVersion: Int, val sha256: String, val bytes: Long, val url: String)

    fun check(currentVersion: Int): Result<UpdateInfo?> = runCatching {
        val base = BuildConfig.CONTENT_BASE_URL
        if (base.isBlank()) return@runCatching null
        val connection = (URL(base.trimEnd('/') + "/manifest.json").openConnection() as HttpURLConnection).apply {
            connectTimeout = 6000
            readTimeout = 6000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (connection.responseCode != 200) return@runCatching null
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            val obj = Json.parseToJsonElement(text) as JsonObject
            val version = obj["contentVersion"]?.jsonPrimitive?.content?.toIntOrNull() ?: return@runCatching null
            val sha = obj["sha256"]?.jsonPrimitive?.content ?: return@runCatching null
            val signature = WhaleCrypto.base64(obj["signature"]?.jsonPrimitive?.content ?: "")
            val expected = WhaleCrypto.manifestSignature(WhaleCrypto.base64(BuildConfig.CONTENT_KEY), version, sha)
            if (!WhaleCrypto.constantTimeEquals(signature, expected)) {
                error("content manifest signature rejected")
            }
            if (version <= currentVersion) return@runCatching null
            UpdateInfo(
                version,
                sha,
                obj["bytes"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L,
                base.trimEnd('/') + "/" + (obj["path"]?.jsonPrimitive?.content ?: "whalion_content.db")
            )
        } finally {
            connection.disconnect()
        }
    }
}
