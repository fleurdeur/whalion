package com.whalion.deep.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whalion.deep.audio.Chiptune
import com.whalion.deep.audio.Sfx
import com.whalion.deep.data.AnswerExample
import com.whalion.deep.data.Dictionary
import com.whalion.deep.data.DiveMode
import com.whalion.deep.data.DiveUi
import com.whalion.deep.data.Genre
import com.whalion.deep.data.Profile
import com.whalion.deep.data.PromptResult
import com.whalion.deep.data.RoundReveal
import com.whalion.deep.ui.theme.Abyss
import com.whalion.deep.ui.theme.Coral
import com.whalion.deep.ui.theme.Cream
import com.whalion.deep.ui.theme.Cyan
import com.whalion.deep.ui.theme.DeepWater
import com.whalion.deep.ui.theme.Gold
import com.whalion.deep.ui.theme.KelpLine
import com.whalion.deep.ui.theme.Mist
import com.whalion.deep.ui.theme.SeaGreen
import com.whalion.deep.ui.theme.SurfaceWater
import com.whalion.deep.ui.theme.Trench
import com.whalion.deep.ui.theme.Violet
import com.whalion.deep.ui.theme.WhaleBlue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

private const val PromptSeconds = 25

@Composable
fun DiveScreen(
    dive: DiveUi?,
    profile: Profile,
    genres: List<Genre>,
    onBack: () -> Unit,
    onSubmit: (String) -> Unit,
    onNext: () -> Unit,
    onPass: () -> Unit,
    onTimeout: () -> Unit,
    onShare: (DiveUi) -> Unit,
    onAgain: () -> Unit,
    onTooltipSeen: (String) -> Unit,
    onResearch: (String) -> Unit,
) {
    if (dive == null) {
        LoadingScreen("Finding the current…")
        return
    }
    if (dive.prompts.isEmpty()) {
        LoadingScreen(if (dive.busy) "Reading the live current…" else "No current found.")
        return
    }
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val sound = profile.settings.sound
    val genre = genres.firstOrNull { it.id == dive.current?.genreId }
    var input by rememberSaveable { mutableStateOf("") }
    var confirmExit by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf(emptyList<String>()) }
    val reveal = dive.reveal
    LaunchedEffect(dive.autocorrect) {
        val fixed = dive.autocorrect ?: return@LaunchedEffect
        input = fixed
        suggestions = emptyList()
    }
    val correcting = dive.autocorrect != null && input.trim().equals(dive.autocorrect, ignoreCase = true)
    val prompt = dive.current
    var remaining by remember(prompt?.id) { mutableIntStateOf(PromptSeconds) }
    var plunging by remember(prompt?.id) { mutableStateOf(false) }
    val plungeProgress by animateFloatAsState(
        if (plunging) 1f else 0f,
        tween(240, easing = FastOutSlowInEasing),
        label = "plunge-screen",
    )
    var lastStrikes by remember { mutableIntStateOf(dive.strikes) }
    var heartShock by remember { mutableIntStateOf(0) }
    var showHeartShock by remember { mutableStateOf(false) }

    BackHandler(enabled = !dive.finished) { confirmExit = true }
    LaunchedEffect(prompt?.id) { remaining = PromptSeconds }
    LaunchedEffect(dive.index, reveal) {
        if (reveal != null) input = ""
    }
    LaunchedEffect(input, reveal) {
        suggestions = if (reveal == null && input.trim().length >= 2) {
            withContext(Dispatchers.IO) { Dictionary.suggest(context, input) }
        } else emptyList()
    }
    LaunchedEffect(Unit) { Chiptune.sfx(Sfx.DIVE, sound) }
    LaunchedEffect(plunging) {
        if (plunging) {
            delay(620)
            plunging = false
        }
    }
    LaunchedEffect(dive.strikes) {
        if (dive.strikes > lastStrikes) heartShock += 1
        lastStrikes = dive.strikes
    }
    LaunchedEffect(heartShock) {
        if (heartShock > 0) {
            showHeartShock = true
            delay(840)
            showHeartShock = false
        }
    }
    LaunchedEffect(dive.message, dive.strikes) {
        if (dive.message != null && dive.messageKind == 1) {
            Chiptune.sfx(Sfx.HEART, sound)
            if (profile.settings.haptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    LaunchedEffect(dive.message, dive.guesses) {
        when (dive.messageKind) {
            3 -> {
                Chiptune.sfx(Sfx.WRONG, sound)
                if (profile.settings.haptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            4 -> Chiptune.sfx(Sfx.CLICK, sound)
        }
    }
    // The clock survives a validation round-trip; it only resets on a new prompt.
    LaunchedEffect(prompt?.id, reveal == null, dive.busy) {
        if (reveal != null || dive.busy) return@LaunchedEffect
        while (remaining > 0) {
            delay(1000)
            remaining -= 1
            if (remaining in 1..3) Chiptune.sfx(Sfx.TICK, sound)
            if (remaining == 0) {
                Chiptune.sfx(Sfx.TIME, sound)
                onTimeout()
            }
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                input = spoken
                plunging = true
                onSubmit(spoken)
            }
        }
    }

    fun speak() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say your answer")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            voiceLauncher.launch(intent)
        } catch (t: ActivityNotFoundException) {
            Toast.makeText(context, "No voice input app is available on this device.", Toast.LENGTH_LONG).show()
        }
    }

    if (dive.finished) {
        ResultsScreen(
            dive = dive,
            onShare = { onShare(dive) },
            onAgain = onAgain,
            onBack = onBack,
        )
        return
    }

    OceanBackdrop(
        modifier = Modifier.fillMaxSize(),
        animate = !profile.settings.dataSaver,
        depthFraction = (dive.points / 7000f).coerceIn(0f, 0.9f),
    ) {
        Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = plungeProgress * 20.dp.toPx()
                    scaleX = 1f - plungeProgress * 0.018f
                    scaleY = 1f - plungeProgress * 0.018f
                    alpha = 1f - plungeProgress * 0.05f
                },
        ) {
            DiveHud(
                dive = dive,
                onExit = { confirmExit = true },
            )
            AnimatedVisibility(
                visible = dive.message != null,
                enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
            ) {
                val color = when (dive.messageKind) {
                    2, 4 -> Gold
                    3 -> Cyan
                    else -> Coral
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                        .clip(CutCornerShape(6.dp))
                        .background(color.copy(alpha = 0.14f))
                        .border(1.dp, color.copy(alpha = 0.45f), CutCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PixelIcon(
                        when (dive.messageKind) {
                            2 -> PxIcon.GEM
                            3, 4 -> PxIcon.SPARKLE
                            else -> PxIcon.HEART_CRACKED
                        },
                        color,
                        size = 15.dp,
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        dive.message ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = color,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = reveal == null,
                    enter = fadeIn(tween(260)) + slideInVertically(tween(320)) { it / 12 },
                    exit = fadeOut(tween(160)) + slideOutVertically(tween(220)) { -it / 10 },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    QuestionStage(
                        dive = dive,
                        genre = genre,
                        showTip = !profile.tooltipsSeen.contains("dive_input"),
                        onDismissTip = { onTooltipSeen("dive_input") },
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = reveal != null,
                    enter = fadeIn(tween(360)) + slideInVertically(tween(440)) { it / 8 },
                    exit = fadeOut(tween(160)),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (reveal != null) {
                        DescentScene(
                            dive = dive,
                            reveal = reveal,
                            isLast = dive.index >= dive.prompts.lastIndex || dive.strikes >= 3,
                            sound = sound,
                            onNext = onNext,
                            onResearch = { onResearch(reveal.answer) },
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = reveal == null,
                enter = fadeIn(tween(260)) + slideInVertically(tween(340)) { it / 3 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(220)) { it / 3 },
            ) {
                AnswerDock(
                    input = input,
                    onInput = { input = it.take(80) },
                    busy = dive.busy,
                    animate = !profile.settings.dataSaver,
                    remaining = remaining,
                    suggestions = suggestions,
                    autocorrect = dive.autocorrect,
                    correcting = correcting,
                    onSuggestion = { input = it },
                    onSubmit = {
                        if (input.isNotBlank() && !dive.busy) {
                            plunging = true
                            onSubmit(input)
                        }
                    },
                    onSpeak = { speak() },
                    onPass = onPass,
                )
            }
        }
        PlungeVeil(plungeProgress)
        AnimatedVisibility(
            visible = showHeartShock,
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.55f, animationSpec = tween(220)),
            exit = fadeOut(tween(260)),
        ) {
            HeartLossBurst()
        }
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Surface now?", style = MaterialTheme.typography.titleMedium, color = Cream) },
            text = {
                Text(
                    "Unfinished dives are not saved. Your daily best stays untouched.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Mist,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmExit = false; onBack() }) {
                    Text("SURFACE", color = Coral)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false }) { Text("KEEP DIVING", color = Cyan) }
            },
            containerColor = SurfaceWater,
            shape = CutCornerShape(10.dp),
        )
    }
}

@Composable
private fun PlungeVeil(progress: Float) {
    if (progress <= 0.001f) return
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, Cyan.copy(alpha = 0.06f * progress), Abyss.copy(alpha = 0.13f * progress)),
            ),
        )
        // Speed lines sell the drop without a full-screen cut.
        for (i in 0 until 15) {
            val x = (i + 0.5f) / 15f * w
            val start = ((i * 0.37f + progress * 0.35f) % 1f) * h
            val length = (34f + (i % 4) * 16f) * progress
            drawLine(
                Cyan.copy(alpha = 0.11f * progress),
                Offset(x, start),
                Offset(x, start + length),
                strokeWidth = 2f,
                cap = StrokeCap.Round,
            )
        }
        drawCircle(
            Cyan.copy(alpha = 0.08f * progress),
            radius = w * 0.24f * progress,
            center = Offset(w / 2f, h * 0.56f),
            style = Stroke(3f),
        )
    }
}

@Composable
private fun HeartLossBurst() {
    Box(
        Modifier
            .fillMaxSize()
            .background(Coral.copy(alpha = 0.07f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PixelIcon(PxIcon.HEART_CRACKED, Coral, size = 82.dp)
            Spacer(Modifier.height(4.dp))
            Text("-1 LIFE", style = MaterialTheme.typography.titleMedium, color = Coral)
        }
    }
}

@Composable
private fun DiveHud(dive: DiveUi, onExit: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelIconButton(PxIcon.CLOSE, "Leave dive", onExit, size = 38)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("DEPTH ", style = MaterialTheme.typography.labelSmall, color = Mist)
                    Text(
                        NumberFormat.getIntegerInstance(Locale.US).format(dive.points * 10) + "m",
                        style = MaterialTheme.typography.labelMedium,
                        color = Cyan,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "PROMPT " + (dive.index + 1) + " OF " + dive.prompts.size,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (dive.isLive) Gold else Mist,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                StrikeHearts(dive.strikes, showLabel = false)
                Spacer(Modifier.height(4.dp))
                Text(
                    dive.points.toString() + " PTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = Gold,
                )
            }
        }
        DepthRail(dive.points)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dive.prompts.forEachIndexed { index, _ ->
                val active = index == dive.index
                Box(
                    Modifier
                        .size(if (active) 7.dp else 5.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                active -> Gold
                                index < dive.index -> Cyan.copy(alpha = 0.8f)
                                else -> Trench
                            },
                        )
                        .border(1.dp, if (active) Gold else KelpLine.copy(alpha = 0.55f), CircleShape),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                dive.prompts.size.toString() + " PROMPTS · ONE CURRENT",
                style = MaterialTheme.typography.labelSmall,
                color = Mist.copy(alpha = 0.55f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DepthRail(points: Int) {
    val fraction = (points / 7000f).coerceIn(0f, 1f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(Trench)
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Cyan, WhaleBlue, Violet)))
        )
    }
}

@Composable
private fun QuestionStage(
    dive: DiveUi,
    genre: Genre?,
    showTip: Boolean,
    onDismissTip: () -> Unit,
) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
    ) {
        val scroll = rememberScrollState()
        Column(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .verticalScroll(scroll),
        ) {
            if (showTip) {
                TipCard(
                    title = "HOW A DIVE WORKS",
                    body = "Type any valid answer before the clock empties. Wrong guesses are free — keep trying. A heart drops only when the clock runs out or you pass. Rarer answers sink deeper.",
                    onDismiss = onDismissTip,
                )
                Spacer(Modifier.height(10.dp))
            }
            PromptCard(dive, genre)
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun AnswerDock(
    input: String,
    onInput: (String) -> Unit,
    busy: Boolean,
    animate: Boolean,
    remaining: Int,
    suggestions: List<String>,
    autocorrect: String?,
    correcting: Boolean,
    onSuggestion: (String) -> Unit,
    onSubmit: () -> Unit,
    onSpeak: () -> Unit,
    onPass: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        AnimatedVisibility(
            visible = correcting,
            enter = fadeIn(tween(140)) + expandVertically(tween(180)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 7.dp)
                    .clip(CutCornerShape(5.dp))
                    .background(Gold.copy(alpha = 0.14f))
                    .border(1.dp, Gold.copy(alpha = 0.55f), CutCornerShape(5.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PixelIcon(PxIcon.SPARKLE, Gold, size = 13.dp)
                Spacer(Modifier.width(7.dp))
                Text(
                    "AUTOCORRECTED TO " + autocorrect.orEmpty().uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Gold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "CONFIRM",
                    style = MaterialTheme.typography.labelSmall,
                    color = Cyan,
                )
            }
        }
        TimerRail(remaining)
        Spacer(Modifier.height(7.dp))
        if (suggestions.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                suggestions.take(5).forEach { word ->
                    Text(
                        word,
                        style = MaterialTheme.typography.labelMedium,
                        color = Cyan,
                        modifier = Modifier
                            .clip(CutCornerShape(4.dp))
                            .background(DeepWater)
                            .border(1.dp, KelpLine, CutCornerShape(4.dp))
                            .clickable { onSuggestion(word) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            QuestionClock(remaining, animate)
            Spacer(Modifier.width(8.dp))
            OutlinedTextField(
                value = input,
                onValueChange = onInput,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Your answer" },
                enabled = !busy,
                placeholder = { Text("Type an answer…", color = Mist.copy(alpha = 0.68f), maxLines = 1) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Cream),
                singleLine = true,
                trailingIcon = {
                    PixelIconButton(PxIcon.MIC, "Speak your answer", onSpeak, size = 34, tint = Mist)
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { if (!busy && input.isNotBlank()) onSubmit() }),
                shape = CutCornerShape(6.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Cyan,
                    unfocusedBorderColor = KelpLine,
                    focusedContainerColor = SurfaceWater.copy(alpha = 0.96f),
                    unfocusedContainerColor = SurfaceWater.copy(alpha = 0.88f),
                    cursorColor = Cyan,
                ),
            )
            Spacer(Modifier.width(6.dp))
            ChunkyButton(
                text = when {
                    busy -> "…"
                    correcting -> "CONFIRM"
                    else -> "DIVE"
                },
                modifier = Modifier.width(if (correcting) 112.dp else 88.dp),
                enabled = !busy && input.isNotBlank(),
                color = if (correcting) Gold else Cyan,
                icon = if (correcting) PxIcon.SPARKLE else PxIcon.DIVE,
                onClick = onSubmit,
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "ANY VALID ANSWER",
                style = MaterialTheme.typography.labelSmall,
                color = Mist.copy(alpha = 0.55f),
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            Row(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(enabled = !busy) { onPass() }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PixelIcon(PxIcon.HEART_CRACKED, Coral.copy(alpha = 0.85f), size = 12.dp)
                Spacer(Modifier.width(5.dp))
                Text(
                    "PASS · −1 LIFE",
                    style = MaterialTheme.typography.labelSmall,
                    color = Mist.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
private fun TimerRail(remaining: Int) {
    val fraction = (remaining / PromptSeconds.toFloat()).coerceIn(0f, 1f)
    val color = when {
        remaining <= 3 -> Coral
        remaining <= 10 -> Gold
        else -> Cyan
    }
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(5.dp)
            .semantics { contentDescription = "$remaining seconds left" },
    ) {
        val gap = 2.4f
        val cell = (size.width - gap * (PromptSeconds - 1)) / PromptSeconds
        for (i in 0 until PromptSeconds) {
            val lit = i < remaining
            drawRect(
                color = if (lit) color else Trench,
                topLeft = Offset(i * (cell + gap), 0f),
                size = Size(cell.coerceAtLeast(1f), size.height),
            )
        }
    }
}

@Composable
private fun QuestionClock(remaining: Int, animate: Boolean) {
    val target = (remaining / PromptSeconds.toFloat()).coerceIn(0f, 1f)
    val sweep by animateFloatAsState(target, tween(880, easing = LinearEasing), label = "clock-sweep")
    val color by animateColorAsState(
        when {
            remaining <= 3 -> Coral
            remaining <= 10 -> Gold
            else -> Cyan
        },
        tween(260),
        label = "clock-color",
    )
    val beat = if (animate) {
        val pulse = rememberInfiniteTransition(label = "clock-pulse")
        val value by pulse.animateFloat(
            1f,
            1.06f,
            infiniteRepeatable(tween(430, easing = LinearEasing), RepeatMode.Reverse),
            label = "clock-beat",
        )
        value
    } else 1f
    val shape = CutCornerShape(6.dp)
    Box(
        Modifier
            .size(54.dp)
            .graphicsLayer {
                val s = if (remaining <= 3) beat else 1f
                scaleX = s
                scaleY = s
            }
            .semantics { contentDescription = "$remaining seconds remaining" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 4.dp.toPx()
            val inset = stroke / 2 + 1.dp.toPx()
            drawArc(
                color = Trench,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2, size.height - inset * 2),
                style = Stroke(stroke, cap = StrokeCap.Butt),
            )
            if (remaining <= 3) {
                drawCircle(color.copy(alpha = 0.13f), radius = size.minDimension / 2f)
            }
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * sweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2, size.height - inset * 2),
                style = Stroke(stroke, cap = StrokeCap.Butt),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                remaining.toString(),
                style = MaterialTheme.typography.titleSmall,
                color = color,
            )
            Text("SEC", fontSize = 7.sp, color = Mist.copy(alpha = 0.72f))
        }
    }
}

@Composable
private fun TipCard(title: String, body: String, onDismiss: () -> Unit) {
    PixelCard(Modifier.fillMaxWidth(), accent = Gold, fill = DeepWater) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(PxIcon.BOLT, Gold, size = 13.dp)
                Spacer(Modifier.width(6.dp))
                Text(title, style = MaterialTheme.typography.labelSmall, color = Gold)
            }
            Spacer(Modifier.height(6.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = Cream)
            Spacer(Modifier.height(6.dp))
            Text(
                "GOT IT",
                style = MaterialTheme.typography.labelMedium,
                color = Cyan,
                modifier = Modifier
                    .align(Alignment.End)
                    .clip(CutCornerShape(3.dp))
                    .clickable { onDismiss() }
                    .padding(6.dp),
            )
        }
    }
}

@Composable
private fun PromptCard(dive: DiveUi, genre: Genre?) {
    val prompt = dive.current ?: return
    val live = prompt.live
    val accent = if (live) Gold else Cyan.copy(alpha = 0.6f)
    val questionSize = when {
        prompt.text.length > 260 -> 16.sp
        prompt.text.length > 150 -> 19.sp
        prompt.text.length > 80 -> 22.sp
        else -> 26.sp
    }
    PixelCard(
        Modifier.fillMaxWidth(),
        accent = accent,
        fill = SurfaceWater.copy(alpha = 0.94f),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CutCornerShape(4.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.5f), CutCornerShape(4.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    PixelIcon(
                        if (live) PxIcon.GLOBE else genreIcon(genre?.icon ?: 16),
                        accent,
                        size = 16.dp,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    (genre?.short ?: "LIVE").uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (live) {
                    Box(
                        Modifier
                            .clip(CutCornerShape(3.dp))
                            .background(Gold)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    ) {
                        Text("LIVE", style = MaterialTheme.typography.labelSmall, color = Abyss)
                    }
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    prompt.subgenre.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Mist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 102.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                prompt.text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = questionSize,
                    lineHeight = questionSize * 1.28f,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = Cream,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(KelpLine.copy(alpha = 0.7f)))
            Spacer(Modifier.height(10.dp))
            if (prompt.hint.isNotBlank()) {
                Row(verticalAlignment = Alignment.Top) {
                    PixelIcon(if (live) PxIcon.BOLT else PxIcon.STAR, Gold, size = 11.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        prompt.hint,
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        color = Mist,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(7.dp))
            }
            Text(
                when {
                    live && prompt.validCount <= 1 -> "ONE LIVE ANSWER · VERIFIED ONLINE"
                    live -> prompt.validCount.toString() + " LIVE ANSWERS · VERIFIED ONLINE"
                    else -> prompt.validCount.toString() + " ACCEPTED ANSWERS"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (live) Gold.copy(alpha = 0.82f) else Mist.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun DescentScene(
    dive: DiveUi,
    reveal: RoundReveal,
    isLast: Boolean,
    sound: Boolean,
    onNext: () -> Unit,
    onResearch: () -> Unit,
) {
    val color = tierColor(reveal.tier)
    val inspecting = LocalInspectionMode.current
    var arrived by remember(reveal.answer, reveal.points) { mutableStateOf(inspecting) }
    val duration = when {
        reveal.points <= 0 -> 900
        reveal.tier >= 6 -> 4_600
        reveal.tier == 5 -> 4_300
        reveal.tier == 4 -> 3_400
        reveal.tier == 2 -> 3_000
        reveal.tier == 1 -> 3_400
        else -> 3_000
    }
    val fromDepth = ((dive.points - reveal.points) * 10).coerceAtLeast(0)
    val toDepth = (dive.points * 10).coerceAtLeast(fromDepth)
    LaunchedEffect(reveal.answer, reveal.points) {
        if (!inspecting) {
            Chiptune.sfx(Sfx.DIVE, sound)
            kotlinx.coroutines.delay(duration.toLong() + 80L)
            arrived = true
            Chiptune.sfx(
                when {
                    reveal.timedOut -> Sfx.TIME
                    reveal.points > 0 -> Sfx.CORRECT
                    else -> Sfx.WRONG
                },
                sound,
                reveal.tier,
            )
        }
    }
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = !arrived,
            exit = fadeOut(tween(260)),
        ) {
            DescentFlight(
                reveal = reveal,
                duration = duration,
                color = color,
                fromDepth = fromDepth,
                toDepth = toDepth,
                sound = sound,
            )
        }
        AnimatedVisibility(
            visible = arrived,
            enter = fadeIn(tween(320)) + slideInVertically(tween(420)) { it / 8 },
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(horizontal = 14.dp),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PixelIcon(tierIcon(reveal.tier), color, size = 16.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(
                        if (reveal.points > 0) "+" + reveal.points + " PTS  ·  " + (reveal.points * 10) + "m"
                        else if (reveal.timedOut) "TIME  ·  NO GAIN" else "NO GAIN",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (reveal.points > 0) color else Coral,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "DIVE " + (dive.index + 1) + " / " + dive.prompts.size,
                        style = MaterialTheme.typography.labelSmall,
                        color = Mist.copy(alpha = 0.7f),
                    )
                }
                RevealCard(
                    dive = dive,
                    reveal = reveal,
                    color = color,
                    isLast = isLast,
                    onNext = onNext,
                    onResearch = onResearch,
                )
                Spacer(Modifier.height(22.dp))
            }
        }
    }
}

@Composable
private fun DescentFlight(
    reveal: RoundReveal,
    duration: Int,
    color: Color,
    fromDepth: Int,
    toDepth: Int,
    sound: Boolean,
) {
    val inspecting = LocalInspectionMode.current
    var started by remember(reveal.answer, reveal.points) { mutableStateOf(inspecting) }
    LaunchedEffect(reveal.answer, reveal.points) { started = true }
    val animated by animateFloatAsState(
        if (started) 1f else 0f,
        tween(duration, easing = FastOutSlowInEasing),
        label = "whale-flight",
    )
    val progress = if (inspecting) 1f else animated
    val shownDepth = (fromDepth + (toDepth - fromDepth) * progress).toInt()
    val startFraction = 0.16f
    val endFraction = if (reveal.points > 0) {
        (0.36f + (toDepth / 1000f).coerceIn(0f, 1f) * 0.54f)
    } else {
        startFraction + 0.03f
    }
    LaunchedEffect(fromDepth, toDepth, duration) {
        if (inspecting || toDepth <= fromDepth) return@LaunchedEffect
        val marks = listOf(100, 150, 300, 600, 850, 1_000)
        for (mark in marks) {
            if (mark <= fromDepth || mark > toDepth) continue
            val at = (mark - fromDepth).toFloat() / (toDepth - fromDepth)
            kotlinx.coroutines.delay((duration * at).toLong())
            Chiptune.sfx(Sfx.TIER, sound)
        }
    }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
    ) {
        val maxH = maxHeight
        val whaleY = maxH * (startFraction + (endFraction - startFraction) * progress)
        Canvas(Modifier.fillMaxSize()) {
            // Speed lines and water bands make the whole column feel like a fall.
            for (i in 0..8) {
                val y = size.height * (i / 9f) + progress * 28f
                drawRect(
                    Cyan.copy(alpha = 0.018f + i * 0.003f),
                    Offset(0f, y),
                    Size(size.width, size.height / 16f),
                )
            }
            for (i in 0..5) {
                val x = size.width * (0.12f + i * 0.17f)
                drawRect(
                    color.copy(alpha = 0.09f),
                    Offset(x, size.height * 0.08f + i * 7f),
                    Size(1.2f, size.height * 0.78f),
                )
            }
            for (i in 0..11) {
                val p = (progress * 1.5f - i * 0.045f).coerceIn(0f, 1f)
                val x = size.width / 2f + (if (i % 2 == 0) -1 else 1) * (10f + i * 5.2f)
                drawCircle(
                    color.copy(alpha = (1f - p) * 0.28f),
                    radius = 1.8f + (i % 4) * 1.4f,
                    center = Offset(x, size.height * 0.2f + size.height * 0.55f * p - i * 3.2f),
                )
            }
            // Depth rail on the right.
            val railX = size.width - 15.dp.toPx()
            drawLine(
                Mist.copy(alpha = 0.16f),
                Offset(railX, size.height * 0.12f),
                Offset(railX, size.height * 0.84f),
                strokeWidth = 1.4f,
            )
            for (i in 0..6) {
                val y = size.height * (0.12f + i * 0.12f)
                drawLine(
                    if (i == 6) color else Mist.copy(alpha = 0.32f),
                    Offset(railX - 5f, y),
                    Offset(railX + 3f, y),
                    strokeWidth = 1.4f,
                )
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(CutCornerShape(5.dp))
                    .background(SurfaceWater.copy(alpha = 0.82f))
                    .border(1.dp, color.copy(alpha = 0.5f), CutCornerShape(5.dp))
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    reveal.answer.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = color,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (reveal.points > 0) "+" + reveal.points + " PTS" else "NO GAIN",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (reveal.points > 0) Gold else Coral,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (reveal.points > 0) shownDepth.toString() + "m  →  " + toDepth + "m"
                else "THE CURRENT STILLS",
                style = MaterialTheme.typography.labelSmall,
                color = Mist.copy(alpha = 0.75f),
                letterSpacing = 1.2.sp,
            )
        }
        // The live tier ladder: the answer physically passes every line it earns.
        Column(
            Modifier
                .align(Alignment.CenterStart)
                .padding(start = 2.dp, top = 70.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            for (tier in 1..6) {
                val mark = when (tier) {
                    1 -> 100
                    2 -> 150
                    3 -> 300
                    4 -> 600
                    5 -> 850
                    else -> 1_000
                }
                val passed = shownDepth >= mark
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(if (passed) 6.dp else 4.dp)
                            .clip(CircleShape)
                            .background(if (passed) tierColor(tier) else Mist.copy(alpha = 0.25f)),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        TierNames[tier].uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (passed) tierColor(tier) else Mist.copy(alpha = 0.28f),
                        fontSize = 8.sp,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        mark.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (passed) tierColor(tier).copy(alpha = 0.8f) else Mist.copy(alpha = 0.22f),
                        fontSize = 8.sp,
                    )
                }
            }
        }
        WhaleArt(
            stage = (2 + reveal.tier / 2).coerceIn(2, 5),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = whaleY - 46.dp)
                .size(136.dp)
                .graphicsLayer {
                    rotationZ = (progress - 0.5f) * 7f
                    scaleX = 1f - progress * 0.08f
                    scaleY = 1f - progress * 0.08f
                },
            animate = true,
            tint = if (reveal.tier >= 5) Gold else Cyan,
        )
        Text(
            if (reveal.points > 0) "+" + (reveal.points * 10) + "m" else "",
            style = MaterialTheme.typography.labelSmall,
            color = color.copy(alpha = 0.9f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = maxH * 0.84f, end = 0.dp),
        )
    }
}

@Composable
private fun RevealCard(
    dive: DiveUi,
    reveal: RoundReveal,
    color: Color,
    isLast: Boolean,
    onNext: () -> Unit,
    onResearch: () -> Unit,
) {
    PixelCard(
        Modifier.fillMaxWidth(),
        accent = color,
        fill = SurfaceWater.copy(alpha = 0.96f),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(tierIcon(reveal.tier), color, size = 15.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    if (reveal.timedOut) "TIME UP" else "ACCEPTED",
                    style = MaterialTheme.typography.labelSmall,
                    color = color,
                )
                Spacer(Modifier.weight(1f))
                if (!reveal.timedOut) TierChip(reveal.tier, reveal.points, compact = true)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                reveal.answer,
                style = MaterialTheme.typography.headlineMedium,
                color = Cream,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                when {
                    reveal.timedOut -> "The clock emptied · " + reveal.validCount + " live answers were possible"
                    else -> "+" + reveal.points + " PTS · sink " + (reveal.points * 10) + "m · " + reveal.validCount + " valid answers"
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (reveal.timedOut) Coral else color,
            )
            if (reveal.source != null) {
                Spacer(Modifier.height(9.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(PxIcon.GLOBE, Gold.copy(alpha = 0.85f), size = 11.dp)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "LIVE CHECK · " + reveal.source,
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold.copy(alpha = 0.82f),
                    )
                }
            }
            if (reveal.gemFact != null) {
                Spacer(Modifier.height(11.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(4.dp))
                        .background(Gold.copy(alpha = 0.10f))
                        .border(1.dp, Gold.copy(alpha = 0.4f), CutCornerShape(4.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    PixelIcon(PxIcon.GEM, Gold, size = 14.dp)
                    Spacer(Modifier.width(7.dp))
                    Text(
                        reveal.gemFact,
                        style = MaterialTheme.typography.bodySmall,
                        color = Gold,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (reveal.top.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("MOST OBVIOUS ANSWERS", style = MaterialTheme.typography.labelSmall, color = Mist)
                Spacer(Modifier.height(5.dp))
                reveal.top.take(3).forEach { example -> ExampleRow(example) }
            }
            if (reveal.gems.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("GEMS HIDDEN IN THIS PROMPT", style = MaterialTheme.typography.labelSmall, color = Gold)
                Spacer(Modifier.height(5.dp))
                reveal.gems.take(2).forEach { example -> ExampleRow(example, gem = true) }
            }
            Spacer(Modifier.height(14.dp))
            ChunkyButton(
                text = if (isLast) "SURFACE" else "NEXT PROMPT",
                modifier = Modifier.fillMaxWidth(),
                color = color,
                icon = if (isLast) PxIcon.WAVE else PxIcon.ARROW,
                onClick = onNext,
            )
            Spacer(Modifier.height(7.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(CutCornerShape(4.dp))
                    .clickable { onResearch() }
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PixelIcon(PxIcon.BOOK, Cyan, size = 13.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    "LOOK IT UP",
                    style = MaterialTheme.typography.labelSmall,
                    color = Cyan,
                )
            }
        }
    }
}

@Composable
private fun ExampleRow(example: AnswerExample, gem: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (gem) {
            PixelIcon(PxIcon.GEM, Gold, size = 10.dp)
        } else {
            Text("·", fontSize = 12.sp, color = Mist)
        }
        Spacer(Modifier.width(8.dp))
        Text(
            example.answer,
            style = MaterialTheme.typography.bodyMedium,
            color = if (gem) Gold else Cream,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            example.points.toString() + " pts",
            style = MaterialTheme.typography.labelSmall,
            color = tierColor(example.tier),
        )
    }
}

@Composable
private fun ResultsScreen(dive: DiveUi, onShare: () -> Unit, onAgain: () -> Unit, onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        if (dive.isPerfect) {
            Text(
                "PERFECT DIVE",
                style = MaterialTheme.typography.displaySmall,
                color = Gold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }
        Text(
            if (dive.strikes >= 3) "OUT OF LIVES" else "SURFACED",
            style = MaterialTheme.typography.displayLarge,
            color = if (dive.strikes >= 3) Coral else Cyan,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            NumberFormat.getIntegerInstance(Locale.US).format(dive.depthMeters) + " m",
            style = MaterialTheme.typography.displayLarge,
            color = Cream,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "mapped this dive",
            style = MaterialTheme.typography.bodyMedium,
            color = Mist,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(20.dp))
        PixelCard(Modifier.fillMaxWidth(), accent = KelpLine, fill = SurfaceWater) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ResultStat("ANSWERS", dive.results.size.toString() + " / " + dive.prompts.size, Cyan)
                ResultStat("GEMS", dive.results.count { it.tier == 6 }.toString(), Gold)
                ResultStat("TRAPS", dive.results.count { it.tier == 2 }.toString(), Coral)
                ResultStat("LIVES LOST", dive.strikes.toString(), if (dive.strikes >= 3) Coral else SeaGreen)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("DIVE LOG", style = MaterialTheme.typography.labelSmall, color = Mist)
        Spacer(Modifier.height(8.dp))
        dive.results.forEach { result ->
            ResultRow(result)
            Spacer(Modifier.height(8.dp))
        }
        if (dive.results.isEmpty()) {
            EmptyState(PxIcon.WAVE, "No answers surfaced", "All three lives drained before the first whale passed. The trench will wait for you.")
        }
        Spacer(Modifier.height(12.dp))
        ChunkyButton("SHARE DIVE CARD", Modifier.fillMaxWidth(), color = Gold, icon = PxIcon.SHARE, onClick = onShare)
        Spacer(Modifier.height(10.dp))
        ChunkyButton("DIVE AGAIN", Modifier.fillMaxWidth(), color = Cyan, icon = PxIcon.DIVE, onClick = onAgain)
        Spacer(Modifier.height(10.dp))
        ChunkyButton("BACK TO THE POD", Modifier.fillMaxWidth(), color = Mist, icon = PxIcon.HOME, onClick = onBack)
        Spacer(Modifier.height(24.dp))
        Text(
            "One in a Whalion is a 100-point answer. Fewer than a handful of players will ever find one.",
            style = MaterialTheme.typography.bodySmall,
            color = Mist.copy(alpha = 0.75f),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ResultStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Mist)
    }
}

@Composable
private fun ResultRow(result: PromptResult) {
    val color = tierColor(result.tier)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CutCornerShape(5.dp))
            .background(SurfaceWater.copy(alpha = 0.8f))
            .border(1.dp, color.copy(alpha = 0.35f), CutCornerShape(5.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                result.promptText,
                style = MaterialTheme.typography.labelSmall,
                color = Mist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(result.answer, style = MaterialTheme.typography.bodyMedium, color = Cream)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            TierChip(result.tier, result.points, compact = true)
            Spacer(Modifier.height(4.dp))
            Text((result.points * 10).toString() + " m", style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}
