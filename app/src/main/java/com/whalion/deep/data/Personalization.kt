package com.whalion.deep.data

object Personalizer {
    fun suggest(profile: Profile, genres: List<Genre>): Personalization {
        if (!profile.settings.personalization || genres.isEmpty()) return Personalization()
        val played = profile.genreSolved
        val least = genres.minByOrNull { played[it.id] ?: 0 }
        val accuracy = profile.accuracy
        val attempted = profile.validGuesses + profile.totalGuesses
        val warmup = attempted > 0 && accuracy < 0.6f
        val note = when {
            warmup -> "Your answers are landing a little wide. Warm-up picks easier prompts."
            least != null -> "You have barely mapped " + least.short + ". Try a practice dive there."
            else -> null
        }
        return Personalization(
            suggestedGenre = if (least != null && (played[least.id] ?: 0) < 6) least else null,
            warmup = warmup,
            note = note,
        )
    }
}
