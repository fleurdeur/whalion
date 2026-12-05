package com.whalion.deep.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.whalion.deep.ui.theme.Violet
import com.whalion.deep.ui.theme.WhaleBlue

private data class Lesson(val title: String, val speech: String, val body: String)

private val Lessons = listOf(
    Lesson(
        "WELCOME TO THE POD",
        "You are a whale now. The ocean asks questions, and the answers get deeper the less obvious they are.",
        "Whalion is a daily reverse-trivia dive. Seven prompts, three lives, and live questions from the open web. Name any valid answer; obscure answers score more.",
    ),
    Lesson(
        "REVERSE THE SCORE",
        "Everyone knows pizza. Almost nobody thinks of sassafras. Which answer should dive deeper?",
        "Pick the answer you think is more obscure. Reverse-trivia rewards the answer that makes the pod say \"oh, that counts?\"",
    ),
    Lesson(
        "WRONG IS FREE",
        "The clock is the shark, not your typing. Keep guessing until you find the current.",
        "Wrong and duplicate guesses cost no heart. A heart drops only when the 25-second clock empties or you pass. Three hearts; at zero the dive ends.",
    ),
    Lesson(
        "SIX DEPTHS",
        "Every accepted answer lands in a tier. The deeper the tier, the more metres you map.",
        "Plankton 10 · Too Clever 15 · Schooler 30 · Rare 60 · Deep Cut 85 · One in a Whalion 100. A perfect daily is 7,000 m.",
    ),
    Lesson(
        "THE GENRE DRAWER",
        "Every mode now draws from live Wikipedia category lists and the open country atlas, ranked by real attention.",
        "Daily is fixed at midnight Eastern Time. Archive, Practice, Unlimited, and Puffer Party pull fresh live sets when you are online. Offline, the signed bank catches you.",
    ),
    Lesson(
        "THE ATLAS IS OPEN",
        "One last thing: nothing is locked. No ads, no purchases, no premium water.",
        "Every daily archive dive, every genre, and Unlimited mode are free forever. The Atlas and Fish-Dex are optional maps of what you have found.",
    ),
)

@Composable
fun TutorialScreen(onDone: () -> Unit, onSkip: () -> Unit) {
    var step by rememberSaveable { mutableStateOf(0) }
    var choice by rememberSaveable { mutableStateOf<String?>(null) }
    val lesson = Lessons[step]
    val isLast = step == Lessons.lastIndex
    val answered = step != 1 || choice != null

    OceanBackdrop(Modifier.fillMaxSize(), animate = true, depthFraction = step / 5f) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("WHALE GUIDE", style = MaterialTheme.typography.labelSmall, color = Gold)
                Spacer(Modifier.weight(1f))
                Text(
                    "SKIP",
                    style = MaterialTheme.typography.labelSmall,
                    color = Mist,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSkip() }
                        .padding(8.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(DeepWater)
                        .border(1.dp, KelpLine, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    WhaleArt(2, Modifier.size(62.dp), animate = true)
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                        .background(SurfaceWater)
                        .border(1.dp, KelpLine, RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                        .padding(12.dp),
                ) {
                    Text(lesson.speech, style = MaterialTheme.typography.bodyMedium, color = Cream)
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(lesson.title, style = MaterialTheme.typography.displaySmall, color = Cyan)
            Spacer(Modifier.height(6.dp))
            Text(lesson.body, style = MaterialTheme.typography.bodyMedium, color = Mist)

            Spacer(Modifier.height(16.dp))
            when (step) {
                0 -> SceneWelcome()
                1 -> SceneChoice(choice) { choice = it }
                2 -> SceneStrikes()
                3 -> SceneTiers()
                4 -> SceneRegions()
                else -> SceneReady()
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Lessons.indices.forEach { index ->
                    Box(
                        Modifier
                            .height(4.dp)
                            .weight(1f)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (index <= step) Cyan else KelpLine)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (step > 0) {
                    Text(
                        "BACK",
                        style = MaterialTheme.typography.labelMedium,
                        color = Mist,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { step--; choice = null }
                            .padding(14.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                ChunkyButton(
                    text = when {
                        isLast -> "START DIVING"
                        step == 1 && choice == null -> "PICK ONE"
                        else -> "NEXT"
                    },
                    modifier = Modifier.width(210.dp),
                    color = if (isLast) Gold else Cyan,
                    enabled = answered,
                    onClick = {
                        if (isLast) onDone() else step++
                    },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SceneWelcome() {
    Row(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(DeepWater.copy(alpha = 0.6f))
            .border(1.dp, KelpLine, RoundedCornerShape(16.dp)),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WhaleArt(0, Modifier.size(110.dp), animate = true)
        Column {
            Text("7 PROMPTS", style = MaterialTheme.typography.labelMedium, color = Cyan)
            Text("3 LIVES", style = MaterialTheme.typography.labelMedium, color = Coral)
            Text("7,000 m MAX", style = MaterialTheme.typography.labelMedium, color = Gold)
        }
    }
}

@Composable
private fun SceneChoice(choice: String?, onChoose: (String) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChoiceCard(
                answer = "Pizza",
                hint = "obvious · everywhere",
                selected = choice == "Pizza",
                color = Mist,
                modifier = Modifier.weight(1f),
                onClick = { onChoose("Pizza") },
            )
            ChoiceCard(
                answer = "Sassafras",
                hint = "a root · a memory",
                selected = choice == "Sassafras",
                color = Gold,
                modifier = Modifier.weight(1f),
                onClick = { onChoose("Sassafras") },
            )
        }
        AnimatedVisibility(visible = choice != null) {
            Column {
                Spacer(Modifier.height(10.dp))
                Text(
                    if (choice == "Sassafras") "Exactly. Sassafras is a Deep Cut answer: 85 points, 850 metres."
                    else "Pizza still counts — every valid answer does. But it is Plankton: only 10 points, 100 metres. Sassafras dives 850 m.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (choice == "Sassafras") Gold else Cream,
                )
            }
        }
    }
}

@Composable
private fun ChoiceCard(answer: String, hint: String, selected: Boolean, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) color.copy(alpha = 0.16f) else SurfaceWater)
            .border(if (selected) 2.dp else 1.dp, if (selected) color else KelpLine, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(answer, style = MaterialTheme.typography.titleMedium, color = if (selected) color else Cream)
        Spacer(Modifier.height(4.dp))
        Text(hint, style = MaterialTheme.typography.labelSmall, color = Mist, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SceneStrikes() {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DeepWater.copy(alpha = 0.6f))
            .border(1.dp, KelpLine, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("THREE HEARTS", style = MaterialTheme.typography.labelMedium, color = Coral)
            Spacer(Modifier.height(6.dp))
            Text("Wrong guess · free, try again", style = MaterialTheme.typography.bodySmall, color = Cream)
            Text("Duplicate · free, pick another", style = MaterialTheme.typography.bodySmall, color = Cream)
            Text("Clock empties or PASS · −1 heart", style = MaterialTheme.typography.bodySmall, color = Cream)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            StrikeHearts(0, showLabel = false)
            PixelIcon(PxIcon.ARROW, Mist, size = 14.dp)
            StrikeHearts(1, showLabel = false)
            PixelIcon(PxIcon.ARROW, Mist, size = 14.dp)
            StrikeHearts(2, showLabel = false)
        }
    }
}

@Composable
private fun SceneTiers() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..6).forEach { tier ->
            val color = tierColor(tier)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(color.copy(alpha = 0.10f))
                    .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PixelIcon(tierIcon(tier), tierColor(tier), size = 14.dp)
                Spacer(Modifier.width(8.dp))
                Text(TierNames[tier], style = MaterialTheme.typography.labelMedium, color = color, modifier = Modifier.weight(1f))
                Text(
                    when (tier) {
                        1 -> "10 pts · 100 m"
                        2 -> "15 pts · 150 m"
                        3 -> "30 pts · 300 m"
                        4 -> "60 pts · 600 m"
                        5 -> "85 pts · 850 m"
                        else -> "100 pts · 1,000 m"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Cream,
                )
            }
        }
    }
}

@Composable
private fun SceneRegions() {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DeepWater.copy(alpha = 0.6f))
            .border(1.dp, KelpLine, RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("🔤" to "Words", "🗺️" to "World", "🏛️" to "History", "🌟" to "Fame", "🎮" to "Games").forEach { (emoji, label) ->
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceWater)
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(emoji, fontSize = 18.sp)
                    Text(label, style = MaterialTheme.typography.labelSmall, color = Mist, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Daily dives mix seven regions. The Atlas tracks what you have charted; the drawer lets you jump to any of them.",
            style = MaterialTheme.typography.bodySmall,
            color = Cream,
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Gold.copy(alpha = 0.14f))
                    .border(1.dp, Gold.copy(alpha = 0.4f), RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) { PixelIcon(PxIcon.ATLAS, Gold, size = 21.dp) }
            Spacer(Modifier.width(10.dp))
            Text("THE ATLAS", style = MaterialTheme.typography.labelMedium, color = Gold, modifier = Modifier.weight(1f))
            Text("OPEN TO ALL", style = MaterialTheme.typography.labelSmall, color = SeaGreen)
        }
    }
}

@Composable
private fun SceneReady() {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DeepWater.copy(alpha = 0.6f))
            .border(1.dp, Gold.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WhaleArt(5, Modifier.fillMaxWidth().height(140.dp), animate = true, tint = Gold)
        Spacer(Modifier.height(6.dp))
        Text("THE POD IS READY", style = MaterialTheme.typography.labelMedium, color = Gold)
        Spacer(Modifier.height(4.dp))
        Text(
            "Free forever. No ads, no paywalls. Seven live prompts land at midnight Eastern Time, and every other mode pulls fresh water.",
            style = MaterialTheme.typography.bodySmall,
            color = Cream,
            textAlign = TextAlign.Center,
        )
    }
}
