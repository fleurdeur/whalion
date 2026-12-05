package com.whalion.deep.ui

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whalion.deep.data.LanUi
import com.whalion.deep.data.PartyPlayer
import com.whalion.deep.data.PartyUi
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
import com.whalion.deep.ui.theme.Violet

private val BotNames = listOf("Mako Bot", "Puffer Bot", "Narwhal Bot")

@Composable
fun PartyScreen(
    party: PartyUi?,
    profile: Profile,
    lan: LanUi,
    onBack: () -> Unit,
    onPrepare: (List<PartyPlayer>, Int, Boolean) -> Unit,
    onStart: () -> Unit,
    onHostLan: (String, Int, Boolean, Int) -> Unit,
    onStartLan: () -> Unit,
    onJoinLan: (String, String, String) -> Unit,
    onLeaveLan: () -> Unit,
    onSubmit: (String) -> Unit,
    onPass: () -> Unit,
    onContinue: () -> Unit,
    onClose: () -> Unit,
) {
    if (party == null) {
        PartyLobby(
            profile = profile,
            lan = lan,
            onBack = onBack,
            onPrepare = onPrepare,
            onStart = onStart,
            onHostLan = onHostLan,
            onJoinLan = onJoinLan,
        )
        return
    }
    if (party.finished) {
        PartyResults(party, onClose, onBack)
        return
    }
    if (!party.started || party.prompts.isEmpty()) {
        if (lan.hosting) {
            LanHostLobby(
                party = party,
                lan = lan,
                onStart = onStartLan,
                onLeave = { onLeaveLan(); onBack() },
            )
            return
        }
        if (lan.connected) {
            LanGuestLobby(
                party = party,
                lan = lan,
                onLeave = { onLeaveLan(); onBack() },
            )
            return
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Cyan)
            Spacer(Modifier.height(14.dp))
            Text("Dropping the needle…", style = MaterialTheme.typography.bodyMedium, color = Mist)
            Spacer(Modifier.height(14.dp))
            Text("ROOM " + party.code, style = MaterialTheme.typography.labelSmall, color = Gold)
        }
        return
    }
    val lanActive = lan.hosting || lan.connected
    val myIndex = if (lanActive) lan.myIndex else null
    val canPlay = !lanActive || myIndex == null || party.active == myIndex
    val canContinue = !lan.connected
    PartyBoard(party, canPlay, canContinue, onSubmit, onPass, onContinue, onBack)
}

@Composable
private fun PartyLobby(
    profile: Profile,
    lan: LanUi,
    onBack: () -> Unit,
    onPrepare: (List<PartyPlayer>, Int, Boolean) -> Unit,
    onStart: () -> Unit,
    onHostLan: (String, Int, Boolean, Int) -> Unit,
    onJoinLan: (String, String, String) -> Unit,
) {
    var lanTab by rememberSaveable { mutableStateOf("LOCAL") }
    var name1 by rememberSaveable { mutableStateOf("You") }
    var name2 by rememberSaveable { mutableStateOf("Podmate") }
    var name3 by rememberSaveable { mutableStateOf("") }
    var name4 by rememberSaveable { mutableStateOf("") }
    var playerCount by rememberSaveable { mutableIntStateOf(2) }
    var botCount by rememberSaveable { mutableIntStateOf(0) }
    var rounds by rememberSaveable { mutableIntStateOf(2) }
    var endless by rememberSaveable { mutableStateOf(false) }

    val names = listOf(name1, name2, name3, name4).take(playerCount).map { it.trim().ifBlank { "Diver" } }
    val totalPlayers = names.size + botCount
    val canStart = totalPlayers in 2..4

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Puffer Party",
            subtitle = if (lanTab == "LAN") "Same Wi-Fi · no internet" else "One device · pass it around",
            onBack = onBack,
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PartyModeTab("LOCAL PASS", lanTab == "LOCAL", Modifier.weight(1f)) { lanTab = "LOCAL" }
            PartyModeTab("WI-FI LAN", lanTab == "LAN", Modifier.weight(1f)) { lanTab = "LAN" }
        }
        if (lanTab == "LAN") {
            LanLobbyForm(lan = lan, onHostLan = onHostLan, onJoinLan = onJoinLan)
            return
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            PixelCard(Modifier.fillMaxWidth(), accent = Coral) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(PxIcon.PUFFER, Coral, size = 34.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("A local room for two to four", style = MaterialTheme.typography.titleMedium, color = Cream)
                        Text(
                            "Seven prompts per round. Fastest mouths win. There is no server — this lobby lives on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Mist,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("DIVERS", style = MaterialTheme.typography.labelSmall, color = Mist)
            Spacer(Modifier.height(6.dp))
            repeat(4) { index ->
                if (index < playerCount) {
                    OutlinedTextField(
                        value = when (index) {
                            0 -> name1
                            1 -> name2
                            2 -> name3
                            else -> name4
                        },
                        onValueChange = {
                            when (index) {
                                0 -> name1 = it.take(14)
                                1 -> name2 = it.take(14)
                                2 -> name3 = it.take(14)
                                else -> name4 = it.take(14)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        label = { Text("Diver " + (index + 1), color = Mist) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Cream),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Cyan,
                            unfocusedBorderColor = KelpLine,
                            focusedContainerColor = SurfaceWater,
                            unfocusedContainerColor = SurfaceWater,
                            cursorColor = Cyan,
                        ),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (playerCount < 4) {
                    Text(
                        "+ ADD DIVER",
                        style = MaterialTheme.typography.labelMedium,
                        color = Cyan,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(DeepWater)
                            .clickable { playerCount++ }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
                if (playerCount > 2) {
                    Text(
                        "REMOVE",
                        style = MaterialTheme.typography.labelMedium,
                        color = Coral,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(DeepWater)
                            .clickable { playerCount-- }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("WHALE BOTS", style = MaterialTheme.typography.labelSmall, color = Mist)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 1, 2).forEach { count ->
                    Text(
                        if (count == 0) "NONE" else count.toString() + " BOT" + if (count > 1) "S" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (botCount == count) DeepWater else Cream,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (botCount == count) Violet else DeepWater)
                            .border(1.dp, if (botCount == count) Violet else KelpLine, RoundedCornerShape(10.dp))
                            .clickable { botCount = count }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("RULES", style = MaterialTheme.typography.labelSmall, color = Mist)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ENDLESS RAPID-FIRE", style = MaterialTheme.typography.labelMedium, color = Cream, modifier = Modifier.weight(1f))
                androidx.compose.material3.Switch(
                    checked = endless,
                    onCheckedChange = { endless = it },
                    colors = androidx.compose.material3.SwitchDefaults.colors(
                        checkedThumbColor = DeepWater,
                        checkedTrackColor = Coral,
                    ),
                )
            }
            Text(
                if (endless) "Prompts keep coming until one diver is left standing. Three strikes and you are out."
                else "Finish the set number of rounds with the deepest score.",
                style = MaterialTheme.typography.bodySmall,
                color = Mist,
            )
            if (!endless) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..3).forEach { value ->
                        Text(
                            value.toString() + if (value == 1) " ROUND" else " ROUNDS",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (rounds == value) DeepWater else Cream,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (rounds == value) Coral else DeepWater)
                                .border(1.dp, if (rounds == value) Coral else KelpLine, RoundedCornerShape(10.dp))
                                .clickable { rounds = value }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            ChunkyButton(
                "OPEN THE ROOM",
                Modifier.fillMaxWidth(),
                color = Coral,
                enabled = canStart,
                onClick = {
                    val players = names.map { PartyPlayer(it) } + BotNames.take(botCount).map {
                        PartyPlayer(it, bot = true, easy = true)
                    }
                    onPrepare(players, rounds, endless)
                    onStart()
                },
            )
            Spacer(Modifier.height(8.dp))
            if (!canStart) {
                Text(
                    "Add at least two divers.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Coral,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "Seven prompts a round, three strikes, and no server. Choose WI-FI LAN for a room across phones on the same network.",
                style = MaterialTheme.typography.bodySmall,
                color = Mist.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun PartyModeTab(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) DeepWater else Cream,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Cyan else DeepWater)
            .border(1.dp, if (selected) Cyan else KelpLine, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
    )
}

@Composable
private fun LanLobbyForm(
    lan: LanUi,
    onHostLan: (String, Int, Boolean, Int) -> Unit,
    onJoinLan: (String, String, String) -> Unit,
) {
    var hostName by rememberSaveable { mutableStateOf("Host") }
    var joinName by rememberSaveable { mutableStateOf("Diver") }
    var code by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var botCount by rememberSaveable { mutableIntStateOf(0) }
    var rounds by rememberSaveable { mutableIntStateOf(2) }
    var endless by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        PixelCard(Modifier.fillMaxWidth(), accent = Cyan) {
            Column {
                Text("SAME WI-FI, DIFFERENT PHONES", style = MaterialTheme.typography.labelSmall, color = Cyan)
                Spacer(Modifier.height(6.dp))
                Text(
                    "One phone hosts the room. Guests join with the four-digit code, or the address shown by the host. Nothing leaves your network.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Cream,
                )
                if (lan.note != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(lan.note, style = MaterialTheme.typography.labelSmall, color = Mist)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("HOST A ROOM", style = MaterialTheme.typography.labelSmall, color = Mist)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = hostName,
            onValueChange = { hostName = it.take(14) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Host name", color = Mist) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Cream),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Cyan,
                unfocusedBorderColor = KelpLine,
                focusedContainerColor = SurfaceWater,
                unfocusedContainerColor = SurfaceWater,
                cursorColor = Cyan,
            ),
        )
        Spacer(Modifier.height(8.dp))
        Text("HOUSE BOTS", style = MaterialTheme.typography.labelSmall, color = Mist)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0, 1, 2).forEach { count ->
                Text(
                    if (count == 0) "NONE" else count.toString() + " BOT" + if (count > 1) "S" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (botCount == count) DeepWater else Cream,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (botCount == count) Violet else DeepWater)
                        .border(1.dp, if (botCount == count) Violet else KelpLine, RoundedCornerShape(10.dp))
                        .clickable { botCount = count }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ENDLESS", style = MaterialTheme.typography.labelSmall, color = Mist, modifier = Modifier.weight(1f))
            androidx.compose.material3.Switch(
                checked = endless,
                onCheckedChange = { endless = it },
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedThumbColor = DeepWater,
                    checkedTrackColor = Coral,
                ),
            )
        }
        if (!endless) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..3).forEach { value ->
                    Text(
                        value.toString() + " ROUND" + if (value > 1) "S" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (rounds == value) DeepWater else Cream,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (rounds == value) Coral else DeepWater)
                            .border(1.dp, if (rounds == value) Coral else KelpLine, RoundedCornerShape(10.dp))
                            .clickable { rounds = value }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        ChunkyButton(
            "HOST WI-FI ROOM",
            Modifier.fillMaxWidth(),
            color = Coral,
            enabled = !lan.joining,
            onClick = { onHostLan(hostName, rounds, endless, botCount) },
        )
        Spacer(Modifier.height(20.dp))
        Text("JOIN A ROOM", style = MaterialTheme.typography.labelSmall, color = Mist)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = joinName,
            onValueChange = { joinName = it.take(14) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Your diver name", color = Mist) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Cream),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Cyan,
                unfocusedBorderColor = KelpLine,
                focusedContainerColor = SurfaceWater,
                unfocusedContainerColor = SurfaceWater,
                cursorColor = Cyan,
            ),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = code,
            onValueChange = { code = it.filter { c -> c.isDigit() }.take(6) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Room code", color = Mist) },
            placeholder = { Text("1234", color = Mist.copy(alpha = 0.5f)) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Cream),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Cyan,
                unfocusedBorderColor = KelpLine,
                focusedContainerColor = SurfaceWater,
                unfocusedContainerColor = SurfaceWater,
                cursorColor = Cyan,
            ),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = address,
            onValueChange = { address = it.take(40) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Host address (optional)", color = Mist) },
            placeholder = { Text("192.168.1.24:47821", color = Mist.copy(alpha = 0.5f)) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(color = Cream),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Cyan,
                unfocusedBorderColor = KelpLine,
                focusedContainerColor = SurfaceWater,
                unfocusedContainerColor = SurfaceWater,
                cursorColor = Cyan,
            ),
        )
        Spacer(Modifier.height(10.dp))
        ChunkyButton(
            if (lan.joining) "SEARCHING THE WATER…" else "FIND & JOIN",
            Modifier.fillMaxWidth(),
            color = Cyan,
            enabled = !lan.joining && code.length >= 4,
            onClick = { onJoinLan(joinName, code, address) },
        )
        if (lan.error != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                lan.error,
                style = MaterialTheme.typography.bodySmall,
                color = Coral,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Coral.copy(alpha = 0.12f))
                    .border(1.dp, Coral.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
            )
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun LanHostLobby(
    party: PartyUi,
    lan: LanUi,
    onStart: () -> Unit,
    onLeave: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Hosting room " + party.code,
            subtitle = "Same Wi-Fi · up to four divers",
            onBack = onLeave,
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            PixelCard(Modifier.fillMaxWidth(), accent = Coral) {
                Column {
                    Text("ROOM CODE", style = MaterialTheme.typography.labelSmall, color = Coral)
                    Text(party.code, style = MaterialTheme.typography.displayLarge, color = Cream)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Guests: open Puffer Party → WI-FI LAN, enter this code, and join.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Mist,
                    )
                    if (lan.address != null) {
                        Spacer(Modifier.height(8.dp))
                        Text("HOST ADDRESS · " + lan.address, style = MaterialTheme.typography.labelSmall, color = Cyan)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("DIVERS (" + party.players.size + " / 4)", style = MaterialTheme.typography.labelSmall, color = Mist)
            Spacer(Modifier.height(6.dp))
            party.players.forEachIndexed { index, player ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceWater)
                        .border(1.dp, KelpLine, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PixelIcon(if (player.bot) PxIcon.PUFFER else PxIcon.WHALE, if (player.bot) Coral else Cyan, size = 16.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        player.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = Cream,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        when {
                            player.bot -> "BOT"
                            index == 0 -> "HOST"
                            else -> "READY"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (index == 0) Gold else SeaGreen,
                    )
                }
            }
            if (party.players.size < 2) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Cyan, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Waiting for another diver, or add a bot next time.", style = MaterialTheme.typography.bodySmall, color = Mist)
                }
            }
            Spacer(Modifier.height(10.dp))
            if (lan.error != null) {
                Text(lan.error, style = MaterialTheme.typography.bodySmall, color = Coral)
                Spacer(Modifier.height(8.dp))
            }
            ChunkyButton(
                "START THE DIVE",
                Modifier.fillMaxWidth(),
                color = Coral,
                enabled = party.players.size >= 2,
                onClick = onStart,
            )
            Spacer(Modifier.height(8.dp))
            ChunkyButton(
                "CLOSE ROOM",
                Modifier.fillMaxWidth(),
                color = Mist,
                onClick = onLeave,
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun LanGuestLobby(
    party: PartyUi,
    lan: LanUi,
    onLeave: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Room " + party.code,
            subtitle = "Connected over Wi-Fi",
            onBack = onLeave,
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            PixelCard(Modifier.fillMaxWidth(), accent = Cyan) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Cyan, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("WAITING FOR THE HOST TO START", style = MaterialTheme.typography.labelSmall, color = Cyan)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Joined as " + (party.players.getOrNull(lan.myIndex ?: -1)?.name ?: "Diver") +
                            ". The host controls when the dive begins.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Mist,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("DIVERS (" + party.players.size + " / 4)", style = MaterialTheme.typography.labelSmall, color = Mist)
            Spacer(Modifier.height(6.dp))
            party.players.forEachIndexed { index, player ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceWater)
                        .border(1.dp, if (index == lan.myIndex) Cyan else KelpLine, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PixelIcon(if (player.bot) PxIcon.PUFFER else PxIcon.WHALE, if (player.bot) Coral else Cyan, size = 16.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        player.name + if (index == lan.myIndex) " (you)" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = Cream,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(if (index == 0) "HOST" else "READY", style = MaterialTheme.typography.labelSmall, color = if (index == 0) Gold else SeaGreen)
                }
            }
            if (lan.error != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    lan.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = Coral,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Coral.copy(alpha = 0.12f))
                        .padding(10.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            ChunkyButton("LEAVE ROOM", Modifier.fillMaxWidth(), color = Mist, onClick = onLeave)
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun PartyBoard(
    party: PartyUi,
    canPlay: Boolean,
    canContinue: Boolean,
    onSubmit: (String) -> Unit,
    onPass: () -> Unit,
    onContinue: () -> Unit,
    onBack: () -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    val active = party.activePlayer
    val reveal = party.reveal
    val prompt = party.current
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DeepWater)
                    .border(1.dp, KelpLine, RoundedCornerShape(12.dp))
                    .clickable { onBack() }
                    .semantics { contentDescription = "Leave party" },
                contentAlignment = Alignment.Center,
            ) {
                Text("✕", color = Mist, fontSize = 16.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("PUFFER PARTY · ROOM " + party.code, style = MaterialTheme.typography.labelSmall, color = Coral)
                Text(
                    if (party.endless) "Endless · prompt " + (party.index + 1)
                    else "Round " + party.round + " / " + party.rounds + " · prompt " + (party.index + 1) + " / " + party.prompts.size,
                    style = MaterialTheme.typography.titleSmall,
                    color = Cream,
                )
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            party.players.chunked(2).forEachIndexed { chunkIndex, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEachIndexed { i, player ->
                        PlayerCard(
                            player = player,
                            active = chunkIndex * 2 + i == party.active,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(6.dp))
            if (prompt != null) {
                PixelCard(Modifier.fillMaxWidth(), accent = if (active?.bot == true) Violet else Coral) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                (active?.name ?: "Diver").uppercase() + "'S TURN",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active?.bot == true) Violet else Coral,
                                modifier = Modifier.weight(1f),
                            )
                            Text(prompt.validCount.toString() + " valid", style = MaterialTheme.typography.labelSmall, color = Mist)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(prompt.text, style = MaterialTheme.typography.titleMedium, color = Cream)
                        if (prompt.hint.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text("HINT · " + prompt.hint, style = MaterialTheme.typography.bodySmall, color = Mist)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (party.message != null) {
                Text(
                    party.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = Coral,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Coral.copy(alpha = 0.12f))
                        .border(1.dp, Coral.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                Spacer(Modifier.height(10.dp))
            }
            if (reveal != null) {
                RevealCompact(reveal, party, canContinue, onContinue)
            } else if (active?.bot == true) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Violet.copy(alpha = 0.10f))
                        .border(1.dp, Violet.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = Violet, strokeWidth = 2.dp)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        active?.name + " is circling the answer…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Cream,
                    )
                }
            } else if (!canPlay) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Cyan.copy(alpha = 0.08f))
                        .border(1.dp, Cyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = Cyan, strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Waiting for " + (active?.name ?: "the next diver") + "…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Cream,
                    )
                }
            } else {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(80) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !party.busy,
                    placeholder = { Text("Whisper an answer…", color = Mist.copy(alpha = 0.7f)) },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Cream),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = {
                        if (!party.busy && input.isNotBlank()) {
                            onSubmit(input)
                            input = ""
                        }
                    }),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Coral,
                        unfocusedBorderColor = KelpLine,
                        focusedContainerColor = SurfaceWater,
                        unfocusedContainerColor = SurfaceWater,
                        cursorColor = Coral,
                    ),
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChunkyButton(
                        "CALL IT",
                        Modifier.weight(1f),
                        color = Coral,
                        enabled = !party.busy && input.isNotBlank(),
                        onClick = {
                            onSubmit(input)
                            input = ""
                        },
                    )
                    Spacer(Modifier.width(10.dp))
                    ChunkyButton(
                        "PASS",
                        Modifier.width(110.dp),
                        color = Mist,
                        enabled = !party.busy,
                        onClick = onPass,
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun PlayerCard(player: PartyPlayer, active: Boolean, modifier: Modifier = Modifier) {
    val dead = player.strikes >= 3
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) Coral.copy(alpha = 0.12f) else SurfaceWater)
            .border(1.dp, if (active) Coral else KelpLine, RoundedCornerShape(14.dp))
            .padding(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelIcon(if (player.bot) PxIcon.PUFFER else PxIcon.WHALE, if (player.bot) Coral else Cyan, size = 16.dp)
            Spacer(Modifier.width(6.dp))
            Text(
                player.name,
                style = MaterialTheme.typography.labelMedium,
                color = if (dead) Mist.copy(alpha = 0.5f) else Cream,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (active) Text("●", color = Coral, fontSize = 10.sp)
        }
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                player.score.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = if (dead) Mist else Cyan,
            )
            Spacer(Modifier.width(4.dp))
            Text("pts", style = MaterialTheme.typography.labelSmall, color = Mist)
            Spacer(Modifier.weight(1f))
            repeat(3) { index ->
                PixelIcon(
                    if (index < player.strikes) PxIcon.HEART_CRACKED else PxIcon.HEART,
                    if (index < player.strikes) Mist.copy(alpha = 0.4f) else Coral,
                    size = 12.dp,
                )
            }
        }
        if (dead) Text("ELIMINATED", style = MaterialTheme.typography.labelSmall, color = Coral.copy(alpha = 0.7f))
    }
}

@Composable
private fun RevealCompact(
    reveal: com.whalion.deep.data.RoundReveal,
    party: PartyUi,
    canContinue: Boolean,
    onContinue: () -> Unit,
) {
    val color = tierColor(reveal.tier)
    PixelCard(Modifier.fillMaxWidth(), accent = color) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ACCEPTED", style = MaterialTheme.typography.labelSmall, color = color)
                Spacer(Modifier.weight(1f))
                TierChip(reveal.tier, reveal.points, compact = true)
            }
            Spacer(Modifier.height(8.dp))
            Text(reveal.answer, style = MaterialTheme.typography.displaySmall, color = Cream)
            Text(
                "+" + reveal.points + " points · " + reveal.validCount + " valid answers",
                style = MaterialTheme.typography.bodySmall,
                color = color,
            )
            if (reveal.gemFact != null) {
                Spacer(Modifier.height(8.dp))
                Text("💎 " + reveal.gemFact, style = MaterialTheme.typography.bodySmall, color = Gold)
            }
            if (reveal.top.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("MOST OBVIOUS", style = MaterialTheme.typography.labelSmall, color = Mist)
                reveal.top.take(3).forEach { example ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(example.answer, style = MaterialTheme.typography.bodySmall, color = Cream, modifier = Modifier.weight(1f))
                        Text(example.points.toString() + " pts", style = MaterialTheme.typography.labelSmall, color = tierColor(example.tier))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (party.activePlayer?.bot == true || !canContinue) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), color = color, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (!canContinue) "Waiting for the host…" else "Next diver in a moment…",
                        style = MaterialTheme.typography.labelSmall,
                        color = Mist,
                    )
                }
            } else {
                ChunkyButton(
                    "NEXT DIVER",
                    Modifier.fillMaxWidth(),
                    color = color,
                    onClick = onContinue,
                )
            }
        }
    }
}

@Composable
private fun PartyResults(party: PartyUi, onClose: () -> Unit, onBack: () -> Unit) {
    val ranked = party.players.sortedByDescending { it.score }
    val winner = ranked.firstOrNull()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 28.dp),
    ) {
        PixelIcon(PxIcon.PUFFER, Coral, size = 54.dp, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Text(
            "THE PUFFER HONKS",
            style = MaterialTheme.typography.displaySmall,
            color = Coral,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            (winner?.name ?: "Nobody") + " wins with " + (winner?.score ?: 0) + " points",
            style = MaterialTheme.typography.titleMedium,
            color = Cream,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(20.dp))
        ranked.forEachIndexed { index, player ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (index == 0) Gold.copy(alpha = 0.12f) else SurfaceWater)
                    .border(1.dp, if (index == 0) Gold else KelpLine, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text((index + 1).toString(), style = MaterialTheme.typography.titleSmall, color = if (index == 0) Gold else Mist, modifier = Modifier.width(28.dp))
                PixelIcon(if (player.bot) PxIcon.PUFFER else PxIcon.WHALE, if (player.bot) Coral else Cyan, size = 16.dp)
                Text(player.name, style = MaterialTheme.typography.labelLarge, color = Cream, modifier = Modifier.weight(1f))
                Text(player.score.toString() + " pts", style = MaterialTheme.typography.titleSmall, color = Cyan)
            }
        }
        Spacer(Modifier.height(16.dp))
        ChunkyButton("NEW ROOM", Modifier.fillMaxWidth(), color = Coral, onClick = onClose)
        Spacer(Modifier.height(10.dp))
        ChunkyButton("BACK TO THE POD", Modifier.fillMaxWidth(), color = Mist, onClick = onBack)
        Spacer(Modifier.height(20.dp))
        Text(
            "Party scores are local to this room. A future online lobby can reuse the same transport interface.",
            style = MaterialTheme.typography.bodySmall,
            color = Mist.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}