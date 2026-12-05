package com.whalion.deep.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whalion.deep.data.Genre
import com.whalion.deep.data.Profile
import com.whalion.deep.ui.theme.Coral
import com.whalion.deep.ui.theme.Cream
import com.whalion.deep.ui.theme.Cyan
import com.whalion.deep.ui.theme.DeepWater
import com.whalion.deep.ui.theme.Gold
import com.whalion.deep.ui.theme.KelpLine
import com.whalion.deep.ui.theme.Mist
import com.whalion.deep.ui.theme.SeaGreen
import com.whalion.deep.ui.theme.SurfaceWater
import com.whalion.deep.ui.theme.WhaleBlue

@Composable
fun UnlimitedScreen(
    profile: Profile,
    genres: List<Genre>,
    onBack: () -> Unit,
    onDive: (Int) -> Unit,
    onPractice: (String) -> Unit,
) {
    var difficulty by rememberSaveable { mutableIntStateOf(1) }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Unlimited",
            subtitle = "Endless random dives · no schedule",
            onBack = onBack,
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            PixelCard(Modifier.fillMaxWidth(), accent = SeaGreen) {
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("♾️", fontSize = 30.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Dive outside the daily", style = MaterialTheme.typography.titleMedium, color = Cream)
                            Text(
                                "Seven fresh prompts drawn from the whole ocean. The daily streak stays untouched.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Mist,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            profile.unlimitedDives.toString() + " dives",
                            style = MaterialTheme.typography.labelMedium,
                            color = SeaGreen,
                        )
                        Text(
                            "best " + meters(profile.unlimitedBestMeters),
                            style = MaterialTheme.typography.labelMedium,
                            color = Gold,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("HOW HARD SHOULD IT BITE?", style = MaterialTheme.typography.labelSmall, color = Mist)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DifficultyChip("WARM-UP", "easy entries", difficulty == 0, SeaGreen) { difficulty = 0 }
                DifficultyChip("STANDARD", "the usual", difficulty == 1, Cyan) { difficulty = 1 }
                DifficultyChip("DEEP", "obscure only", difficulty == 2, WhaleBlue) { difficulty = 2 }
            }
            Spacer(Modifier.height(14.dp))
            ChunkyButton(
                "DIVE",
                Modifier.fillMaxWidth(),
                color = SeaGreen,
                onClick = {
                    when (difficulty) {
                        0 -> onDive(2)
                        2 -> onDive(5)
                        else -> onDive(-1)
                    }
                },
            )
            Spacer(Modifier.height(20.dp))
            SectionTitle("PRACTICE A REGION", "NO TIMER")
            Text(
                "Practice dives draw from one Atlas region. They never affect the daily streak.",
                style = MaterialTheme.typography.bodySmall,
                color = Mist,
            )
            Spacer(Modifier.height(10.dp))
            genres.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { genre ->
                        PracticeCard(genre, Modifier.weight(1f)) { onPractice(genre.id) }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "Warm-up dives only use prompts rated easy. Deep dives remove the obvious answers, " +
                    "so every valid hit scores more and every miss costs the same strike.",
                style = MaterialTheme.typography.bodySmall,
                color = Mist.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun DifficultyChip(label: String, sub: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) color.copy(alpha = 0.16f) else SurfaceWater)
            .border(1.dp, if (selected) color else KelpLine, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) color else Cream)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = Mist)
    }
}

@Composable
private fun PracticeCard(genre: Genre, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val color = remember(genre.color) { Color(android.graphics.Color.parseColor(genre.color)) }
    Row(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceWater)
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(genreIcon(genre.icon), color, size = 25.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(genre.short, style = MaterialTheme.typography.labelMedium, color = Cream, maxLines = 1)
            Text(genre.promptCount.toString() + " prompts", style = MaterialTheme.typography.labelSmall, color = Mist)
        }
        PixelIcon(PxIcon.ARROW, color, size = 14.dp)
    }
}
