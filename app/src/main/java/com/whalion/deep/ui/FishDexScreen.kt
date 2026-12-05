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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whalion.deep.data.Creature
import com.whalion.deep.data.Profile
import com.whalion.deep.ui.theme.Coral
import com.whalion.deep.ui.theme.Cream
import com.whalion.deep.ui.theme.Cyan
import com.whalion.deep.ui.theme.DeepWater
import com.whalion.deep.ui.theme.Gold
import com.whalion.deep.ui.theme.KelpLine
import com.whalion.deep.ui.theme.Mist
import com.whalion.deep.ui.theme.SurfaceWater
import com.whalion.deep.ui.theme.Violet
import com.whalion.deep.ui.theme.WhaleBlue

private val ZoneNames = listOf("", "Sunlit Shelf", "Twilight Drift", "Midnight Trench", "Abyssal Plain", "Hadal Garden")

@Composable
fun FishDexScreen(
    profile: Profile,
    creatures: List<Creature>,
    onBack: () -> Unit,
) {
    var selected by remember { mutableStateOf<Creature?>(null) }
    val seen = profile.seenCreatures.toSet()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        item {
            ScreenHeader(
                title = "The Fish-Dex",
                subtitle = profile.seenCreatures.size.toString() + " of " + creatures.size + " residents logged",
                onBack = onBack,
            )
            PixelCard(Modifier.fillMaxWidth(), accent = WhaleBlue) {
                Column {
                    Text("RESIDENT LOG", style = MaterialTheme.typography.labelSmall, color = WhaleBlue)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Every completed dive can surface one new deep-sea resident. Deeper lifetime depths unlock rarer zones.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Cream,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("LOGGED " + seen.size, style = MaterialTheme.typography.labelMedium, color = Cyan)
                        Text("ZONES 5", style = MaterialTheme.typography.labelMedium, color = Violet)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        (1..5).forEach { zone ->
            val residents = creatures.filter { it.zone == zone }
            val known = residents.count { seen.contains(it.id) }
            item(key = "zone" + zone) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("ZONE " + zone, style = MaterialTheme.typography.labelSmall, color = Gold)
                    Spacer(Modifier.width(8.dp))
                    Text(ZoneNames[zone], style = MaterialTheme.typography.titleSmall, color = Cream)
                    Spacer(Modifier.weight(1f))
                    Text(known.toString() + " / " + residents.size, style = MaterialTheme.typography.labelSmall, color = Mist)
                }
            }
            residents.chunked(3).forEachIndexed { index, row ->
                item(key = "z" + zone + "r" + index) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { creature ->
                            CreatureCard(creature, seen.contains(creature.id), Modifier.weight(1f)) {
                                if (seen.contains(creature.id)) selected = creature
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
        item {
            Text(
                "Locked silhouettes are residents you have not met. They are cosmetic only and never affect scoring.",
                style = MaterialTheme.typography.bodySmall,
                color = Mist.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 20.dp),
            )
        }
    }

    val creature = selected
    if (creature != null) {
        AlertDialog(
            onDismissRequest = { selected = null },
            containerColor = SurfaceWater,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(creatureIcon(creature.zone), Cyan, size = 32.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(creature.name, style = MaterialTheme.typography.titleMedium, color = Cream)
                        Text(
                            "ZONE " + creature.zone + " · " + ZoneNames[creature.zone],
                            style = MaterialTheme.typography.labelSmall,
                            color = Cyan,
                        )
                    }
                }
            },
            text = {
                Text(creature.fact, style = MaterialTheme.typography.bodyMedium, color = Cream)
            },
            confirmButton = {
                TextButton(onClick = { selected = null }) { Text("CLOSE", color = Cyan) }
            },
        )
    }
}

@Composable
private fun CreatureCard(creature: Creature, seen: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (seen) SurfaceWater else DeepWater.copy(alpha = 0.6f))
            .border(1.dp, if (seen) Cyan.copy(alpha = 0.35f) else KelpLine, RoundedCornerShape(14.dp))
            .clickable(enabled = seen) { onClick() }
            .semantics {
                contentDescription = if (seen) creature.name + ", logged resident" else "Undiscovered resident, zone " + creature.zone
            }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (seen) Cyan.copy(alpha = 0.08f) else DeepWater),
            contentAlignment = Alignment.Center,
        ) {
            PixelIcon(
                if (seen) creatureIcon(creature.zone) else PxIcon.LOCK,
                if (seen) Cyan else Mist.copy(alpha = 0.5f),
                size = 27.dp,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (seen) creature.name else "Undiscovered",
            style = MaterialTheme.typography.labelSmall,
            color = if (seen) Cream else Mist.copy(alpha = 0.6f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
