package com.whalion.deep.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whalion.deep.data.Achievements
import com.whalion.deep.data.DayRecord
import com.whalion.deep.data.Profile
import com.whalion.deep.data.Quests
import com.whalion.deep.data.Schedule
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
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun StatsScreen(profile: Profile, onBack: () -> Unit) {
    var selectedDay by remember { mutableStateOf<Int?>(null) }
    val today = Schedule.todayIndex()
    val unlocked = profile.achievements.toSet()
    val dailyDives = profile.days.count { it.value.answered > 0 }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        item {
            ScreenHeader(title = "Dive Log", subtitle = "Your ocean, in numbers", onBack = onBack)
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("LIFETIME DEPTH", NumberFormat.getIntegerInstance(Locale.US).format(profile.totalDepth * 10) + " m", Cyan, Modifier.weight(1f))
                MetricCard("BEST DIVE", meters(profile.bestDepth), Gold, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("DAILY DIVES", dailyDives.toString(), SeaGreen, Modifier.weight(1f))
                MetricCard("BEST STREAK", profile.bestStreak.toString() + " days", Coral, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("VALID ANSWERS", profile.validGuesses.toString(), Cyan, Modifier.weight(1f))
                MetricCard("HIT RATE", (profile.accuracy * 100).toInt().toString() + "%", Violet, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("GEMS", profile.gemsFound.toString(), Gold, Modifier.weight(1f))
                MetricCard("TRAPS SPRUNG", profile.trapsFound.toString(), Coral, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard("UNLIMITED DIVES", profile.unlimitedDives.toString(), SeaGreen, Modifier.weight(1f))
                MetricCard("PUFFER PARTIES", profile.partyPlays.toString(), Coral, Modifier.weight(1f))
            }
        }
        item {
            Spacer(Modifier.height(16.dp))
            SectionTitle("THE LAST TEN WEEKS", "TAP A DAY")
            Heatmap(profile, today) { selectedDay = it }
        }
        item {
            Spacer(Modifier.height(16.dp))
            SectionTitle("TODAY'S QUESTS", "RESETS AT MIDNIGHT ET")
            val quests = Quests.forDay(today)
            quests.forEach { quest ->
                val progress = Quests.progress(profile, quest)
                QuestRow(questIcon(quest.id), quest.title, quest.blurb, progress, quest.target)
                Spacer(Modifier.height(8.dp))
            }
        }
        item {
            Spacer(Modifier.height(16.dp))
            SectionTitle(
                "ACHIEVEMENTS",
                unlocked.size.toString() + " / " + Achievements.all.size,
            )
        }
        val ordered = Achievements.all.sortedByDescending { unlocked.contains(it.id) }
        items(ordered, key = { it.id }) { achievement ->
            val isUnlocked = unlocked.contains(achievement.id)
            AchievementRow(achievementIcon(achievement.id), achievement.title, achievement.blurb, isUnlocked)
            Spacer(Modifier.height(8.dp))
        }
        item {
            Spacer(Modifier.height(10.dp))
            Text(
                "All progress is on this device. Export or delete it at any time in Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = Mist.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            )
        }
    }

    val day = selectedDay
    if (day != null) {
        val record = profile.days[day]
        AlertDialog(
            onDismissRequest = { selectedDay = null },
            containerColor = SurfaceWater,
            title = {
                Text(
                    Schedule.dateFor(day).format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.US)),
                    style = MaterialTheme.typography.titleSmall,
                    color = Cream,
                )
            },
            text = {
                if (record == null || record.answered == 0) {
                    Text("No dive on this day. The trench keeps no grudge.", style = MaterialTheme.typography.bodyMedium, color = Mist)
                } else {
                    Column {
                        Text(meters(record.depth), style = MaterialTheme.typography.displaySmall, color = Cyan)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            record.answered.toString() + " answers · " + record.gems + " gems · " + record.traps + " traps · " + record.strikes + " strikes",
                            style = MaterialTheme.typography.bodySmall,
                            color = Mist,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Best single prompt: " + record.bestPromptPoints + " points",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedDay = null }) { Text("CLOSE", color = Cyan) }
            },
        )
    }
}

@Composable
private fun MetricCard(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceWater)
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .padding(12.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Mist)
    }
}

@Composable
private fun Heatmap(profile: Profile, today: Int, onClick: (Int) -> Unit) {
    val weeks = (9 downTo 0).map { week -> (6 downTo 0).map { weekday -> today - (week * 7 + weekday) } }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceWater)
            .border(1.dp, KelpLine, RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        weeks.forEach { week ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                week.forEach { day ->
                    val record = profile.days[day]
                    val filled = (record?.answered ?: 0) > 0
                    val intensity = ((record?.depth ?: 0) / 7000f).coerceIn(0.15f, 1f)
                    Box(
                        Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                when {
                                    !filled -> DeepWater
                                    intensity > 0.75f -> Gold
                                    intensity > 0.5f -> Cyan
                                    intensity > 0.3f -> SeaGreen
                                    else -> Cyan.copy(alpha = 0.35f)
                                }
                            )
                            .border(1.dp, if (filled) Color.Transparent else KelpLine.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                            .clickable { onClick(day) },
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("shallow", style = MaterialTheme.typography.labelSmall, color = Mist.copy(alpha = 0.7f))
        Spacer(Modifier.width(6.dp))
        listOf(Cyan.copy(alpha = 0.35f), SeaGreen, Cyan, Gold).forEach { color ->
            Box(
                Modifier
                    .padding(end = 4.dp)
                    .size(10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
        Spacer(Modifier.width(4.dp))
        Text("trench", style = MaterialTheme.typography.labelSmall, color = Mist.copy(alpha = 0.7f))
    }
}

@Composable
private fun QuestRow(icon: PxIcon, title: String, blurb: String, progress: Int, target: Int) {
    val done = progress >= target
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceWater)
            .border(1.dp, if (done) SeaGreen.copy(alpha = 0.5f) else KelpLine, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (done) SeaGreen.copy(alpha = 0.12f) else Cyan.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) { PixelIcon(icon, if (done) SeaGreen else Cyan, size = 19.dp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = if (done) SeaGreen else Cream)
                if (done) {
                    Spacer(Modifier.width(6.dp))
                    Text("DONE", style = MaterialTheme.typography.labelSmall, color = SeaGreen)
                }
            }
            Text(blurb, style = MaterialTheme.typography.labelSmall, color = Mist, maxLines = 2)
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (progress.toFloat() / target).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = if (done) SeaGreen else Cyan,
                trackColor = DeepWater,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            progress.coerceAtMost(target).toString() + "/" + target,
            style = MaterialTheme.typography.labelSmall,
            color = if (done) SeaGreen else Gold,
        )
    }
}

@Composable
private fun AchievementRow(icon: PxIcon, title: String, blurb: String, unlocked: Boolean) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (unlocked) SurfaceWater else SurfaceWater.copy(alpha = 0.5f))
            .border(1.dp, if (unlocked) Gold.copy(alpha = 0.3f) else KelpLine.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (unlocked) Gold.copy(alpha = 0.12f) else DeepWater),
            contentAlignment = Alignment.Center,
        ) {
            PixelIcon(if (unlocked) icon else PxIcon.LOCK, if (unlocked) Gold else Mist, size = 19.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (unlocked) title else "Locked achievement",
                style = MaterialTheme.typography.labelLarge,
                color = if (unlocked) Cream else Mist,
            )
            Text(blurb, style = MaterialTheme.typography.labelSmall, color = if (unlocked) Mist else Mist.copy(alpha = 0.6f))
        }
    }
}
