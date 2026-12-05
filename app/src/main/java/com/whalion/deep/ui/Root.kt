package com.whalion.deep.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.whalion.deep.WhaleViewModel
import com.whalion.deep.audio.Chiptune
import com.whalion.deep.audio.Sfx
import com.whalion.deep.data.DiveMode
import com.whalion.deep.data.PartyPlayer
import com.whalion.deep.data.PartyUi
import com.whalion.deep.data.Profile
import com.whalion.deep.data.Settings
import com.whalion.deep.share.ShareCard
import com.whalion.deep.ui.theme.Abyss
import com.whalion.deep.ui.theme.Coral
import com.whalion.deep.ui.theme.Cream
import com.whalion.deep.ui.theme.Cyan
import com.whalion.deep.ui.theme.DeepWater
import com.whalion.deep.ui.theme.Gold
import com.whalion.deep.ui.theme.KelpLine
import com.whalion.deep.ui.theme.Mist
import com.whalion.deep.ui.theme.SurfaceWater
import com.whalion.deep.ui.theme.WhaleBlue
import com.whalion.deep.ui.theme.WhalionTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun WhaleRoot(vm: WhaleViewModel, launchAction: String?) {
    val state by vm.state.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val dive by vm.dive.collectAsStateWithLifecycle()
    val party by vm.party.collectAsStateWithLifecycle()
    val lan by vm.lan.collectAsStateWithLifecycle()
    val research by vm.research.collectAsStateWithLifecycle()
    val researchBusy by vm.researchBusy.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingAction by remember { mutableStateOf(launchAction) }
    LaunchedEffect(launchAction) {
        if (launchAction != null && launchAction != Intent.ACTION_MAIN) pendingAction = launchAction
    }

    WhalionTheme(profile.settings) {
        CompositionLocalProvider(
            LocalSfx provides { kind -> Chiptune.sfx(kind, profile.settings.sound) },
            LocalHaptics provides profile.settings.haptics,
        ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                when {
                    state.error != null -> ErrorScreen(state.error ?: "Unknown content error", vm::retryBootstrap)
                    !state.ready -> LoadingScreen("Loading the trench…")
                    !profile.tutorialDone -> TutorialScreen(
                        onDone = { vm.markTutorialDone() },
                        onSkip = { vm.markTutorialDone() },
                    )
                    else -> AppNav(
                        vm = vm,
                        profile = profile,
                        genres = state.genres,
                        dive = dive,
                        party = party,
                        lan = lan,
                        research = research,
                        researchBusy = researchBusy,
                        pendingAction = pendingAction,
                        onActionConsumed = { pendingAction = null },
                    )
                }
            }
            LaunchedEffect(state.toast) {
                val message = state.toast
                if (message != null) {
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    vm.clearToast()
                }
            }
            val unlocked = state.newAchievements
            val creature = state.newCreature
            if (unlocked.isNotEmpty() || creature != null) {
                AlertDialog(
                    onDismissRequest = { vm.clearCelebrations() },
                    containerColor = SurfaceWater,
                    title = {
                        Text(
                            if (creature != null && unlocked.isEmpty()) "A NEW RESIDENT" else "NEW ACHIEVEMENTS",
                            style = MaterialTheme.typography.titleMedium,
                            color = Gold,
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (creature != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PixelIcon(creatureIcon(creature.zone), Cyan, size = 34.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(creature.name, style = MaterialTheme.typography.titleSmall, color = Cream)
                                        Text(
                                            "Zone " + creature.zone + " · " + creature.fact,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Mist,
                                        )
                                    }
                                }
                            }
                            unlocked.forEach { achievement ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PixelIcon(achievementIcon(achievement.id), Gold, size = 20.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(achievement.title, style = MaterialTheme.typography.titleSmall, color = Gold)
                                        Text(achievement.blurb, style = MaterialTheme.typography.bodySmall, color = Mist)
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { vm.clearCelebrations() }) { Text("NICE", color = Cyan) }
                    },
                )
            }
        }
        }
    }
}

@Composable
private fun ErrorScreen(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .padding(28.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(SurfaceWater)
                .border(1.dp, Coral.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PixelIcon(PxIcon.WAVE, Cyan, size = 42.dp)
            Spacer(Modifier.height(10.dp))
            Text("The trench is clouded", style = MaterialTheme.typography.titleMedium, color = Cream)
            Spacer(Modifier.height(6.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = Mist, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            ChunkyButton("TRY AGAIN", Modifier.fillMaxWidth(), color = Cyan, onClick = onRetry)
        }
    }
}

@Composable
private fun AppNav(
    vm: WhaleViewModel,
    profile: Profile,
    genres: List<com.whalion.deep.data.Genre>,
    dive: com.whalion.deep.data.DiveUi?,
    party: PartyUi?,
    lan: com.whalion.deep.data.LanUi,
    research: com.whalion.deep.data.ResearchResult?,
    researchBusy: Boolean,
    pendingAction: String?,
    onActionConsumed: () -> Unit,
) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val totalAnswers = vm.answerCount()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val lifecycleOwner = LocalLifecycleOwner.current
    val soundOn = profile.settings.sound
    val diveDay = dive?.dayIndex ?: 0
    DisposableEffect(lifecycleOwner, route, soundOn, diveDay) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (route == "dive") Chiptune.start("whalion-$diveDay", soundOn)
                Lifecycle.Event.ON_STOP -> Chiptune.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (route == "dive") Chiptune.start("whalion-$diveDay", soundOn) else Chiptune.stop()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            Chiptune.stop()
        }
    }
    var researchSeed by rememberSaveable { mutableStateOf("") }

    fun beginDaily() {
        vm.startDaily()
        nav.navigate("dive")
    }

    fun beginPractice(genreId: String) {
        vm.startPractice(genreId)
        nav.navigate("dive")
    }

    LaunchedEffect(pendingAction, profile.tutorialDone) {
        if (pendingAction == null) return@LaunchedEffect
        when (pendingAction) {
            "com.whalion.deep.DAILY" -> beginDaily()
            "com.whalion.deep.UNLIMITED" -> nav.navigate("unlimited")
            "com.whalion.deep.FISHDEX" -> nav.navigate("fishdex")
            else -> {}
        }
        onActionConsumed()
    }

    NavHost(navController = nav, startDestination = "home", modifier = Modifier.fillMaxSize()) {
        composable("home") {
            HomeScreen(
                profile = profile,
                genres = genres,
                personalization = vm.personalization(),
                totalAnswers = totalAnswers,
                onDaily = { beginDaily() },
                onArchive = { nav.navigate("archive") },
                onUnlimited = { nav.navigate("unlimited") },
                onPractice = { genreId -> beginPractice(genreId) },
                onAtlas = { nav.navigate("atlas") },
                onFishDex = { nav.navigate("fishdex") },
                onStats = { nav.navigate("stats") },
                onParty = { nav.navigate("party") },
                onResearch = {
                    researchSeed = ""
                    nav.navigate("research")
                },
                onSettings = { nav.navigate("settings") },
                onToggleSound = {
                    vm.updateSettings { s -> s.copy(sound = !s.sound) }
                },
            )
        }
        composable("dive") {
            val current = dive
            DiveScreen(
                dive = current,
                profile = profile,
                genres = genres,
                onBack = {
                    vm.closeDive()
                    nav.popBackStack()
                },
                onSubmit = vm::submit,
                onNext = vm::nextPrompt,
                onPass = vm::passPrompt,
                onTimeout = vm::timeUp,
                onShare = { d ->
                    scope.launch {
                        val file = withContext(Dispatchers.IO) {
                            ShareCard.render(context, d.depthMeters, d.isPerfect, profile.streak)
                        }
                        if (file != null) {
                            runCatching { ShareCard.share(context, file) }
                                .onFailure { Toast.makeText(context, "Could not open the share sheet.", Toast.LENGTH_LONG).show() }
                        } else {
                            Toast.makeText(context, "Could not draw the dive card.", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onAgain = {
                    val mode = current?.mode
                    when (mode) {
                        DiveMode.ARCHIVE -> current?.dayIndex?.let { vm.startArchive(it) }
                        DiveMode.PRACTICE -> {
                            val genreId = current?.practiceGenre
                            if (genreId.isNullOrBlank()) vm.startUnlimited() else vm.startPractice(genreId)
                        }
                        DiveMode.UNLIMITED -> vm.startUnlimited()
                        else -> vm.startDaily()
                    }
                },
                onTooltipSeen = vm::markTooltipSeen,
                onResearch = { answer ->
                    researchSeed = answer
                    nav.navigate("research")
                },
            )
        }
        composable("research") {
            ResearchScreen(
                profile = profile,
                result = research,
                busy = researchBusy,
                initialQuery = researchSeed,
                onSearch = { query, online -> vm.runResearch(query, online) },
                onBack = { nav.popBackStack() },
            )
        }
        composable("archive") {
            ArchiveScreen(
                profile = profile,
                onBack = { nav.popBackStack() },
                onOpen = { day ->
                    vm.startArchive(day)
                    nav.navigate("dive")
                },
            )
        }
        composable("unlimited") {
            UnlimitedScreen(
                profile = profile,
                genres = genres,
                onBack = { nav.popBackStack() },
                onDive = { difficulty ->
                    when (difficulty) {
                        2 -> vm.startUnlimited(warmup = true)
                        5 -> vm.startUnlimited(difficulty = 5)
                        else -> vm.startUnlimited()
                    }
                    nav.navigate("dive")
                },
                onPractice = { genreId -> beginPractice(genreId) },
            )
        }
        composable("atlas") {
            AtlasScreen(
                profile = profile,
                genres = genres,
                onBack = { nav.popBackStack() },
                onPractice = { genreId -> beginPractice(genreId) },
            )
        }
        composable("fishdex") {
            FishDexScreen(
                profile = profile,
                creatures = vm.state.value.creatures,
                onBack = { nav.popBackStack() },
            )
        }
        composable("stats") {
            StatsScreen(profile = profile, onBack = { nav.popBackStack() })
        }
        composable("party") {
            PartyScreen(
                party = party,
                profile = profile,
                lan = lan,
                onBack = {
                    vm.closeParty()
                    nav.popBackStack()
                },
                onPrepare = { players: List<PartyPlayer>, rounds: Int, endless: Boolean ->
                    vm.prepareParty(players, rounds, endless)
                },
                onStart = { vm.startParty() },
                onHostLan = { name, rounds, endless, bots -> vm.hostLanParty(name, rounds, endless, bots) },
                onStartLan = { vm.startLanParty() },
                onJoinLan = { name, code, address -> vm.joinLanParty(name, code, address) },
                onLeaveLan = { vm.leaveLanParty() },
                onSubmit = vm::submitParty,
                onPass = { vm.passParty() },
                onContinue = { vm.continueParty() },
                onClose = { vm.closeParty() },
            )
        }
        composable("settings") {
            SettingsScreen(
                profile = profile,
                contentVersion = vm.state.value.contentVersion,
                integrityOk = vm.state.value.integrity,
                onBack = { nav.popBackStack() },
                onChange = { next: Settings -> vm.updateSettings { next } },
                onReplayTutorial = { nav.navigate("tutorial") },
                onExport = {
                    val file = vm.exportFile()
                    if (file != null) {
                        shareExport(context, file)
                    } else {
                        Toast.makeText(context, "Export failed.", Toast.LENGTH_LONG).show()
                    }
                },
                onDelete = { vm.deleteEverything() },
            )
        }
        composable("tutorial") {
            TutorialScreen(
                onDone = { nav.popBackStack() },
                onSkip = { nav.popBackStack() },
            )
        }
    }
}


private fun shareExport(context: Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "My Whalion profile")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Whalion profile"))
    }.onFailure {
        Toast.makeText(context, "No app can receive the export.", Toast.LENGTH_LONG).show()
    }
}