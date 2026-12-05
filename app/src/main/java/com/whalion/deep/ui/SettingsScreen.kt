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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whalion.deep.BuildConfig
import com.whalion.deep.data.ContentUpdater
import com.whalion.deep.data.Profile
import com.whalion.deep.data.Settings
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    profile: Profile,
    contentVersion: Int,
    integrityOk: Boolean,
    onBack: () -> Unit,
    onChange: (Settings) -> Unit,
    onReplayTutorial: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val s = profile.settings

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        item {
            ScreenHeader(title = "Settings", subtitle = "Free forever · live or offline", onBack = onBack)
        }
        item {
            SectionTitle("LOOK & FEEL")
            ToggleRow(
                title = "Pixel headings",
                blurb = "Use the chunky Press Start 2P typeface for headings and numbers. Body text stays readable.",
                checked = s.pixelFont,
                onChange = { onChange(s.copy(pixelFont = it)) },
            )
            ToggleRow(
                title = "Dyslexia-friendly body text",
                blurb = "Switch body copy to OpenDyslexic and add a little line spacing.",
                checked = s.dyslexicFont,
                onChange = { onChange(s.copy(dyslexicFont = it)) },
            )
            ToggleRow(
                title = "Reduce motion & data",
                blurb = "Stop the drifting ocean and whale bobbing. The game is fully playable without animation.",
                checked = s.dataSaver,
                onChange = { onChange(s.copy(dataSaver = it)) },
            )
            ToggleRow(
                title = "Living questions (online)",
                blurb = "Assemble every mode — Daily, Archive, Practice, Unlimited and Party — from live Wikipedia category lists and an open country atlas, ranked by real attention. Answers are checked against the source. In a tunnel, Whalion falls back to the signed offline bank.",
                checked = s.liveQuestions,
                onChange = { onChange(s.copy(liveQuestions = it)) },
            )
            ToggleRow(
                title = "Open Water online lookup",
                blurb = "When you search from Open Water, ask Wikipedia, Wiktionary, DuckDuckGo, Open Library, MusicBrainz, Internet Archive and Fandom in parallel. Results are cached; the Deep Library needs no network.",
                checked = s.onlineResearch,
                onChange = { onChange(s.copy(onlineResearch = it)) },
            )
            Spacer(Modifier.height(10.dp))
            SectionTitle("SOUND & TOUCH")
            ToggleRow(
                title = "Chiptune dive songs & cues",
                blurb = "A generated melody plus short pixel sounds for correct answers, heart losses, ticks and the final bell. No audio downloads.",
                checked = s.sound,
                onChange = { onChange(s.copy(sound = it)) },
            )
            ToggleRow(
                title = "Haptics",
                blurb = "A soft tick when answers land and a heavier pulse when a heart drops.",
                checked = s.haptics,
                onChange = { onChange(s.copy(haptics = it)) },
            )
            Spacer(Modifier.height(10.dp))
            SectionTitle("DAILY RHYTHM")
            ToggleRow(
                title = "Daily reminder",
                blurb = "One notification a day at 09:00 local time while the daily is unplayed. Nothing else.",
                checked = s.notifications,
                onChange = { onChange(s.copy(notifications = it)) },
            )
            Text(
                "Android may need notification permission. You can revoke it at any time in system settings.",
                style = MaterialTheme.typography.labelSmall,
                color = Mist.copy(alpha = 0.7f),
                modifier = Modifier.padding(bottom = 6.dp),
            )
            Spacer(Modifier.height(10.dp))
            SectionTitle("PERSONALIZATION & PRIVACY")
            ToggleRow(
                title = "On-device hints",
                blurb = "Suggest a practice genre from what you play least, soften Unlimited when accuracy dips, and tune the tutorial. Computed on this device only, and never affects scoring.",
                checked = s.personalization,
                onChange = { onChange(s.copy(personalization = it)) },
            )
            PixelCard(Modifier.fillMaxWidth(), accent = KelpLine) {
                Column {
                    Text("PRIVACY, PLAINLY", style = MaterialTheme.typography.labelSmall, color = Cyan)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Whalion has no accounts, no ads, no trackers and no analytics SDKs. Your profile, streaks and settings live in this app's private storage. With Living questions on, prompt sets are assembled from Wikipedia and cached; a guess already in the set is checked on-device, and a new spelling is verified online. Open Water sends only the words you search. No profile, device ID or play history is uploaded. Turn both online options off and the signed offline bank still works.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Cream,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            SectionTitle("YOUR DATA")
            ActionRow("Export profile as JSON", "Shares a readable copy of your dives and settings.", Cyan, onExport)
            ActionRow("Replay the pixel tutorial", "The whale guide will walk you through the rules again.", Gold, onReplayTutorial)
            ActionRow("Delete everything", "Wipes local progress, streaks, creatures and settings. Cannot be undone.", Coral) { confirmDelete = true }
            Spacer(Modifier.height(10.dp))
            SectionTitle("CONTENT & UPDATES")
            PixelCard(Modifier.fillMaxWidth(), accent = if (integrityOk) SeaGreen else Coral) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PixelIcon(if (integrityOk) PxIcon.CHECK else PxIcon.BOLT, if (integrityOk) SeaGreen else Coral, size = 18.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (integrityOk) "Signed content verified" else "Content integrity check failed",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (integrityOk) SeaGreen else Coral,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Bundled content version " + contentVersion + " · database " + BuildConfig.BUNDLED_CONTENT_VERSION + " · app " + BuildConfig.VERSION_NAME,
                        style = MaterialTheme.typography.labelSmall,
                        color = Mist,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Answers are stored as salted hashes and encrypted text. The manifest is HMAC-signed so tampered content is rejected before play.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Cream,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ChunkyButton(
                            if (checking) "CHECKING…" else "CHECK FOR UPDATES",
                            Modifier.weight(1f),
                            color = Cyan,
                            enabled = !checking,
                            onClick = {
                                scope.launch {
                                    checking = true
                                    updateMessage = null
                                    val result = withContext(Dispatchers.IO) { ContentUpdater.check(contentVersion) }
                                    checking = false
                                    updateMessage = result.fold(
                                        onSuccess = { info ->
                                            if (info == null) "No update available. This build is self-contained."
                                            else "Content " + info.availableVersion + " is available (" + info.bytes / 1024 + " KB). A future build can install it after signature verification."
                                        },
                                        onFailure = { "Update check failed. The offline content is unaffected." },
                                    )
                                }
                            },
                        )
                        if (checking) {
                            Spacer(Modifier.width(10.dp))
                            CircularProgressIndicator(Modifier.size(22.dp), color = Cyan, strokeWidth = 2.dp)
                        }
                    }
                    if (updateMessage != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(updateMessage ?: "", style = MaterialTheme.typography.labelSmall, color = Mist)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            SectionTitle("ACCESSIBILITY")
            PixelCard(Modifier.fillMaxWidth(), accent = Violet.copy(alpha = 0.5f)) {
                Column {
                    Text("BUILT TO BE USED", style = MaterialTheme.typography.labelSmall, color = Violet)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Every control is at least 48 dp and labelled for TalkBack. Hearts, tiers, the 25-second clock and progress bars carry spoken descriptions. The timer always shows its number, never colour alone. No dragging is required. Voice input and switch access use standard Android services; answers can be typed, spoken or entered with a switch keyboard. The pixel typeface is optional, body text can use OpenDyslexic, and Reduce motion stops ambient animation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Cream,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            SectionTitle("ABOUT")
            Text(
                "Whalion is a free daily reverse-trivia game: seven prompts, three lives, and the most obscure valid answer wins the deepest water. Wrong guesses are free; the clock is the only shark. It is a loving, whale-shaped adaptation of Krillion's daily format. Every prompt, fact and creature here is original; the rules are a tribute.",
                style = MaterialTheme.typography.bodySmall,
                color = Mist,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Text(
                "Widgets: add Whalion from your launcher. Quick Settings: add the Whale dive tile for one-tap access. Network is used only when you start a Living dive, check for content, or search Open Water.",
                style = MaterialTheme.typography.labelSmall,
                color = Mist.copy(alpha = 0.75f),
            )
            Spacer(Modifier.height(28.dp))
            Text(
                "Made for the deep. Version " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")",
                style = MaterialTheme.typography.labelSmall,
                color = Mist.copy(alpha = 0.5f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            )
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = SurfaceWater,
            title = { Text("Delete all local data?", style = MaterialTheme.typography.titleMedium, color = Cream) },
            text = {
                Text(
                    "This erases your streak, every logged dive, all creatures, achievements and settings. There is no cloud copy to restore.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Mist,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("DELETE", color = Coral) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("KEEP MY OCEAN", color = Cyan) }
            },
        )
    }
}

@Composable
private fun ToggleRow(title: String, blurb: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceWater)
            .border(1.dp, KelpLine, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = Cream)
            Spacer(Modifier.height(2.dp))
            Text(blurb, style = MaterialTheme.typography.labelSmall, color = Mist)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DeepWater,
                checkedTrackColor = Cyan,
                uncheckedThumbColor = Mist,
                uncheckedTrackColor = DeepWater,
                uncheckedBorderColor = KelpLine,
            ),
        )
    }
}

@Composable
private fun ActionRow(title: String, blurb: String, color: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceWater)
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = color)
            Spacer(Modifier.height(2.dp))
            Text(blurb, style = MaterialTheme.typography.labelSmall, color = Mist)
        }
        PixelIcon(PxIcon.ARROW, color, size = 14.dp)
    }
}