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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whalion.deep.data.DayRecord
import com.whalion.deep.data.Profile
import com.whalion.deep.data.Schedule
import com.whalion.deep.data.computeStreak
import com.whalion.deep.ui.theme.Coral
import com.whalion.deep.ui.theme.Cream
import com.whalion.deep.ui.theme.Cyan
import com.whalion.deep.ui.theme.DeepWater
import com.whalion.deep.ui.theme.Gold
import com.whalion.deep.ui.theme.KelpLine
import com.whalion.deep.ui.theme.Mist
import com.whalion.deep.ui.theme.SeaGreen
import com.whalion.deep.ui.theme.SurfaceWater
import java.text.NumberFormat
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ArchiveScreen(profile: Profile, onBack: () -> Unit, onOpen: (Int) -> Unit) {
    val today = Schedule.todayIndex()
    val groups = remember(today, profile.days) {
        (today downTo 0).groupBy { YearMonth.from(Schedule.dateFor(it)) }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "The Archive",
            subtitle = "Every daily dive since launch · always free",
            onBack = onBack,
        )
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceWater)
                        .border(1.dp, KelpLine, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ArchiveStat("DIVES", profile.days.count { it.value.answered > 0 }.toString(), Cyan)
                    ArchiveStat("DEPTH", NumberFormat.getIntegerInstance(Locale.US).format(profile.totalDepth * 10) + " m", Gold)
                    ArchiveStat("STREAK", profile.streak.toString() + " d", Coral)
                    ArchiveStat("BEST", meters(profile.bestDepth), SeaGreen)
                }
                Spacer(Modifier.height(8.dp))
            }
            groups.forEach { (month, days) ->
                item(key = month.toString()) {
                    Text(
                        month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold,
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                    )
                }
                items(days, key = { it }) { day ->
                    ArchiveRow(
                        day = day,
                        record = profile.days[day],
                        isToday = day == today,
                        onClick = { onOpen(day) },
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ArchiveStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Mist)
    }
}

@Composable
private fun ArchiveRow(day: Int, record: DayRecord?, isToday: Boolean, onClick: () -> Unit) {
    val date = Schedule.dateFor(day)
    val done = (record?.answered ?: 0) > 0
    val accent = if (done) Cyan else KelpLine
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceWater.copy(alpha = 0.8f))
            .border(1.dp, if (isToday) Gold else accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(DeepWater),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (done) Cyan else Mist,
                )
                Text(
                    date.dayOfWeek.name.take(3),
                    style = MaterialTheme.typography.labelSmall,
                    color = Mist.copy(alpha = 0.7f),
                    fontSize = 8.sp,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (isToday) "TODAY" else date.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isToday) Gold else Cream,
                )
                if (isToday) {
                    Spacer(Modifier.width(6.dp))
                    Text("●", fontSize = 9.sp, color = Coral)
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                if (done) {
                    (record?.answered ?: 0).toString() + " answers · " +
                        (record?.gems ?: 0).toString() + " gems · " +
                        (record?.traps ?: 0).toString() + " traps" +
                        if ((record?.strikes ?: 0) == 0) " · no hearts lost" else ""
                } else "Not dived yet · tap to open",
                style = MaterialTheme.typography.labelSmall,
                color = Mist,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                if (done) NumberFormat.getIntegerInstance(Locale.US).format((record?.depth ?: 0) * 10) + " m" else "—",
                style = MaterialTheme.typography.titleSmall,
                color = if (done) Cyan else Mist.copy(alpha = 0.5f),
            )
            Text("DEPTH", style = MaterialTheme.typography.labelSmall, color = Mist.copy(alpha = 0.6f))
        }
    }
}
