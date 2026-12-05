package com.whalion.deep.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.whalion.deep.data.DayRecord
import com.whalion.deep.data.Genre
import com.whalion.deep.data.Personalization
import com.whalion.deep.data.Profile
import com.whalion.deep.data.Schedule
import com.whalion.deep.data.Settings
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
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

fun whaleStage(totalDepth: Int): Int = when {
    totalDepth >= 8000 -> 5
    totalDepth >= 6000 -> 4
    totalDepth >= 4000 -> 3
    totalDepth >= 2500 -> 2
    totalDepth >= 1000 -> 1
    else -> 0
}

val StageNames = listOf("Fry", "Calf", "Yearling", "Adolescent", "Adult", "Elder")
private val StageThresholds = listOf(0, 1000, 2500, 4000, 6000, 8000)

fun meters(depth: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(depth * 10) + " m"

fun nextStageLabel(totalDepth: Int): String {
    val stage = whaleStage(totalDepth)
    if (stage >= 5) return "Elder of the trench"
    val next = StageThresholds[stage + 1]
    return NumberFormat.getIntegerInstance(Locale.US).format((next - totalDepth) * 10) + " m to " + StageNames[stage + 1]
}

@Composable
fun HomeScreen(
    profile: Profile,
    genres: List<Genre>,
    personalization: Personalization,
    totalAnswers: Int,
    onDaily: () -> Unit,
    onArchive: () -> Unit,
    onUnlimited: () -> Unit,
    onPractice: (String) -> Unit,
    onAtlas: () -> Unit,
    onFishDex: () -> Unit,
    onStats: () -> Unit,
    onParty: () -> Unit,
    onResearch: () -> Unit,
    onSettings: () -> Unit,
    onToggleSound: () -> Unit,
) {
    val record = profile.days[Schedule.todayIndex()]
    val stage = whaleStage(profile.totalDepth)
    OceanBackdrop(
        modifier = Modifier.fillMaxSize(),
        animate = !profile.settings.dataSaver,
        depthFraction = stage / 5f,
        showSky = true,
    ) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 84.dp),
            ) {
                item {
                    HomeTopBar(
                        soundOn = profile.settings.sound,
                        onToggleSound = onToggleSound,
                        onSettings = onSettings,
                        onAtlas = onAtlas,
                        onFishDex = onFishDex,
                        onStats = onStats,
                        onResearch = onResearch,
                        onParty = onParty,
                    )
                }
                item {
                    Hero(profile, stage)
                }
                item {
                    DailyCard(
                        record = record,
                        stage = stage,
                        onDaily = onDaily,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                item {
                    PartyBanner(onParty)
                }
                if (personalization.note != null && profile.settings.personalization) {
                    item {
                        PersonalNote(personalization, onPractice)
                    }
                }
                item {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        SectionTitle("MORE WAYS TO DIVE", "ALL FREE")
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        QuickTile(
                            icon = PxIcon.ATLAS,
                            title = "Atlas",
                            subtitle = genres.count { (profile.genreSolved[it.id] ?: 0) > 0 }.toString() + " / " + genres.size + " regions charted",
                            color = Gold,
                            modifier = Modifier.weight(1f),
                            onClick = onAtlas,
                        )
                        QuickTile(
                            icon = PxIcon.WHALE,
                            title = "Fish-Dex",
                            subtitle = profile.seenCreatures.size.toString() + " residents logged",
                            color = WhaleBlue,
                            modifier = Modifier.weight(1f),
                            onClick = onFishDex,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        QuickTile(
                            icon = PxIcon.GLOBE,
                            title = "Open Water",
                            subtitle = "Local-first web sources",
                            color = Cyan,
                            modifier = Modifier.weight(1f),
                            onClick = onResearch,
                        )
                        QuickTile(
                            icon = PxIcon.CHART,
                            title = "Dive log",
                            subtitle = profile.validGuesses.toString() + " answers · " + (profile.accuracy * 100).toInt() + "% hit rate",
                            color = SeaGreen,
                            modifier = Modifier.weight(1f),
                            onClick = onStats,
                        )
                    }
                }
                item {
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        SectionTitle("PRACTICE A GENRE", "ATLAS")
                    }
                    Row(
                        Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val ordered = genres.sortedByDescending { it.id == personalization.suggestedGenre?.id }
                        ordered.forEach { g ->
                            GenrePill(g, highlighted = g.id == personalization.suggestedGenre?.id) { onPractice(g.id) }
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(14.dp))
                    FactCard(profile, stage)
                }
                item {
                    Spacer(Modifier.height(18.dp))
                    Text(
                        "Whalion is free forever. No ads, no purchases, no paywalls. " +
                            "A new dive lands at midnight Eastern Time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Mist.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 30.dp),
                    )
                }
            }
            HomeDock(
                day = Schedule.todayIndex() + 1,
                modifier = Modifier.align(Alignment.BottomCenter),
                onDaily = onDaily,
                onArchive = onArchive,
                onAtlas = onAtlas,
                onUnlimited = onUnlimited,
            )
        }
    }
}

@Composable
private fun HomeTopBar(
    soundOn: Boolean,
    onToggleSound: () -> Unit,
    onSettings: () -> Unit,
    onAtlas: () -> Unit,
    onFishDex: () -> Unit,
    onStats: () -> Unit,
    onResearch: () -> Unit,
    onParty: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            PixelIconButton(PxIcon.MENU, "Open menu", { menuOpen = true }, tint = Cyan)
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                modifier = Modifier.background(SurfaceWater),
            ) {
                val items = listOf(
                    "ATLAS" to onAtlas,
                    "FISH-DEX" to onFishDex,
                    "DIVE LOG" to onStats,
                    "OPEN WATER" to onResearch,
                    "PUFFER PARTY" to onParty,
                    "SETTINGS" to onSettings,
                )
                items.forEach { (label, action) ->
                    DropdownMenuItem(
                        text = { Text(label, style = MaterialTheme.typography.labelSmall, color = Cream) },
                        onClick = {
                            menuOpen = false
                            action()
                        },
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        PixelIconButton(
            if (soundOn) PxIcon.SOUND_ON else PxIcon.SOUND_OFF,
            if (soundOn) "Turn sound off" else "Turn sound on",
            onToggleSound,
            tint = if (soundOn) Cyan else Mist,
        )
        Spacer(Modifier.width(8.dp))
        PixelIconButton(PxIcon.GEAR, "Settings", onSettings, tint = Cyan)
    }
}

@Composable
private fun PartyBanner(onParty: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceWater.copy(alpha = 0.92f))
            .border(1.5.dp, Cyan.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .clickable(onClick = onParty)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Coral.copy(alpha = 0.12f))
                .border(1.dp, Coral.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) { PixelIcon(PxIcon.PUFFER, Coral, size = 24.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("PUFFER PARTY", style = MaterialTheme.typography.labelSmall, color = Coral)
            Text(
                "Wi-Fi LAN or pass one phone around",
                style = MaterialTheme.typography.bodySmall,
                color = Cream,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("PLAY", style = MaterialTheme.typography.labelSmall, color = Cyan, maxLines = 1)
            Spacer(Modifier.width(4.dp))
            PixelIcon(PxIcon.ARROW, Cyan, size = 11.dp)
        }
    }
}

@Composable
private fun HomeDock(
    day: Int,
    modifier: Modifier = Modifier,
    onDaily: () -> Unit,
    onArchive: () -> Unit,
    onAtlas: () -> Unit,
    onUnlimited: () -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(KelpLine.copy(alpha = 0.6f))
        )
        Row(
            Modifier
                .fillMaxWidth()
                .background(Abyss.copy(alpha = 0.97f))
                .padding(horizontal = 4.dp, vertical = 6.dp),
        ) {
            DockItem("DIVE #" + day.toString(), Cyan, PxIcon.DIVE, Modifier.weight(1f), onDaily)
            DockItem("ARCHIVE", Cream, PxIcon.ARCHIVE, Modifier.weight(1f), onArchive)
            DockItem("ATLAS", Cream, PxIcon.ATLAS, Modifier.weight(1f), onAtlas)
            DockItem("UNLIMITED", Cream, PxIcon.INFINITY, Modifier.weight(1f), onUnlimited)
        }
    }
}

@Composable
private fun DockItem(label: String, color: Color, icon: PxIcon, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (pressed) 0.90f else 1f,
        androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 640f),
        label = "dock-press",
    )
    Column(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (pressed) color.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 9.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PixelIcon(icon, color, size = 17.dp)
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, lineHeight = 10.sp, letterSpacing = 0.02.em),
            color = color,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Hero(profile: Profile, stage: Int) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(236.dp)
            .padding(horizontal = 18.dp),
    ) {
        WhaleArt(
            stage,
            Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 4.dp, end = 2.dp)
                .width(154.dp)
                .height(92.dp)
                .alpha(0.9f),
            animate = !profile.settings.dataSaver,
            tint = WhaleBlue,
        )
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(6.dp))
            Box {
                Text(
                    "WHALION",
                    style = MaterialTheme.typography.displayLarge,
                    color = Abyss.copy(alpha = 0.85f),
                    modifier = Modifier.offset(y = 5.dp),
                )
                Text(
                    "WHALION",
                    style = MaterialTheme.typography.displayLarge,
                    color = Coral,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "THE DAILY DIVE",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.28.em),
                color = Cyan,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "7 prompts · 25 seconds each · rarer answers sink deeper",
                style = MaterialTheme.typography.bodySmall,
                color = Abyss.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            Spacer(Modifier.weight(1f))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceWater.copy(alpha = 0.88f))
                    .border(1.dp, KelpLine, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            meters(profile.totalDepth),
                            style = MaterialTheme.typography.displayMedium,
                            color = Cream,
                        )
                        Text(
                            "MAPPED · " + StageNames[stage].uppercase() + " STAGE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Mist,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PixelIcon(PxIcon.FLAME, Gold, size = 15.dp)
                            Spacer(Modifier.width(4.dp))
                            Text(profile.streak.toString(), style = MaterialTheme.typography.titleMedium, color = Gold)
                        }
                        Text("DAY STREAK", style = MaterialTheme.typography.labelSmall, color = Mist)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    nextStageLabel(profile.totalDepth),
                    style = MaterialTheme.typography.labelSmall,
                    color = Mist.copy(alpha = 0.8f),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun DailyCard(
    record: DayRecord?,
    stage: Int,
    onDaily: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val done = (record?.answered ?: 0) > 0
    PixelCard(
        modifier.fillMaxWidth(),
        accent = if (done) SeaGreen else Cyan,
        fill = DeepWater.copy(alpha = 0.93f),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "DIVE #" + (Schedule.todayIndex() + 1).toString() + " · " + Schedule.dateFor(Schedule.todayIndex()).toString().uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (done) SeaGreen else Gold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                ResetCountdown()
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "THE DAILY DIVE",
                style = MaterialTheme.typography.displayMedium,
                color = Cream,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (done) "You touched " + meters(record?.depth ?: 0) + " today." else "Seven prompts. Three lives. One live ocean.",
                style = MaterialTheme.typography.titleMedium,
                color = Cream,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (done) "Dive again to push deeper — your best depth is kept. New live water is waiting."
                else "Every prompt draws from live Wikipedia lists and the open country atlas. Obscure answers dive deeper. One point is ten metres.",
                style = MaterialTheme.typography.bodyMedium,
                color = Mist,
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (done) {
                    Column(Modifier.weight(1f)) {
                        Text("BEST TODAY · " + meters(record?.depth ?: 0), style = MaterialTheme.typography.labelMedium, color = SeaGreen)
                        Text("Hearts lost: " + (record?.strikes ?: 0), style = MaterialTheme.typography.labelSmall, color = Mist)
                    }
                } else {
                    Column(Modifier.weight(1f)) {
                        Text("1,000 m · EACH PROMPT", style = MaterialTheme.typography.labelMedium, color = Cyan)
                        Text("7,000 m · PERFECT DIVE", style = MaterialTheme.typography.labelSmall, color = Mist)
                    }
                }
                Text("25 SEC", style = MaterialTheme.typography.labelSmall, color = Gold)
            }
            Spacer(Modifier.height(12.dp))
            ChunkyButton(
                text = if (done) "DIVE AGAIN" else "▼ BEGIN DESCENT ▼",
                modifier = Modifier.fillMaxWidth(),
                color = if (done) SeaGreen else Cyan,
                onClick = onDaily,
            )
        }
    }
}

@Composable
private fun ResetCountdown() {
    var seconds by remember { mutableStateOf(Schedule.secondsUntilReset()) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            seconds = Schedule.secondsUntilReset()
            delay(1000)
        }
    }
    Text(
        "RESETS IN " + Schedule.countdownLabel(seconds),
        style = MaterialTheme.typography.labelSmall,
        color = Mist,
        maxLines = 1,
    )
}

@Composable
private fun PersonalNote(personalization: Personalization, onPractice: (String) -> Unit) {
    val genre = personalization.suggestedGenre
    PixelCard(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        accent = Gold,
        fill = DeepWater,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Gold.copy(alpha = 0.14f))
                    .border(1.dp, Gold.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) { PixelIcon(PxIcon.SPARKLE, Gold, size = 25.dp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("PICKED FOR YOU", style = MaterialTheme.typography.labelSmall, color = Gold)
                Text(
                    personalization.note ?: "Practice a quieter region.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Cream,
                )
            }
            if (genre != null) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onPractice(genre.id) }
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Try " + genre.short,
                        style = MaterialTheme.typography.labelMedium,
                        color = Cyan,
                    )
                    Spacer(Modifier.width(4.dp))
                    PixelIcon(PxIcon.ARROW, Cyan, size = 11.dp)
                }
            }
        }
    }
}

@Composable
private fun QuickTile(
    icon: PxIcon,
    title: String,
    subtitle: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    PixelCard(modifier, accent = color.copy(alpha = 0.55f), fill = SurfaceWater, onClick = onClick) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(color.copy(alpha = 0.14f))
                    .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) { PixelIcon(icon, color, size = 21.dp) }
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = Cream, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Mist, maxLines = 2)
        }
    }
}

@Composable
private fun GenrePill(genre: Genre, highlighted: Boolean, onClick: () -> Unit) {
    val color = Color(android.graphics.Color.parseColor(genre.color))
    PixelCard(
        Modifier.width(118.dp),
        accent = if (highlighted) color else KelpLine,
        fill = if (highlighted) color.copy(alpha = 0.13f) else SurfaceWater,
        onClick = onClick,
    ) {
        Column {
            PixelIcon(genreIcon(genre.icon), color, size = 25.dp)
            Spacer(Modifier.height(8.dp))
            Text(genre.short, style = MaterialTheme.typography.labelMedium, color = if (highlighted) color else Cream, maxLines = 1)
            Text(genre.promptCount.toString() + " prompts", style = MaterialTheme.typography.labelSmall, color = Mist)
        }
    }
}

@Composable
private fun FactCard(profile: Profile, stage: Int) {
    val fact = remember(stage) {
        val facts = listOf(
            "A blue whale's call can travel further than a jet flies in an hour. Sound is how the deep stays connected.",
            "Sperm whales sleep in vertical drifts, bobbing like stalactites between dives.",
            "The pressure at 1,000 m would crush a submarine's hull. A whale simply folds its ribs and goes.",
            "Baleen whales hum in dialects. Two pods a thousand kilometres apart may not understand each other.",
            "The deepest whale dive ever recorded passed 3,000 m — deeper than most research submarines go.",
            "A whale fall feeds a whole ecosystem for decades. One ending becomes a hundred beginnings.",
        )
        if (profile.settings.personalization) {
            val day = Schedule.todayIndex()
            facts[Math.floorMod(day, facts.size)]
        } else facts[0]
    }
    PixelCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), accent = WhaleBlue.copy(alpha = 0.5f)) {
        Column {
            Text("FROM THE DEEP", style = MaterialTheme.typography.labelSmall, color = WhaleBlue)
            Spacer(Modifier.height(8.dp))
            Text(fact, style = MaterialTheme.typography.bodyMedium, color = Cream)
        }
    }
}

@Composable
private fun WeekStrip(profile: Profile) {
    val today = Schedule.todayIndex()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceWater.copy(alpha = 0.75f))
            .border(1.dp, KelpLine, RoundedCornerShape(16.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (offset in 6 downTo 0) {
            val day = today - offset
            val rec = profile.days[day]
            val filled = (rec?.answered ?: 0) > 0
            val label = Schedule.dateFor(day).dayOfWeek.name.take(1)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = Mist)
                Spacer(Modifier.height(5.dp))
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (filled) Cyan else DeepWater)
                        .border(1.dp, if (filled) Cyan else KelpLine, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (filled) {
                        PixelIcon(PxIcon.WHALE, Abyss, size = 17.dp)
                    } else {
                        Text("·", fontSize = 13.sp, color = Mist)
                    }
                }
            }
        }
    }
}