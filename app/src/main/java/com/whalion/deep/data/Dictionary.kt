package com.whalion.deep.data

import android.content.Context

/**
 * A neutral, frequency-ordered English word list used for spelling suggestions.
 * It is deliberately separate from the answer database: suggestions never reveal
 * which answers are valid, they only help with common spelling.
 */
object Dictionary {
    @Volatile private var words: List<String>? = null

    fun load(context: Context): List<String> {
        words?.let { return it }
        val loaded = runCatching {
            context.assets.open("dictionary.txt").bufferedReader().use { it.readLines() }
        }.getOrDefault(emptyList())
        words = loaded
        return loaded
    }

    fun suggest(context: Context, prefix: String, limit: Int = 4): List<String> {
        val p = prefix.trim().lowercase()
        if (p.length < 2) return emptyList()
        return load(context).asSequence()
            .filter { it.startsWith(p) && it.length > p.length }
            .take(limit)
            .toList()
    }
}
