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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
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
import com.whalion.deep.ui.theme.SurfaceWater
import com.whalion.deep.ui.theme.WhaleBlue

@Composable
fun AtlasScreen(
    profile: Profile,
    genres: List<Genre>,
    onBack: () -> Unit,
    onPractice: (String) -> Unit,
) {
    var selected by remember { mutableStateOf<Genre?>(null) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                ScreenHeader(
                    title = "The Atlas",
                    subtitle = "Seventeen regions of the whale ocean",
                    onBack = onBack,
                )
                PixelCard(Modifier.fillMaxWidth(), accent = Gold) {
                    Column {
                        Text("CHARTED", style = MaterialTheme.typography.labelSmall, color = Gold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            genres.count { (profile.genreSolved[it.id] ?: 0) > 0 }.toString() + " of " + genres.size + " regions visited",
                            style = MaterialTheme.typography.titleMedium,
                            color = Cream,
                        )
                        Text(
                            "Every solved prompt is another sounding on the map. Legendary residents surface once a region is known well.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Mist,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        items(genres, key = { it.id }) { genre ->
            AtlasCard(genre, profile) { selected = genre }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                "The Atlas is reference only. Nothing is gated, and every region is free to practice.",
                style = MaterialTheme.typography.bodySmall,
                color = Mist.copy(alpha = 0.75f),
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
    }

    val genre = selected
    if (genre != null) {
        val color = remember(genre.color) { Color(android.graphics.Color.parseColor(genre.color)) }
        val solved = profile.genreSolved[genre.id] ?: 0
        AlertDialog(
            onDismissRequest = { selected = null },
            containerColor = SurfaceWater,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(genreIcon(genre.icon), color, size = 28.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(genre.name, style = MaterialTheme.typography.titleMedium, color = Cream)
                        Text(genre.region + " · " + genre.regionDesc, style = MaterialTheme.typography.labelSmall, color = color)
                    }
                }
            },
            text = {
                Column {
                    Text(genre.subtitle, style = MaterialTheme.typography.bodyMedium, color = Cream)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(solved.toString() + " / " + genre.promptCount + " prompts mapped", style = MaterialTheme.typography.labelSmall, color = Cyan)
                        Text(genre.subgenreCount.toString() + " subgenres", style = MaterialTheme.typography.labelSmall, color = Mist)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (solved >= 20) "LEGENDARY RESIDENT · " + genre.legendary
                        else "LEGENDARY RESIDENT · sealed until the region is better known",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (solved >= 20) Gold else Mist,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selected = null; onPractice(genre.id) }) {
                    Text("PRACTICE", color = color)
                }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }) { Text("CLOSE", color = Mist) }
            },
        )
    }
}

@Composable
private fun AtlasCard(genre: Genre, profile: Profile, onClick: () -> Unit) {
    val color = remember(genre.color) { Color(android.graphics.Color.parseColor(genre.color)) }
    val solved = profile.genreSolved[genre.id] ?: 0
    val fraction = if (genre.promptCount == 0) 0f else (solved.toFloat() / genre.promptCount).coerceIn(0f, 1f)
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceWater)
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(14.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(color.copy(alpha = 0.28f), DeepWater))),
            contentAlignment = Alignment.Center,
        ) {
            PixelIcon(genreIcon(genre.icon), color, size = 38.dp, shadow = false)
        }
        Spacer(Modifier.height(10.dp))
        Text(genre.short, style = MaterialTheme.typography.titleSmall, color = Cream, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(genre.region, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(DeepWater),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(5.dp)
                    .background(color),
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            solved.toString() + " / " + genre.promptCount,
            style = MaterialTheme.typography.labelSmall,
            color = Mist,
        )
    }
}
