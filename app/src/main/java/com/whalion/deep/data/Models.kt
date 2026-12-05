package com.whalion.deep.data

import kotlinx.serialization.Serializable

data class Genre(
    val id: String,
    val name: String,
    val short: String,
    val color: String,
    val accent: String,
    val subtitle: String,
    val icon: Int,
    val region: String,
    val regionDesc: String,
    val legendary: String,
    val promptCount: Int,
    val subgenreCount: Int,
)

data class Subgenre(val id: String, val genreId: String, val name: String, val promptCount: Int)

@Serializable
data class Prompt(
    val id: String,
    val genreId: String,
    val subgenre: String,
    val text: String,
    val kind: String,
    val target: String,
    val hint: String,
    val validCount: Int,
    val difficulty: Int,
    val isNew: Boolean,
    val live: Boolean = false,
    val source: String = "",
    val sourceUrl: String = "",
)

@Serializable
data class AnswerExample(
    val answer: String,
    val points: Int,
    val tier: Int,
    val fact: String? = null,
)

data class AnswerHit(
    val answer: String,
    val rank: Int,
    val tier: Int,
    val points: Int,
    val gemFact: String?,
    val viaAlias: Boolean,
)

@Serializable
data class RoundReveal(
    val answer: String,
    val tier: Int,
    val points: Int,
    val validCount: Int,
    val top: List<AnswerExample>,
    val gems: List<AnswerExample>,
    val gemFact: String?,
    val source: String? = null,
    val sourceUrl: String? = null,
    val timedOut: Boolean = false,
)

data class Creature(val id: String, val name: String, val zone: Int, val sprite: String, val fact: String)

data class OceanFact(val id: Int, val text: String)

@Serializable
data class DayRecord(
    val day: Int,
    val depth: Int,
    val points: Int,
    val strikes: Int,
    val answered: Int,
    val gems: Int = 0,
    val traps: Int = 0,
    val bestPromptPoints: Int = 0,
)

@Serializable
data class Settings(
    val sound: Boolean = true,
    val haptics: Boolean = true,
    val pixelFont: Boolean = true,
    val dyslexicFont: Boolean = false,
    val notifications: Boolean = true,
    val dataSaver: Boolean = false,
    val personalization: Boolean = true,
    val onlineResearch: Boolean = true,
    val liveQuestions: Boolean = true,
)

@Serializable
data class Profile(
    val version: Int = 1,
    val tutorialDone: Boolean = false,
    val days: Map<Int, DayRecord> = emptyMap(),
    val unlimitedDives: Int = 0,
    val unlimitedBestMeters: Int = 0,
    val unlimitedDepth: Int = 0,
    val totalGuesses: Int = 0,
    val validGuesses: Int = 0,
    val gemsFound: Int = 0,
    val trapsFound: Int = 0,
    val totalDepth: Int = 0,
    val bestDepth: Int = 0,
    val bestStreak: Int = 0,
    val lastPlayedDay: Int = -1,
    val solvedPromptIds: List<String> = emptyList(),
    val seenCreatures: List<String> = emptyList(),
    val achievements: List<String> = emptyList(),
    val partyPlays: Int = 0,
    val questDay: Int = -1,
    val questProgress: Map<String, Int> = emptyMap(),
    val genreSolved: Map<String, Int> = emptyMap(),
    val genreMisses: Map<String, Int> = emptyMap(),
    val todayAnswers: Int = 0,
    val todayGems: Int = 0,
    val todayBestPrompt: Int = 0,
    val todayStrikeFree: Boolean = false,
    val tooltipsSeen: List<String> = emptyList(),
    val settings: Settings = Settings(),
) {
    val streak: Int get() = computeStreak(days, todayIndexCached)
    val accuracy: Float
        get() = if (totalGuesses == 0) 0f else validGuesses.toFloat() / totalGuesses

    companion object {
        @Volatile
        var todayIndexCached: Int = 0
    }
}

fun computeStreak(days: Map<Int, DayRecord>, today: Int): Int {
    fun played(day: Int): Boolean = (days[day]?.answered ?: 0) > 0
    if (days.isEmpty()) return 0
    var cursor = if (played(today)) today else today - 1
    if (!played(cursor)) return 0
    var streak = 0
    while (played(cursor)) {
        streak++
        cursor--
    }
    return streak
}

enum class DiveMode { DAILY, ARCHIVE, UNLIMITED, PRACTICE, PARTY }

data class PromptResult(
    val promptId: String,
    val genreId: String,
    val promptText: String,
    val answer: String,
    val tier: Int,
    val points: Int,
    val validCount: Int,
    val top: List<AnswerExample>,
    val gems: List<AnswerExample>,
    val gemFact: String?,
    val strikesBefore: Int,
    val live: Boolean = false,
)

data class DiveUi(
    val mode: DiveMode = DiveMode.DAILY,
    val dayIndex: Int = 0,
    val prompts: List<Prompt> = emptyList(),
    val index: Int = 0,
    val strikes: Int = 0,
    val points: Int = 0,
    val guesses: Int = 0,
    val results: List<PromptResult> = emptyList(),
    val reveal: RoundReveal? = null,
    val message: String? = null,
    val messageKind: Int = 0,
    val finished: Boolean = false,
    val busy: Boolean = false,
    val practiceGenre: String? = null,
    /** A near-miss the player can confirm before it counts as a guess. */
    val autocorrect: String? = null,
) {
    val current: Prompt? get() = prompts.getOrNull(index)
    val isLive: Boolean get() = prompts.any { it.live }
    val depthMeters: Int get() = points * 10
    val isPerfect: Boolean get() = finished && strikes == 0 && results.size == prompts.size
}

@Serializable
data class PartyPlayer(
    val name: String,
    val id: String = "",
    val bot: Boolean = false,
    val easy: Boolean = true,
    val score: Int = 0,
    val strikes: Int = 0,
    val answered: Int = 0,
)

@Serializable
data class PartyUi(
    val players: List<PartyPlayer> = emptyList(),
    val rounds: Int = 2,
    val round: Int = 1,
    val active: Int = 0,
    val prompts: List<Prompt> = emptyList(),
    val index: Int = 0,
    val reveal: RoundReveal? = null,
    val message: String? = null,
    val finished: Boolean = false,
    val endless: Boolean = false,
    val code: String = "",
    val busy: Boolean = false,
    val started: Boolean = false,
) {
    val current: Prompt? get() = prompts.getOrNull(index)
    val activePlayer: PartyPlayer? get() = players.getOrNull(active)
    val isBotTurn: Boolean get() = activePlayer?.bot == true
}

data class LanUi(
    val hosting: Boolean = false,
    val connected: Boolean = false,
    val code: String? = null,
    val address: String? = null,
    val hostName: String? = null,
    val playerCount: Int = 0,
    val myIndex: Int? = null,
    val discovering: Boolean = false,
    val joining: Boolean = false,
    val error: String? = null,
    val note: String? = null,
) {
    val active: Boolean get() = hosting || connected
}

data class Personalization(
    val suggestedGenre: Genre? = null,
    val warmup: Boolean = false,
    val note: String? = null,
)