package com.whalion.deep

import com.whalion.deep.data.PartyPlayer
import com.whalion.deep.data.PartyUi
import com.whalion.deep.net.LanPartyClient
import com.whalion.deep.net.LanPartyHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanPartyTest {
    @Test
    fun hostAcceptsGuestAndStreamsState() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val snapshot = PartyUi(
            players = listOf(PartyPlayer(name = "Host", id = "h", score = 30)),
            code = "4821",
            started = true,
        )
        val host = LanPartyHost(
            scope = scope,
            roomCode = "4821",
            hostName = "Host",
            stateProvider = { snapshot },
            onJoin = { _, _ -> 1 },
            onLeave = {},
            onAction = { _, _, _ -> },
            onStatus = {},
        )
        var guestIndex = -1
        var received: PartyUi? = null
        val client = LanPartyClient(
            scope = scope,
            onState = { state, you ->
                received = state
                guestIndex = you
            },
            onClosed = {},
        )
        try {
            assertTrue("host should bind a port", host.start())
            val connected = client.connect("127.0.0.1", host.port, "4821", "Guest")
            assertTrue("guest should connect over TCP", connected)
            repeat(40) {
                if (received != null) return@repeat
                delay(50)
            }
            assertEquals(1, guestIndex)
            assertEquals("4821", received?.code)
            assertEquals(30, received?.players?.first()?.score)
        } finally {
            client.disconnect()
            host.stop()
            scope.cancel()
        }
    }
}
