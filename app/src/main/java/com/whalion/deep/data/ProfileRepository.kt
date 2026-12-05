package com.whalion.deep.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import java.io.File

class ProfileRepository(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("whalion_profile", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }
    private val _profile = MutableStateFlow(load())
    val profile: StateFlow<Profile> = _profile

    private fun load(): Profile {
        val raw = prefs.getString(KEY, null) ?: return Profile()
        return runCatching { json.decodeFromString(Profile.serializer(), raw) }.getOrDefault(Profile())
    }

    @Synchronized
    fun update(transform: (Profile) -> Profile): Profile {
        val next = transform(_profile.value)
        _profile.value = next
        prefs.edit().putString(KEY, json.encodeToString(Profile.serializer(), next)).apply()
        return next
    }

    @Synchronized
    fun replace(profile: Profile) {
        _profile.value = profile
        prefs.edit().putString(KEY, json.encodeToString(Profile.serializer(), profile)).apply()
    }

    fun exportTo(file: File): Boolean = runCatching {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(Profile.serializer(), _profile.value))
        true
    }.getOrDefault(false)

    fun exportJson(): String = json.encodeToString(Profile.serializer(), _profile.value)

    @Synchronized
    fun reset() {
        _profile.value = Profile()
        prefs.edit().clear().apply()
        runCatching { File(app.filesDir, "exports").deleteRecursively() }
    }

    companion object {
        private const val KEY = "profile_v1"
    }
}
