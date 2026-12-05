package com.whalion.deep

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.whalion.deep.data.Achievement
import com.whalion.deep.data.LanUi
import com.whalion.deep.data.ResearchRepository
import com.whalion.deep.data.ResearchResult
import com.whalion.deep.data.Achievements
import com.whalion.deep.data.AnswerExample
import com.whalion.deep.data.ContentDb
import com.whalion.deep.data.Creature
import com.whalion.deep.data.DayRecord
import com.whalion.deep.data.DiveMode
import com.whalion.deep.data.DiveUi
import com.whalion.deep.data.Genre
import com.whalion.deep.data.LiveQuestion
import com.whalion.deep.data.LiveQuestionRepository
import com.whalion.deep.data.LiveVerdict
import com.whalion.deep.data.Normalizer
import com.whalion.deep.data.OceanFact
import com.whalion.deep.data.PartyPlayer
import com.whalion.deep.data.PartyUi
import com.whalion.deep.data.Personalization
import com.whalion.deep.data.Personalizer
import com.whalion.deep.data.Profile
import com.whalion.deep.data.ProfileRepository
import com.whalion.deep.data.Prompt
import com.whalion.deep.data.PromptResult
import com.whalion.deep.data.Quests
import com.whalion.deep.data.RoundReveal
import com.whalion.deep.data.Schedule
import com.whalion.deep.data.Settings
import com.whalion.deep.data.computeStreak
import com.whalion.deep.net.LanPartyClient
import com.whalion.deep.net.LanPartyHost
import com.whalion.deep.widget.WhaleWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID
import kotlin.math.max
import kotlin.random.Random

data class WhaleState(
    val ready: Boolean = false,
    val error: String? = null,
    val today: Int = 0,
    val genres: List<Genre> = emptyList(),
    val creatures: List<Creature> = emptyList(),
    val facts: List<OceanFact> = emptyList(),
    val integrity: Boolean = true,
    val newAchievements: List<Achievement> = emptyList(),
    val newCreature: Creature? = null,
    val toast: String? = null,
    val contentVersion: Int = 1,
)

class WhaleViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = ProfileRepository(app)
    private val content = ContentDb(app)
    private val liveRepo = LiveQuestionRepository(app)
    private val liveQuestions = HashMap<String, LiveQuestion>()
    private val _state = MutableStateFlow(WhaleState())
    val state: StateFlow<WhaleState> = _state.asStateFlow()
    private val _dive = MutableStateFlow<DiveUi?>(null)
    val dive: StateFlow<DiveUi?> = _dive.asStateFlow()
    private val _party = MutableStateFlow<PartyUi?>(null)
    val party: StateFlow<PartyUi?> = _party.asStateFlow()
    private val _lan = MutableStateFlow(LanUi())
    val lan: StateFlow<LanUi> = _lan.asStateFlow()
    private var lanHost: LanPartyHost? = null
    private var lanClient: LanPartyClient? = null
    private val partyLock = Any()
    private val researchRepo = ResearchRepository(app)
    private val _research = MutableStateFlow<ResearchResult?>(null)
    val research: StateFlow<ResearchResult?> = _research.asStateFlow()
    private val _researchBusy = MutableStateFlow(false)
    val researchBusy: StateFlow<Boolean> = _researchBusy.asStateFlow()
    val profile: StateFlow<Profile> = repository.profile

    private val seenAnswers = mutableSetOf<String>()
    private var diveCommitted = false
    private var partySeen = mutableSetOf<String>()
    private var recentUnlimited = LinkedHashSet<String>()

    init {
        viewModelScope.launch(Dispatchers.IO) { researchRepo.warm() }
        viewModelScope.launch {
            _party.collectLatest { snapshot ->
                val host = lanHost
                if (host != null && snapshot != null) host.broadcast()
            }
        }
        bootstrap()
    }

    private fun bootstrap() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    content.open()
                    content.genres() to content.creatures()
                }
            }
            result.onSuccess { (genres, creatures) ->
                val today = Schedule.todayIndex()
                Profile.todayIndexCached = today
                resetDailyIfNeeded(today)
                _state.value = WhaleState(
                    ready = true,
                    today = today,
                    genres = genres,
                    creatures = creatures,
                    facts = withContext(Dispatchers.IO) { content.facts() },
                    integrity = content.integrityOk,
                    contentVersion = content.contentVersion,
                )
            }.onFailure { t ->
                _state.value = WhaleState(ready = false, error = t.message ?: "content database error")
            }
        }
    }

    fun retryBootstrap() {
        runCatching { content.close() }
        _state.value = WhaleState()
        bootstrap()
    }

    private fun resetDailyIfNeeded(today: Int) {
        val p = repository.profile.value
        if (p.questDay == today) return
        repository.update {
            it.copy(
                questDay = today,
                questProgress = emptyMap(),
                todayAnswers = 0,
                todayGems = 0,
                todayBestPrompt = 0,
                todayStrikeFree = true,
            )
        }
    }

    fun refreshDay() {
        val today = Schedule.todayIndex()
        if (today != _state.value.today) {
            Profile.todayIndexCached = today
            resetDailyIfNeeded(today)
            _state.update { it.copy(today = today) }
        }
    }

    fun personalization(): Personalization =
        Personalizer.suggest(repository.profile.value, _state.value.genres)

    fun todayRecord(): DayRecord? = repository.profile.value.days[Schedule.todayIndex()]

    fun answerCount(): Int = content.totalAnswers()

    // ------------------------------------------------------------------ diving
    fun startDaily() = startDive(DiveMode.DAILY, Schedule.todayIndex())

    fun startArchive(day: Int) {
        if (!Schedule.isAvailable(day)) return
        startDive(DiveMode.ARCHIVE, day)
    }

    fun startUnlimited(warmup: Boolean = false, difficulty: Int? = null) {
        startDive(
            DiveMode.UNLIMITED,
            Schedule.todayIndex(),
            difficulty = difficulty ?: if (warmup) 2 else null,
            warmup = warmup,
        )
    }

    fun startPractice(genreId: String) {
        startDive(DiveMode.PRACTICE, Schedule.todayIndex(), genreId = genreId)
    }

    private fun startDive(
        mode: DiveMode,
        day: Int,
        genreId: String? = null,
        difficulty: Int? = null,
        warmup: Boolean = false,
    ) {
        if (!_state.value.ready) return
        viewModelScope.launch {
            _dive.value = DiveUi(mode = mode, dayIndex = day, busy = true, practiceGenre = genreId)
            // Every mode is online-first. The static library is now a lifeboat for
            // planes, tunnels and dead Wi-Fi, not the default ocean.
            val wantsLive = _state.value.ready &&
                repository.profile.value.settings.liveQuestions &&
                liveRepo.isOnline()
            val (prompts, liveSet) = withContext(Dispatchers.IO) {
                val staticPrompts = run {
                    val ids = when (mode) {
                        DiveMode.DAILY, DiveMode.ARCHIVE -> content.promptIdsForDay(day)
                        DiveMode.PRACTICE -> content.promptIdsForGenre(genreId ?: "")
                            .shuffled()
                            .take(7)
                        else -> content.randomPromptIds(7, difficulty, emptySet(), recentUnlimited)
                    }
                    ids.mapNotNull { content.prompt(it) }
                }
                var live: List<LiveQuestion> = emptyList()
                if (wantsLive) {
                    live = runCatching {
                        when (mode) {
                            DiveMode.DAILY -> liveRepo.buildKrillionDaily(day).ifEmpty { liveRepo.buildDaily(day) }
                            DiveMode.ARCHIVE -> liveRepo.buildDaily(day)
                            DiveMode.PRACTICE -> liveRepo.buildPractice(genreId ?: "", System.nanoTime())
                            else -> liveRepo.buildUnlimited(System.nanoTime(), recentUnlimited)
                        }
                    }.getOrDefault(emptyList())
                }
                val chosen = if (live.isNotEmpty()) {
                    (live.map { it.prompt } + staticPrompts).distinctBy { it.id }.take(7)
                } else {
                    staticPrompts
                }
                chosen to live
            }
            if (prompts.isEmpty()) {
                _dive.value = null
                _state.update { it.copy(toast = "No prompts available for that dive.") }
                return@launch
            }
            seenAnswers.clear()
            liveQuestions.clear()
            liveSet.forEach { liveQuestions[it.id] = it }
            diveCommitted = false
            if (mode == DiveMode.UNLIMITED) {
                recentUnlimited.addAll(prompts.map { it.id })
                while (recentUnlimited.size > 42) recentUnlimited.remove(recentUnlimited.first())
            }
            _dive.value = DiveUi(
                mode = mode,
                dayIndex = day,
                prompts = prompts,
                practiceGenre = genreId,
            )
            markStarted(mode)
        }
    }

    private fun markStarted(mode: DiveMode) {
        val today = Schedule.todayIndex()
        repository.update { p ->
            val reset = if (p.questDay == today) p else p.copy(
                questDay = today, questProgress = emptyMap(), todayAnswers = 0,
                todayGems = 0, todayBestPrompt = 0, todayStrikeFree = true
            )
            val qp = reset.questProgress.toMutableMap()
            when (mode) {
                DiveMode.UNLIMITED -> qp["unlimited"] = 1
                DiveMode.PRACTICE -> qp["practice"] = 1
                else -> {}
            }
            reset.copy(questProgress = qp)
        }
        refreshWidgets()
    }

    fun submit(raw: String) {
        val d = _dive.value ?: return
        if (d.busy || d.finished || d.reveal != null) return
        val prompt = d.current ?: return
        val norm = Normalizer.normalize(raw)
        if (norm.isBlank()) return
        viewModelScope.launch {
            _dive.value = d.copy(busy = true, message = null)
            val live = liveQuestions[prompt.id]
            if (seenAnswers.contains(norm)) {
                _dive.value = d.copy(
                    busy = false,
                    guesses = d.guesses + 1,
                    autocorrect = null,
                    message = "Already called. Try a different answer — no heart lost.",
                    messageKind = 3,
                )
                return@launch
            }
            val verdict = withContext(Dispatchers.IO) {
                if (live != null) liveRepo.validate(live, raw)
                else LiveVerdict(content.lookup(prompt.id, norm))
            }
            if (verdict.unreachable) {
                _dive.value = d.copy(
                    busy = false,
                    message = "The live current did not answer. No strike — try that one again.",
                    messageKind = 2,
                )
                return@launch
            }
            val hit = verdict.hit
            if (hit == null) {
                val correction = verdict.correction
                if (correction != null) {
                    _dive.value = d.copy(
                        busy = false,
                        guesses = d.guesses + 1,
                        autocorrect = correction,
                        message = "\"" + raw.trim() + "\" → \"" + correction + "\". Press DIVE again to confirm, or edit.",
                        messageKind = 4,
                    )
                    return@launch
                }
                // Krillion lets you keep trying until the fuse burns out. Hearts
                // punish the clock, not curiosity, so a beginner can explore.
                _dive.value = d.copy(
                    busy = false,
                    guesses = d.guesses + 1,
                    autocorrect = null,
                    message = if (live != null) "Not in the live set. Try another — no heart lost."
                    else "Not quite. Try another — no heart lost.",
                    messageKind = 3,
                )
                return@launch
            }
            seenAnswers.add(norm)
            val (top, gems) = withContext(Dispatchers.IO) {
                if (live != null) {
                    liveRepo.topAnswers(live, 3) to liveRepo.gemAnswers(live, 3)
                } else {
                    content.examples(prompt.id, null, 3) to content.gems(prompt.id, 3)
                }
            }
            val reveal = RoundReveal(
                answer = hit.answer,
                tier = hit.tier,
                points = hit.points,
                validCount = live?.answers?.size ?: prompt.validCount,
                top = top.filter { it.answer != hit.answer }.take(3),
                gems = gems.filter { it.answer != hit.answer }.take(3),
                gemFact = hit.gemFact,
                source = prompt.source.takeIf { it.isNotBlank() },
                sourceUrl = prompt.sourceUrl.takeIf { it.isNotBlank() },
            )
            val result = PromptResult(
                promptId = prompt.id,
                genreId = prompt.genreId,
                promptText = prompt.text,
                answer = hit.answer,
                tier = hit.tier,
                points = hit.points,
                validCount = reveal.validCount,
                top = reveal.top,
                gems = reveal.gems,
                gemFact = hit.gemFact,
                strikesBefore = d.strikes,
                live = live != null,
            )
            _dive.value = d.copy(
                busy = false,
                guesses = d.guesses + 1,
                autocorrect = null,
                points = d.points + hit.points,
                results = d.results + result,
                reveal = reveal,
                message = if (hit.tier == 6) "One in a Whalion." else null,
                messageKind = if (hit.tier == 6) 2 else 0,
            )
        }
    }

    fun nextPrompt() {
        val d = _dive.value ?: return
        if (d.reveal == null) return
        if (d.strikes >= 3 || d.index >= d.prompts.lastIndex) {
            completeDive(d.copy(finished = true))
        } else {
            _dive.value = d.copy(index = d.index + 1, reveal = null, message = null, messageKind = 0, autocorrect = null)
        }
    }

    /** Called once by the on-screen 25 second clock. Keeps the answer visible before the dive ends. */
    fun timeUp() {
        val d = _dive.value ?: return
        if (d.busy || d.finished || d.reveal != null) return
        val prompt = d.current ?: return
        viewModelScope.launch {
            _dive.value = missReveal(d, prompt, liveQuestions[prompt.id], "Time. Heart lost.", timedOut = true)
        }
    }

    /** A miss that costs the last heart ends the round but still surfaces a real answer. */
    private suspend fun missReveal(
        d: DiveUi,
        prompt: Prompt,
        live: LiveQuestion?,
        message: String,
        timedOut: Boolean = false,
    ): DiveUi {
        val candidates = withContext(Dispatchers.IO) {
            if (live != null) liveRepo.topAnswers(live, 4) else content.examples(prompt.id, null, 4)
        }
        val answer = candidates.firstOrNull()?.answer ?: prompt.hint.ifBlank { "No answer recorded" }
        val gems = withContext(Dispatchers.IO) {
            if (live != null) liveRepo.gemAnswers(live, 2) else content.gems(prompt.id, 2)
        }
        val reveal = RoundReveal(
            answer = answer,
            tier = 1,
            points = 0,
            validCount = live?.answers?.size ?: prompt.validCount,
            top = candidates.drop(1).take(3),
            gems = gems.filter { it.answer != answer }.take(2),
            gemFact = if (timedOut) "The clock reached zero. One of the live answers is shown above."
            else "That was the last heart. One of the answers is shown above; the dive is done.",
            source = prompt.source.takeIf { it.isNotBlank() },
            sourceUrl = prompt.sourceUrl.takeIf { it.isNotBlank() },
            timedOut = timedOut,
        )
        return d.copy(
            busy = false,
            strikes = d.strikes + 1,
            guesses = d.guesses + 1,
            reveal = reveal,
            message = message,
            messageKind = 1,
            autocorrect = null,
        )
    }

    fun passPrompt() {
        val d = _dive.value ?: return
        if (d.busy || d.finished || d.reveal != null) return
        val strikes = d.strikes + 1
        val next = d.copy(
            strikes = strikes,
            guesses = d.guesses + 1,
            message = if (strikes >= 3) "Out of strikes. The dive ends here." else "Passed. Strike.",
            messageKind = 1,
            autocorrect = null,
        )
        if (strikes >= 3) {
            completeDive(next.copy(finished = true))
        } else if (d.index >= d.prompts.lastIndex) {
            completeDive(next.copy(finished = true))
        } else {
            _dive.value = next.copy(index = d.index + 1, message = null)
        }
    }

    private fun completeDive(d: DiveUi) {
        if (diveCommitted) {
            _dive.value = _dive.value?.copy(finished = true)
            return
        }
        diveCommitted = true
        viewModelScope.launch {
            val results = d.results
            val depth = d.points * 10
            val today = Schedule.todayIndex()
            val gems = results.count { it.tier == 6 }
            val traps = results.count { it.tier == 2 }
            val maxPoints = results.maxOfOrNull { it.points } ?: 0
            val promptGenres = withContext(Dispatchers.IO) {
                results.associate { it.promptId to (content.prompt(it.promptId)?.genreId ?: "") }
            }
            val before = repository.profile.value
            val unlockedCodes = Achievements.evaluate(before)
            val creature = withContext(Dispatchers.IO) { pickCreature(before, depth) }
            val updated = repository.update { p ->
                val record = DayRecord(
                    day = d.dayIndex,
                    depth = depth,
                    points = d.points,
                    strikes = d.strikes,
                    answered = results.size,
                    gems = gems,
                    traps = traps,
                    bestPromptPoints = maxPoints,
                )
                val days = if (d.mode == DiveMode.DAILY || d.mode == DiveMode.ARCHIVE) {
                    val old = p.days[d.dayIndex]
                    if (old == null || depth > old.depth) p.days + (d.dayIndex to record) else p.days
                } else p.days
                val newSolved = results.map { it.promptId }.filterNot { p.solvedPromptIds.contains(it) }
                val solved = (p.solvedPromptIds + newSolved).distinct()
                val genreSolved = p.genreSolved.toMutableMap()
                newSolved.forEach { id ->
                    val g = promptGenres[id]
                    if (!g.isNullOrBlank()) genreSolved[g] = (genreSolved[g] ?: 0) + 1
                }
                val unlimitedDepth = p.unlimitedDepth +
                    if (d.mode == DiveMode.UNLIMITED || d.mode == DiveMode.PRACTICE) depth else 0
                val unlimitedDives = p.unlimitedDives +
                    if (d.mode == DiveMode.UNLIMITED) 1 else 0
                val totalDepth = days.values.sumOf { it.depth } + unlimitedDepth
                val bestDepth = max(p.bestDepth, depth)
                val qp = p.questProgress.toMutableMap()
                if (d.mode == DiveMode.DAILY || d.mode == DiveMode.ARCHIVE) {
                    qp["dive"] = (qp["dive"] ?: 0) + 1
                }
                qp["answers"] = (qp["answers"] ?: 0) + results.size
                if (gems > 0) qp["gem"] = (qp["gem"] ?: 0) + gems
                if (maxPoints >= 300) qp["big"] = 1
                if (d.strikes == 0 && results.isNotEmpty()) qp["clean"] = 1
                val seen = if (creature != null) p.seenCreatures + creature.id else p.seenCreatures
                val withAch = p.copy(achievements = unlockedCodes.distinct())
                val evaluated = Achievements.evaluate(withAch)
                p.copy(
                    days = days,
                    unlimitedDepth = unlimitedDepth,
                    unlimitedDives = unlimitedDives,
                    unlimitedBestMeters = if (d.mode == DiveMode.UNLIMITED) max(p.unlimitedBestMeters, depth) else p.unlimitedBestMeters,
                    totalGuesses = p.totalGuesses + d.guesses,
                    validGuesses = p.validGuesses + results.size,
                    gemsFound = p.gemsFound + gems,
                    trapsFound = p.trapsFound + traps,
                    totalDepth = totalDepth,
                    bestDepth = bestDepth,
                    bestStreak = max(p.bestStreak, computeStreak(days, today)),
                    lastPlayedDay = today,
                    solvedPromptIds = solved,
                    seenCreatures = seen,
                    achievements = evaluated,
                    questProgress = qp,
                    genreSolved = genreSolved,
                    todayAnswers = p.todayAnswers + results.size,
                    todayGems = p.todayGems + gems,
                    todayBestPrompt = max(p.todayBestPrompt, maxPoints),
                    todayStrikeFree = p.todayStrikeFree && d.strikes == 0,
                )
            }
            val newOnes = updated.achievements.filterNot { unlockedCodes.contains(it) }
                .mapNotNull { id -> Achievements.all.firstOrNull { it.id == id } }
            _dive.value = (_dive.value ?: d).copy(finished = true)
            _state.update { it.copy(newAchievements = newOnes, newCreature = creature) }
            refreshWidgets()
            ReminderScheduler.reschedule(getApplication())
        }
    }

    private fun pickCreature(p: Profile, depth: Int): Creature? {
        val all = content.creatures()
        val seen = p.seenCreatures.toSet()
        val lifetime = p.totalDepth + depth
        val maxZone = when {
            lifetime >= 8000 -> 5
            lifetime >= 6000 -> 4
            lifetime >= 4000 -> 3
            lifetime >= 2500 -> 2
            else -> 1
        }
        val eligible = all.filter { it.zone <= maxZone && !seen.contains(it.id) }
        return eligible.randomOrNull()
    }

    fun clearCelebrations() {
        _state.update { it.copy(newAchievements = emptyList(), newCreature = null) }
    }

    fun clearToast() {
        _state.update { it.copy(toast = null) }
    }

    fun closeDive() {
        _dive.value = null
        seenAnswers.clear()
        diveCommitted = false
    }

    // ------------------------------------------------------------------- party
    fun prepareParty(players: List<PartyPlayer>, rounds: Int, endless: Boolean) {
        stopLan()
        _party.value = PartyUi(
            players = players.map { it.copy(score = 0, strikes = 0, answered = 0) },
            rounds = rounds.coerceIn(1, 5),
            endless = endless,
            code = (1000..9999).random().toString(),
            started = false,
        )
    }

    fun startParty() {
        val current = _party.value ?: return
        viewModelScope.launch {
            val (prompts, liveSet) = withContext(Dispatchers.IO) {
                val wantsLive = repository.profile.value.settings.liveQuestions && liveRepo.isOnline()
                val live = if (wantsLive) {
                    runCatching { liveRepo.buildParty(System.nanoTime()) }.getOrDefault(emptyList())
                } else emptyList()
                val static = content.randomPromptIds(7, null, emptySet(), emptySet())
                    .mapNotNull { content.prompt(it) }
                val chosen = (live.map { it.prompt } + static).distinctBy { it.id }.take(7)
                chosen to live
            }
            liveQuestions.clear()
            liveSet.forEach { liveQuestions[it.id] = it }
            partySeen = mutableSetOf()
            _party.value = current.copy(
                prompts = prompts,
                round = 1,
                index = 0,
                active = 0,
                reveal = null,
                message = null,
                finished = false,
                started = true,
            )
            scheduleBotIfNeeded()
        }
    }

    fun submitParty(raw: String) {
        if (lanClient != null) {
            val p = _party.value ?: return
            if (p.busy || p.finished || p.reveal != null) return
            if (p.active != (_lan.value.myIndex ?: return)) return
            _party.value = p.copy(busy = true, message = null)
            lanClient?.submit(raw)
            return
        }
        submitPartyAs(null, raw)
    }

    private fun submitPartyAs(actor: Int?, raw: String) {
        val p = _party.value ?: return
        if (p.busy || p.finished || p.reveal != null) return
        if (actor != null && p.active != actor) return
        val prompt = p.current ?: return
        val player = p.activePlayer ?: return
        val norm = Normalizer.normalize(raw)
        if (norm.isBlank()) return
        viewModelScope.launch {
            _party.value = p.copy(busy = true, message = null)
            if (partySeen.contains(norm)) {
                penalizeParty(p, "Already called. Strike.")
                return@launch
            }
            val live = liveQuestions[prompt.id]
            val verdict = withContext(Dispatchers.IO) {
                if (live != null) liveRepo.validate(live, raw)
                else LiveVerdict(content.lookup(prompt.id, norm))
            }
            if (verdict.unreachable) {
                _party.value = p.copy(busy = false, message = "The live current did not answer. No strike — try again.", reveal = null)
                return@launch
            }
            val hit = verdict.hit
            if (hit == null) {
                penalizeParty(p, "Not in this shoal. Strike.")
                return@launch
            }
            partySeen.add(norm)
            val (top, gems) = withContext(Dispatchers.IO) {
                if (live != null) {
                    liveRepo.topAnswers(live, 3) to liveRepo.gemAnswers(live, 3)
                } else {
                    content.examples(prompt.id, null, 3) to content.gems(prompt.id, 3)
                }
            }
            val reveal = RoundReveal(
                hit.answer, hit.tier, hit.points, live?.answers?.size ?: prompt.validCount,
                top.filter { it.answer != hit.answer }.take(3),
                gems.filter { it.answer != hit.answer }.take(3),
                hit.gemFact,
                source = prompt.source.takeIf { it.isNotBlank() },
                sourceUrl = prompt.sourceUrl.takeIf { it.isNotBlank() },
            )
            val players = p.players.toMutableList()
            players[p.active] = player.copy(
                score = player.score + hit.points,
                answered = player.answered + 1,
            )
            _party.value = p.copy(players = players, busy = false, reveal = reveal, message = null)
        }
    }

    private fun penalizeParty(p: PartyUi, message: String, autoAdvance: Boolean = true) {
        val player = p.activePlayer ?: return
        val strikes = player.strikes + 1
        val players = p.players.toMutableList()
        players[p.active] = player.copy(strikes = strikes)
        val dead = strikes >= 3
        val next = p.copy(players = players, busy = false, message = message)
        _party.value = next
        if (dead && players.count { it.strikes < 3 } <= 1) {
            finishParty(next.copy(finished = true))
            return
        }
        if (dead && autoAdvance) {
            viewModelScope.launch {
                delay(650)
                val after = _party.value ?: return@launch
                if (!after.finished && after.reveal == null) advanceParty(after)
            }
        }
    }

    fun passParty() {
        if (lanClient != null) {
            val p = _party.value ?: return
            if (p.busy || p.finished || p.reveal != null) return
            if (p.active != (_lan.value.myIndex ?: return)) return
            if (p.activePlayer?.bot == true) return
            _party.value = p.copy(busy = true, message = null)
            lanClient?.pass()
            return
        }
        passPartyAs(null)
    }

    private fun passPartyAs(actor: Int?) {
        val p = _party.value ?: return
        if (p.busy || p.finished || p.reveal != null) return
        if (actor != null && p.active != actor) return
        val player = p.activePlayer ?: return
        if (player.bot) return
        viewModelScope.launch {
            val strikes = player.strikes + 1
            val players = p.players.toMutableList()
            players[p.active] = player.copy(strikes = strikes)
            val dead = strikes >= 3
            val next = p.copy(
                players = players,
                busy = false,
                message = if (dead) "Out of strikes. The dive ends here." else "Passed. Strike.",
            )
            _party.value = next
            if (dead && players.count { it.strikes < 3 } <= 1) {
                finishParty(next.copy(finished = true))
                return@launch
            }
            delay(400)
            val after = _party.value ?: return@launch
            if (!after.finished) advanceParty(after)
        }
    }

    fun continueParty() {
        if (lanClient != null) return
        val p = _party.value ?: return
        if (p.finished || p.reveal == null) return
        viewModelScope.launch {
            advanceParty(p)
        }
    }

    private suspend fun advanceParty(p: PartyUi) {
        val alive = p.players.indices.filter { p.players[it].strikes < 3 }
        if (alive.size <= 1 && p.players.size > 1) {
            finishParty(p.copy(finished = true, reveal = null))
            return
        }
        val nextIndex = p.index + 1
        val completedSet = nextIndex >= p.prompts.size
        val roundOver = completedSet && !p.endless
        val nextRound = if (roundOver) p.round + 1 else p.round
        if (roundOver && nextRound > p.rounds) {
            finishParty(p.copy(finished = true, reveal = null))
            return
        }
        val nextPlayers = p.players
        val nextActive = nextAlive(p, p.active, nextPlayers)
        if (nextActive == -1) {
            finishParty(p.copy(finished = true, reveal = null))
            return
        }
        if (nextIndex < p.prompts.size && !roundOver) {
            _party.value = p.copy(
                index = nextIndex, active = nextActive, reveal = null, message = null
            )
        } else {
            val prompts = withContext(Dispatchers.IO) {
                content.randomPromptIds(7, null, emptySet(), partySeen).mapNotNull { content.prompt(it) }
            }
            partySeen.clear()
            _party.value = p.copy(
                prompts = prompts,
                index = 0,
                active = nextActive,
                round = nextRound,
                reveal = null,
                message = null,
            )
        }
        scheduleBotIfNeeded()
    }

    private fun nextAlive(p: PartyUi, from: Int, players: List<PartyPlayer>): Int {
        for (offset in 1..players.size) {
            val idx = (from + offset) % players.size
            if (players[idx].strikes < 3) return idx
        }
        return -1
    }

    private fun scheduleBotIfNeeded() {
        val p = _party.value ?: return
        if (p.finished || p.reveal != null) return
        val player = p.activePlayer ?: return
        if (!player.bot) return
        val prompt = p.current ?: return
        _party.value = p.copy(busy = true)
        viewModelScope.launch {
            delay(1000)
            val options = withContext(Dispatchers.IO) { content.examples(prompt.id, null, if (player.easy) 5 else 14) }
            if (options.isEmpty()) {
                _party.value = p.copy(busy = false)
                return@launch
            }
            val choice = options.random()
            val norm = Normalizer.normalize(choice.answer)
            if (partySeen.contains(norm)) {
                penalizeParty(_party.value ?: p, player.name + " froze. Strike.", autoAdvance = false)
                return@launch
            }
            val hit = withContext(Dispatchers.IO) { content.lookup(prompt.id, norm) }
            if (hit == null) {
                penalizeParty(_party.value ?: p, player.name + " froze. Strike.", autoAdvance = false)
                val afterMiss = _party.value
                if (afterMiss != null && !afterMiss.finished && afterMiss.reveal == null) {
                    delay(700)
                    advanceParty(afterMiss)
                }
                return@launch
            }
            partySeen.add(norm)
            val current = _party.value ?: p
            val players = current.players.toMutableList()
            players[current.active] = players[current.active].copy(
                score = players[current.active].score + hit.points,
                answered = players[current.active].answered + 1,
            )
            val (top, gems) = withContext(Dispatchers.IO) {
                content.examples(prompt.id, null, 3) to content.gems(prompt.id, 3)
            }
            _party.value = current.copy(
                players = players,
                busy = false,
                reveal = RoundReveal(
                    hit.answer, hit.tier, hit.points, prompt.validCount,
                    top.filter { it.answer != hit.answer }.take(3),
                    gems.filter { it.answer != hit.answer }.take(3),
                    hit.gemFact,
                ),
            )
            delay(1600)
            val after = _party.value ?: return@launch
            if (!after.finished && after.reveal != null) advanceParty(after)
        }
    }

    private fun finishParty(p: PartyUi) {
        if (p.finished) return
        _party.value = p.copy(finished = true, reveal = null)
        val unlockedCodes = Achievements.evaluate(repository.profile.value)
        repository.update { profile ->
            val withAch = profile.copy(achievements = unlockedCodes.distinct())
            withAch.copy(partyPlays = withAch.partyPlays + 1, achievements = Achievements.evaluate(withAch))
        }
        refreshWidgets()
    }

    fun closeParty() {
        stopLan()
        _party.value = null
    }

    // --------------------------------------------------------------------- LAN
    fun hostLanParty(hostName: String, rounds: Int, endless: Boolean, bots: Int) {
        stopLan()
        val name = hostName.trim().ifBlank { "Host" }.take(14)
        val hostId = UUID.randomUUID().toString()
        val players = ArrayList<PartyPlayer>()
        players.add(PartyPlayer(name = name, id = hostId))
        repeat(bots.coerceIn(0, 2)) { index ->
            players.add(PartyPlayer(name = "Bot " + (index + 1), id = "bot-" + index, bot = true, easy = true))
        }
        _party.value = PartyUi(
            players = players,
            rounds = rounds.coerceIn(1, 5),
            endless = endless,
            code = (1000..9999).random().toString(),
            started = false,
        )
        val code = _party.value?.code ?: return
        val host = LanPartyHost(
            scope = viewModelScope,
            roomCode = code,
            hostName = name,
            stateProvider = { _party.value },
            onJoin = { clientId, guestName ->
                synchronized(partyLock) {
                    val p = _party.value
                    if (p == null || p.started || p.players.size >= 4) {
                        null
                    } else {
                        val unique = if (p.players.any { it.name.equals(guestName, true) }) guestName + " 2" else guestName
                        val next = p.copy(players = p.players + PartyPlayer(name = unique, id = clientId))
                        _party.value = next
                        next.players.lastIndex
                    }
                }
            },
            onLeave = { index ->
                synchronized(partyLock) {
                    val p = _party.value ?: return@synchronized
                    val next = if (!p.started) {
                        val players = p.players.toMutableList()
                        if (index in players.indices) players.removeAt(index)
                        p.copy(players = players, active = p.active.coerceAtMost((players.size - 1).coerceAtLeast(0)))
                    } else {
                        val players = p.players.toMutableList()
                        if (index in players.indices) {
                            players[index] = players[index].copy(bot = true, easy = true, name = players[index].name + " (away)")
                        }
                        p.copy(players = players)
                    }
                    _party.value = next
                }
                scheduleBotIfNeeded()
            },
            onAction = { index, action, text ->
                viewModelScope.launch {
                    if (action == "submit") submitPartyAs(index, text.orEmpty()) else passPartyAs(index)
                }
            },
            onStatus = { message ->
                _lan.update { it.copy(note = message, error = null) }
            },
        )
        lanHost = host
        if (!host.start()) {
            stopLan()
            _lan.value = LanUi(error = "LAN could not start. Check Wi-Fi and try again.")
            return
        }
        val address = (host.address ?: "this phone") + ":" + host.port
        _lan.value = LanUi(
            hosting = true,
            code = code,
            address = address,
            hostName = name,
            myIndex = 0,
            playerCount = players.size,
            note = "Share room " + code + " or the address " + address + ".",
        )
    }

    fun startLanParty() {
        val p = _party.value ?: return
        if (lanHost == null || p.started || p.players.size < 2) return
        startParty()
    }

    fun joinLanParty(playerName: String, roomCode: String, hostAddress: String = "") {
        stopLan()
        val name = playerName.trim().ifBlank { "Diver" }.take(14)
        val wanted = roomCode.filter { it.isLetterOrDigit() }.take(8)
        if (wanted.length < 4) {
            _lan.value = LanUi(error = "Enter the four-digit room code from the host.")
            return
        }
        _lan.value = LanUi(code = wanted, discovering = true, joining = true, note = "Scanning the local water…")
        viewModelScope.launch {
            val client = LanPartyClient(
                scope = viewModelScope,
                onState = { snapshot, you ->
                    _party.value = snapshot
                    _lan.update { current ->
                        current.copy(
                            connected = true,
                            hosting = false,
                            code = snapshot.code,
                            hostName = snapshot.players.firstOrNull()?.name,
                            myIndex = you,
                            playerCount = snapshot.players.size,
                            discovering = false,
                            joining = false,
                            error = null,
                            note = null,
                        )
                    }
                },
                onClosed = { message ->
                    _lan.update { current ->
                        if (!current.connected && current.joining) current.copy(
                            discovering = false,
                            joining = false,
                            error = message,
                        ) else current.copy(connected = false, error = message)
                    }
                },
            )
            lanClient = client
            val target: Pair<String, Int> = if (hostAddress.isNotBlank()) {
                parseHostAddress(hostAddress) ?: run {
                    lanClient = null
                    client.disconnect()
                    _lan.value = LanUi(code = wanted, error = "That address should look like 192.168.1.24:47821.")
                    return@launch
                }
            } else {
                val room = client.discover(wanted)
                if (room == null) {
                    lanClient = null
                    client.disconnect()
                    _lan.value = LanUi(code = wanted, error = "No room found on this Wi-Fi. Enter the host address shown on the host phone.")
                    return@launch
                }
                room.address to room.port
            }
            _lan.update { it.copy(address = target.first + ":" + target.second, note = "Joining room " + wanted + "…") }
            val ok = client.connect(target.first, target.second, wanted, name)
            if (!ok) {
                lanClient = null
                client.disconnect()
                _lan.update {
                    it.copy(
                        discovering = false,
                        joining = false,
                        connected = false,
                        error = it.error ?: "Could not join the room. Check that both phones are on the same Wi-Fi.",
                    )
                }
            } else {
                _lan.update { it.copy(connected = true, discovering = false, joining = false, error = null, note = null) }
            }
        }
    }

    private fun parseHostAddress(raw: String): Pair<String, Int>? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val pieces = trimmed.split(':')
        val host = pieces.firstOrNull()?.trim().orEmpty()
        if (host.isBlank()) return null
        val port = pieces.getOrNull(1)?.trim()?.toIntOrNull() ?: 47821
        if (port !in 1024..65535) return null
        return host to port
    }

    fun leaveLanParty() {
        stopLan()
        _party.value = null
    }

    private fun stopLan() {
        runCatching { lanHost?.stop() }
        lanHost = null
        runCatching { lanClient?.disconnect() }
        lanClient = null
        _lan.value = LanUi()
    }

    // ---------------------------------------------------------------- research
    fun runResearch(raw: String, useOnlineWeb: Boolean = true) {
        val query = raw.trim().take(90)
        if (query.length < 2) {
            _research.value = ResearchResult(query = query, note = "Type at least two characters.")
            return
        }
        viewModelScope.launch {
            _researchBusy.value = true
            try {
                val result = researchRepo.search(query, useOnlineWeb && profile.value.settings.onlineResearch)
                _research.value = result
            } finally {
                _researchBusy.value = false
            }
        }
    }

    fun clearResearch() {
        _research.value = null
        _researchBusy.value = false
    }

    // ---------------------------------------------------------------- settings
    fun updateSettings(transform: (Settings) -> Settings) {
        repository.update { it.copy(settings = transform(it.settings)) }
        ReminderScheduler.reschedule(getApplication())
        refreshWidgets()
    }

    fun markTutorialDone() {
        repository.update { it.copy(tutorialDone = true) }
    }

    fun replayTutorial() {
        repository.update { it.copy(tutorialDone = false) }
    }

    fun markTooltipSeen(id: String) {
        repository.update { p ->
            if (p.tooltipsSeen.contains(id)) p else p.copy(tooltipsSeen = p.tooltipsSeen + id)
        }
    }

    fun exportFile(): File? {
        val file = File(getApplication<Application>().filesDir, "exports/whalion-export-" + LocalDate.now() + ".json")
        return if (repository.exportTo(file)) file else null
    }

    fun deleteEverything() {
        stopLan()
        repository.reset()
        recentUnlimited.clear()
        _dive.value = null
        _party.value = null
        _state.update {
            it.copy(newAchievements = emptyList(), newCreature = null, toast = "All local data deleted.")
        }
        ReminderScheduler.cancel(getApplication())
        refreshWidgets()
    }

    fun updateToast(text: String?) {
        _state.update { it.copy(toast = text) }
    }

    fun randomFactForToday(): OceanFact? {
        val facts = _state.value.facts
        if (facts.isEmpty()) return null
        return facts[Math.floorMod(_state.value.today, facts.size)]
    }

    private fun refreshWidgets() {
        runCatching { WhaleWidgetProvider.updateAll(getApplication()) }
    }

    override fun onCleared() {
        stopLan()
        content.close()
        super.onCleared()
    }
}