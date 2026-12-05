package com.whalion.deep.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whalion.deep.data.Profile
import com.whalion.deep.data.ResearchResult
import com.whalion.deep.data.ResearchSnippet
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

@Composable
fun ResearchScreen(
    profile: Profile,
    result: ResearchResult?,
    busy: Boolean,
    initialQuery: String,
    onSearch: (String, Boolean) -> Unit,
    onBack: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var online by rememberSaveable { mutableStateOf(profile.settings.onlineResearch) }
    var lastSubmitted by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current

    fun submit() {
        if (query.trim().length >= 2 && !busy && query.trim() != lastSubmitted) {
            lastSubmitted = query.trim()
            onSearch(query, online)
        }
    }

    LaunchedEffect(initialQuery) {
        if (initialQuery.trim().length >= 2 && lastSubmitted.isBlank()) {
            query = initialQuery
            lastSubmitted = initialQuery.trim()
            onSearch(initialQuery, online)
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Open Water",
            subtitle = "Local first · sources cited",
            onBack = onBack,
        )
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(90) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("What are you looking for?", color = Mist) },
                    placeholder = { Text("Blue whale, Lagos, Rubber Soul…", color = Mist.copy(alpha = 0.55f)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Cream),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Search,
                    ),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Cyan,
                        unfocusedBorderColor = KelpLine,
                        focusedContainerColor = SurfaceWater,
                        unfocusedContainerColor = SurfaceWater,
                        cursorColor = Cyan,
                    ),
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("ASK THE OPEN WEB", style = MaterialTheme.typography.labelSmall, color = Mist)
                        Text(
                            if (online) "Wikipedia · Wiktionary · DuckDuckGo · Open Library · MusicBrainz · Internet Archive · Fandom"
                            else "The bundled Deep Library only. No network request.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Mist.copy(alpha = 0.8f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = online,
                        onCheckedChange = { online = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = DeepWater,
                            checkedTrackColor = Cyan,
                        ),
                    )
                }
            }
            item {
                ChunkyButton(
                    if (busy) "DIVING FOR SOURCES…" else "SEARCH",
                    Modifier.fillMaxWidth(),
                    color = Coral,
                    enabled = !busy && query.trim().length >= 2,
                    onClick = { submit() },
                )
            }
            if (busy) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Cyan, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Searching in parallel. Cached results return instantly.", style = MaterialTheme.typography.bodySmall, color = Mist)
                    }
                }
            }
            val current = result
            if (current != null && !busy) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "RESULTS FOR \"" + current.query + "\"",
                            style = MaterialTheme.typography.labelSmall,
                            color = Gold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            current.tookMs.toString() + " ms" + if (current.cached) " · cached" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = Mist,
                        )
                    }
                }
                if (current.note != null) {
                    item {
                        Text(
                            current.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = Coral,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Coral.copy(alpha = 0.10f))
                                .border(1.dp, Coral.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                        )
                    }
                }
                if (current.local.isNotEmpty()) {
                    item {
                        SectionTitle("DEEP LIBRARY", "OFFLINE")
                    }
                    items(current.local, key = { "local-" + it.title + it.url }) { snippet ->
                        ResearchCard(snippet) {
                            if (snippet.url.startsWith("http")) {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(snippet.url))) }
                            }
                        }
                    }
                }
                if (current.web.isNotEmpty()) {
                    item {
                        SectionTitle("OPEN WATER", "LIVE")
                    }
                    items(current.web, key = { "web-" + it.url + it.title }) { snippet ->
                        ResearchCard(snippet) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(snippet.url))) }
                        }
                    }
                }
                if (current.candidates.isNotEmpty()) {
                    item {
                        SectionTitle("POSSIBLE THREADS", "TAP TO DIVE")
                    }
                    item {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            current.candidates.forEach { candidate ->
                                Text(
                                    candidate,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Cream,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(DeepWater)
                                        .border(1.dp, KelpLine, RoundedCornerShape(10.dp))
                                        .clickable {
                                            query = candidate
                                            lastSubmitted = candidate
                                            onSearch(candidate, online)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
                if (current.local.isEmpty() && current.web.isEmpty() && current.candidates.isEmpty()) {
                    item {
                        PixelCard(Modifier.fillMaxWidth(), accent = Mist) {
                            Column {
                                Text("NO WAKE YET", style = MaterialTheme.typography.labelSmall, color = Mist)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Try a shorter phrase, a single noun, or a name you remember. The Deep Library indexes every Whalion answer and regional field guide.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Cream,
                                )
                            }
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Research is reference only. It never changes a dive score, and there are no accounts, ads, or trackers. Live sources need a network; cached answers and the Deep Library do not.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Mist.copy(alpha = 0.7f),
                    )
                }
            } else if (result == null && !busy) {
                item {
                    PixelCard(Modifier.fillMaxWidth(), accent = Cyan) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PixelIcon(PxIcon.WAVE, Cyan, size = 28.dp)
                                Spacer(Modifier.width(12.dp))
                                Text("LOCAL FIRST", style = MaterialTheme.typography.labelSmall, color = Cyan)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Dives are online-first; the signed Deep Library still catches you offline. Search the story behind a whale, a city, a film, or a song, then open a source to read more.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Cream,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Online lookup is optional and bounded to a few seconds. Results are cached on this device for later dives without a connection.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Mist,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResearchCard(snippet: ResearchSnippet, onOpen: () -> Unit) {
    val accent = when (snippet.source) {
        "WIKIPEDIA", "WIKTIONARY" -> Cyan
        "FANDOM" -> Violet
        "OPEN LIBRARY", "INTERNET ARCHIVE" -> Gold
        "MUSICBRAINZ" -> SeaGreen
        else -> Coral
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceWater)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
            .semantics { contentDescription = "Open " + snippet.title + " from " + snippet.source }
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(snippet.source, style = MaterialTheme.typography.labelSmall, color = accent)
            Spacer(Modifier.weight(1f))
            if (snippet.url.startsWith("http")) Text("↗", color = Mist, fontSize = 13.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(snippet.title, style = MaterialTheme.typography.titleSmall, color = Cream, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(snippet.body, style = MaterialTheme.typography.bodySmall, color = Mist, maxLines = 5, overflow = TextOverflow.Ellipsis)
    }
}

private fun Modifier.horizontalScrollCompat(): Modifier = this.then(
    Modifier
        .background(androidx.compose.ui.graphics.Color.Transparent)
)