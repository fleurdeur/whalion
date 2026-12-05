package com.whalion.deep.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.whalion.deep.ui.theme.Abyss

enum class PxIcon {
    MENU, CLOSE, BACK, SOUND_ON, SOUND_OFF, GEAR, HEART, HEART_CRACKED,
    TIMER, DIVE, MIC, HOME, ATLAS, FISH, PUFFER, INFINITY, ARCHIVE,
    CHART, GLOBE, TROPHY, STAR, FLAME, BOOK, GEM, CHECK, ARROW, PLAY,
    SHARE, DOWNLOAD, UPLOAD, TRASH, LOCK, BOLT, WAVE, FILM, MUSIC,
    ART, SCIENCE, FOOD, TOOL, TECH, GAME, LETTER, MUSEUM, SPARKLE, WHALE
}

private val grids: Map<PxIcon, List<String>> = mapOf(
    PxIcon.MENU to listOf(
        "11111111",
        "........",
        "11111111",
        "........",
        "11111111",
    ),
    PxIcon.CLOSE to listOf(
        "11....11",
        ".11..11.",
        "..1111..",
        "...11...",
        "..1111..",
        ".11..11.",
        "11....11",
    ),
    PxIcon.BACK to listOf(
        "....11..",
        "...11...",
        "..11....",
        ".111111.",
        "..11....",
        "...11...",
        "....11..",
    ),
    PxIcon.SOUND_ON to listOf(
        "...11...",
        "..111...",
        ".1111.1.",
        "11111..1",
        "11111..1",
        ".1111.1.",
        "..111...",
        "...11...",
    ),
    PxIcon.SOUND_OFF to listOf(
        "...11...",
        "..111...",
        ".1111...",
        "11111.11",
        "11111..1",
        ".1111.11",
        "..111...",
        "...11...",
    ),
    PxIcon.GEAR to listOf(
        "..1..1..",
        ".111111.",
        ".11..11.",
        "11....11",
        "11....11",
        ".11..11.",
        ".111111.",
        "..1..1..",
    ),
    PxIcon.HEART to listOf(
        ".11..11.",
        "11111111",
        "11111111",
        ".111111.",
        "..1111..",
        "...11...",
    ),
    PxIcon.HEART_CRACKED to listOf(
        ".11..11.",
        "111.1111",
        "1111.111",
        ".111.11.",
        "..11.1..",
        "...1.1..",
    ),
    PxIcon.TIMER to listOf(
        "..1111..",
        ".1....1.",
        "1..11..1",
        "1..11..1",
        "1......1",
        ".1....1.",
        "..1111..",
        "...11...",
    ),
    PxIcon.DIVE to listOf(
        "...11...",
        "...11...",
        "...11...",
        "...11...",
        ".111111.",
        "..1111..",
        "...11...",
    ),
    PxIcon.MIC to listOf(
        "..111...",
        "..111...",
        "..111...",
        "..111...",
        ".11111..",
        "..111...",
        "...1....",
        "..111...",
    ),
    PxIcon.HOME to listOf(
        "...11...",
        "..1111..",
        ".111111.",
        "11111111",
        ".111111.",
        ".11..11.",
        ".11..11.",
    ),
    PxIcon.ATLAS to listOf(
        "11111111",
        "1..11..1",
        "1.1111.1",
        "1..11..1",
        "1.1..1.1",
        "1.1111.1",
        "1..11..1",
        "11111111",
    ),
    PxIcon.FISH to listOf(
        "........",
        "...111..",
        ".1111111",
        "111111.1",
        ".1111111",
        "...111..",
        "........",
    ),
    PxIcon.PUFFER to listOf(
        "..1..1..",
        ".1.11.1.",
        "..1111..",
        "11111111",
        "11.11.11",
        "..1111..",
        ".1.11.1.",
        "..1..1..",
    ),
    PxIcon.INFINITY to listOf(
        "........",
        ".11..11.",
        "1..11..1",
        "1..11..1",
        ".11..11.",
        "........",
    ),
    PxIcon.ARCHIVE to listOf(
        "11111111",
        "1......1",
        "11111111",
        ".111111.",
        ".1....1.",
        ".1.11.1.",
        ".1....1.",
        ".111111.",
    ),
    PxIcon.CHART to listOf(
        "......11",
        "....1.11",
        "..1.1.11",
        "1.1.1.11",
        "11111111",
        "11111111",
    ),
    PxIcon.GLOBE to listOf(
        "..1111..",
        ".1.11.1.",
        "1..11..1",
        "11111111",
        "1..11..1",
        ".1.11.1.",
        "..1111..",
    ),
    PxIcon.TROPHY to listOf(
        ".111111.",
        "11....11",
        "11....11",
        ".111111.",
        "...11...",
        "...11...",
        "..1111..",
    ),
    PxIcon.STAR to listOf(
        "...11...",
        "...11...",
        "11111111",
        ".111111.",
        "..1111..",
        ".11..11.",
        "11....11",
    ),
    PxIcon.FLAME to listOf(
        "...1....",
        "..11....",
        "..111...",
        ".11111..",
        ".111111.",
        "1111111.",
        ".11111..",
    ),
    PxIcon.BOOK to listOf(
        ".111111.",
        ".1....1.",
        ".1.11.1.",
        ".1....1.",
        ".1.11.1.",
        ".1....1.",
        ".111111.",
    ),
    PxIcon.GEM to listOf(
        "..1111..",
        ".1....1.",
        "1......1",
        "1......1",
        ".1....1.",
        "..1111..",
    ),
    PxIcon.CHECK to listOf(
        "......11",
        ".....11.",
        "....11..",
        "11.11...",
        ".111....",
        "..1.....",
    ),
    PxIcon.ARROW to listOf(
        "...11...",
        "...11...",
        "...11...",
        "11111111",
        ".111111.",
        "..1111..",
        "...11...",
    ),
    PxIcon.PLAY to listOf(
        "11......",
        "1111....",
        "111111..",
        "11111111",
        "111111..",
        "1111....",
        "11......",
    ),
    PxIcon.SHARE to listOf(
        "...11...",
        "..1111..",
        ".111111.",
        "...11...",
        "...11...",
        "..1111..",
        ".111111.",
    ),
    PxIcon.DOWNLOAD to listOf(
        "...11...",
        "...11...",
        "...11...",
        "11111111",
        ".111111.",
        "..1111..",
        "...11...",
        "........",
        "11111111",
    ),
    PxIcon.UPLOAD to listOf(
        "...11...",
        "..1111..",
        ".111111.",
        "11111111",
        "...11...",
        "...11...",
        "...11...",
        "........",
        "11111111",
    ),
    PxIcon.TRASH to listOf(
        "..1111..",
        "11111111",
        "........",
        ".1.11.1.",
        ".1.11.1.",
        ".1.11.1.",
        ".111111.",
    ),
    PxIcon.LOCK to listOf(
        "..1111..",
        ".1....1.",
        ".1....1.",
        "11111111",
        "11111111",
        "11.11.11",
        "11111111",
    ),
    PxIcon.BOLT to listOf(
        "...111..",
        "..111...",
        ".111....",
        "111111..",
        "...111..",
        "..111...",
        ".11.....",
    ),
    PxIcon.WAVE to listOf(
        "........",
        "..1..1..",
        ".1.11.1.",
        "1.1111.1",
        ".111111.",
        "..1111..",
    ),
    PxIcon.FILM to listOf(
        "11111111",
        "1.1..1.1",
        "11111111",
        "1......1",
        "1.1111.1",
        "1......1",
        "11111111",
    ),
    PxIcon.MUSIC to listOf(
        "....1111",
        "....1..1",
        "....1..1",
        ".1111..1",
        "11111.11",
        "11111.11",
        ".111....",
    ),
    PxIcon.ART to listOf(
        "..1111..",
        ".1....1.",
        "1..11..1",
        "1.1111.1",
        "1..11..1",
        ".1....1.",
        "..1111..",
    ),
    PxIcon.SCIENCE to listOf(
        "..1111..",
        "...11...",
        "...11...",
        "..1111..",
        ".111111.",
        "11111111",
        ".111111.",
    ),
    PxIcon.FOOD to listOf(
        "..1111..",
        ".1....1.",
        "1......1",
        "1......1",
        ".1....1.",
        "..1111..",
        "...11...",
    ),
    PxIcon.TOOL to listOf(
        "...111..",
        "..111...",
        ".111....",
        "1111....",
        ".1111...",
        "..1111..",
        "...111..",
    ),
    PxIcon.TECH to listOf(
        "11111111",
        "1......1",
        "1.1111.1",
        "1.1..1.1",
        "1.1111.1",
        "1......1",
        "11111111",
    ),
    PxIcon.GAME to listOf(
        "........",
        "11111111",
        "1.1..1.1",
        "11111111",
        "1.1..1.1",
        "11111111",
        "........",
    ),
    PxIcon.LETTER to listOf(
        "..1111..",
        ".1....1.",
        ".1....1.",
        ".111111.",
        ".1....1.",
        ".1....1.",
        ".1....1.",
    ),
    PxIcon.MUSEUM to listOf(
        "...11...",
        "..1111..",
        ".111111.",
        "11111111",
        "1.1..1.1",
        "1.1..1.1",
        "11111111",
    ),
    PxIcon.SPARKLE to listOf(
        "...1....",
        "...1....",
        ".1.1.1..",
        "..111...",
        ".11111..",
        "..111...",
        ".1.1.1..",
        "...1....",
    ),
    PxIcon.WHALE to listOf(
        "........",
        "..1111..",
        ".111111.",
        "11111111",
        "11.111.1",
        "111111..",
        ".1111...",
        "..11....",
    ),
)

/** A deliberately chunky, bitmap-drawn icon. No emoji and no generic Material glyphs. */
@Composable
fun PixelIcon(
    icon: PxIcon,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    shadow: Boolean = true,
) {
    val grid = grids[icon] ?: grids[PxIcon.WAVE]!!
    Canvas(
        modifier
            .size(size)
            .clearAndSetSemantics { },
    ) {
        val cols = grid.maxOf { it.length }.coerceAtLeast(1)
        val rows = grid.size
        val cell = minOf(this.size.width / cols, this.size.height / rows)
        val ox = (this.size.width - cell * cols) / 2f
        val oy = (this.size.height - cell * rows) / 2f
        for (y in rows - 1 downTo 0) {
            val row = grid[y]
            for (x in row.indices) {
                if (row[x] != '1') continue
                if (shadow) {
                    drawRect(
                        color = Abyss.copy(alpha = 0.7f),
                        topLeft = Offset(ox + x * cell + cell * 0.30f, oy + y * cell + cell * 0.30f),
                        size = Size(cell, cell),
                    )
                }
                drawRect(
                    color = tint,
                    topLeft = Offset(ox + x * cell, oy + y * cell),
                    size = Size(cell, cell),
                )
            }
        }
    }
}

fun genreIcon(icon: Int): PxIcon = when (icon) {
    0 -> PxIcon.LETTER
    1 -> PxIcon.ATLAS
    2 -> PxIcon.MUSEUM
    3 -> PxIcon.STAR
    4 -> PxIcon.MUSIC
    5 -> PxIcon.ART
    6 -> PxIcon.TROPHY
    7 -> PxIcon.FILM
    8 -> PxIcon.GLOBE
    9 -> PxIcon.GAME
    10 -> PxIcon.SPARKLE
    11 -> PxIcon.WHALE
    12 -> PxIcon.SCIENCE
    13 -> PxIcon.FOOD
    14 -> PxIcon.TOOL
    15 -> PxIcon.TECH
    16 -> PxIcon.BOOK
    else -> PxIcon.WAVE
}

fun tierIcon(tier: Int): PxIcon = when (tier) {
    1 -> PxIcon.WAVE
    2 -> PxIcon.BOLT
    3 -> PxIcon.FISH
    4 -> PxIcon.FISH
    5 -> PxIcon.WHALE
    6 -> PxIcon.GEM
    else -> PxIcon.TIMER
}

fun achievementIcon(id: String): PxIcon = when (id) {
    "first_dive" -> PxIcon.WHALE
    "depth_1000" -> PxIcon.STAR
    "depth_3000" -> PxIcon.WAVE
    "depth_5000" -> PxIcon.LOCK
    "perfect" -> PxIcon.TROPHY
    "streak_3", "streak_7", "streak_30" -> PxIcon.FLAME
    "gem_first", "gem_10" -> PxIcon.GEM
    "trap_5" -> PxIcon.BOLT
    "answers_100" -> PxIcon.CHART
    "dives_25" -> PxIcon.ATLAS
    "party_1" -> PxIcon.PUFFER
    "atlas_5" -> PxIcon.GLOBE
    "fish_10" -> PxIcon.FISH
    else -> PxIcon.SPARKLE
}

fun questIcon(id: String): PxIcon = when (id) {
    "dive" -> PxIcon.DIVE
    "answers" -> PxIcon.LETTER
    "gem" -> PxIcon.GEM
    "big" -> PxIcon.TROPHY
    "clean" -> PxIcon.CHECK
    "unlimited" -> PxIcon.INFINITY
    "practice" -> PxIcon.ATLAS
    else -> PxIcon.STAR
}

fun creatureIcon(zone: Int): PxIcon = when (zone) {
    1 -> PxIcon.FISH
    2 -> PxIcon.PUFFER
    3 -> PxIcon.WHALE
    4 -> PxIcon.SPARKLE
    5 -> PxIcon.GEM
    else -> PxIcon.WAVE
}
