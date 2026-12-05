package com.whalion.deep.net

import com.whalion.deep.data.PartyUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.UUID

private const val TCP_PORT = 47821
private const val DISCOVERY_PORT = 47822
private const val MAX_CLIENTS = 3

private val wireJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

@Serializable
data class WireMessage(
    val t: String,
    val id: String? = null,
    val code: String? = null,
    val name: String? = null,
    val text: String? = null,
    val action: String? = null,
    val state: PartyUi? = null,
    val you: Int? = null,
    val message: String? = null,
)

data class LanRoom(val code: String, val hostName: String, val address: String, val port: Int)

fun localLanAddress(): String? {
    return runCatching {
        Collections.list(NetworkInterface.getNetworkInterfaces())
            .asSequence()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.asSequence() }
            .filterIsInstance<java.net.Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress && !it.isAnyLocalAddress }
            ?.hostAddress
    }.getOrNull()
}

private fun broadcastTargets(): List<InetAddress> {
    val out = LinkedHashSet<InetAddress>()
    runCatching { out.add(InetAddress.getByName("255.255.255.255")) }
    runCatching {
        Collections.list(NetworkInterface.getNetworkInterfaces()).forEach { nif ->
            if (!nif.isUp || nif.isLoopback) return@forEach
            runCatching {
                nif.interfaceAddresses.forEach { a ->
                    a.broadcast?.let { out.add(it) }
                }
            }
        }
    }
    return out.toList()
}

/**
 * Host-authoritative LAN room. One phone runs the room; guests connect over Wi-Fi
 * and receive state snapshots. No internet or account is used.
 */
class LanPartyHost(
    private val scope: CoroutineScope,
    val roomCode: String,
    private val hostName: String,
    private val stateProvider: () -> PartyUi?,
    private val onJoin: (clientId: String, name: String) -> Int?,
    private val onLeave: (playerIndex: Int) -> Unit,
    private val onAction: (playerIndex: Int, action: String, text: String?) -> Unit,
    private val onStatus: (String) -> Unit,
) {
    private val clients = LinkedHashMap<String, Client>()
    private data class Client(
        val id: String,
        var name: String,
        val writer: BufferedWriter,
        val outbound: Channel<WireMessage>,
        var playerIndex: Int,
    )

    private var server: ServerSocket? = null
    private var discovery: DatagramSocket? = null
    private var acceptJob: Job? = null
    private var discoveryJob: Job? = null
    private var running = false
    val address: String? get() = localLanAddress()
    val port: Int get() = server?.localPort ?: TCP_PORT

    fun start(): Boolean {
        if (running) return true
        val socket = runCatching { ServerSocket(TCP_PORT) }.recoverCatching { ServerSocket(0) }.getOrNull()
        if (socket == null) {
            onStatus("Could not open a LAN port on this Wi-Fi network.")
            return false
        }
        server = socket
        running = true
        startDiscovery()
        acceptJob = scope.launch(Dispatchers.IO) {
            while (running && isActive) {
                val accepted = runCatching { socket.accept() }.getOrNull() ?: break
                if (clients.size >= MAX_CLIENTS) {
                    runCatching {
                        val w = BufferedWriter(OutputStreamWriter(accepted.getOutputStream(), Charsets.UTF_8))
                        w.write(wireJson.encodeToString(WireMessage(t = "error", message = "That room is full.")))
                        w.newLine(); w.flush(); accepted.close()
                    }
                    continue
                }
                attach(accepted)
            }
        }
        onStatus("Room open on port " + port + ". Waiting for divers.")
        return true
    }

    private fun startDiscovery() {
        val socket = runCatching {
            DatagramSocket(null).apply {
                reuseAddress = true
                broadcast = true
                bind(InetSocketAddress(DISCOVERY_PORT))
            }
        }.getOrNull()
        if (socket == null) {
            onStatus("Room open on port " + port + ". Auto-find unavailable; share the host address.")
            return
        }
        discovery = socket
        discoveryJob = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(256)
            while (running && isActive) {
                val packet = DatagramPacket(buffer, buffer.size)
                val ok = runCatching { socket.receive(packet) }.isSuccess
                if (!ok) continue
                val text = runCatching { String(packet.data, 0, packet.length, Charsets.UTF_8) }.getOrNull() ?: continue
                if (!text.startsWith("WHALION_DISCOVER|")) continue
                val wanted = text.substringAfter('|', "").trim()
                if (wanted.isNotEmpty() && wanted != roomCode) continue
                val reply = "WHALION_ROOM|" + roomCode + "|" + port + "|" + hostName.replace('|', ' ')
                val bytes = reply.toByteArray(Charsets.UTF_8)
                runCatching {
                    socket.send(DatagramPacket(bytes, bytes.size, packet.address, packet.port))
                }
            }
        }
    }

    private fun attach(socket: Socket) {
        val id = UUID.randomUUID().toString()
        runCatching { socket.tcpNoDelay = true }
        val reader = runCatching { BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8)) }.getOrNull()
        val writer = runCatching { BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)) }.getOrNull()
        if (reader == null || writer == null) {
            runCatching { socket.close() }
            return
        }
        val client = Client(id, "", writer, Channel(32), -1)
        clients[id] = client
        scope.launch(Dispatchers.IO) {
            for (message in client.outbound) {
                val ok = runCatching {
                    synchronized(writer) {
                        writer.write(wireJson.encodeToString(message))
                        writer.newLine()
                        writer.flush()
                    }
                }.isSuccess
                if (!ok) break
            }
        }
        scope.launch(Dispatchers.IO) {
            var joined = false
            try {
                while (running && !socket.isClosed) {
                    val line = reader.readLine() ?: break
                    if (line.isBlank() || line.length > 8192) continue
                    val message = runCatching { wireJson.decodeFromString<WireMessage>(line) }.getOrNull() ?: continue
                    when (message.t) {
                        "join" -> {
                            if (joined) continue
                            if (message.code != roomCode) {
                                send(client, WireMessage(t = "error", message = "That room code does not match."))
                                continue
                            }
                            val playerName = (message.name ?: "Diver").trim().take(14).ifBlank { "Diver" }
                            val index = onJoin(id, playerName)
                            if (index == null) {
                                send(client, WireMessage(t = "error", message = "The room is already diving or full."))
                                continue
                            }
                            client.playerIndex = index
                            client.name = playerName
                            joined = true
                            broadcast()
                        }
                        "state" -> {
                            // Host is authoritative; clients only request snapshots.
                            if (joined) send(client, WireMessage(t = "state", state = stateProvider(), you = client.playerIndex))
                        }
                        "submit", "pass" -> {
                            if (!joined) continue
                            onAction(client.playerIndex, message.t, message.text)
                        }
                        "leave" -> socket.close()
                    }
                }
            } catch (_: Throwable) {
            } finally {
                clients.remove(id)
                runCatching { socket.close() }
                if (joined) onLeave(client.playerIndex)
                broadcast()
            }
        }
    }

    fun broadcast() {
        val state = stateProvider() ?: return
        clients.values.toList().forEach { client ->
            send(client, WireMessage(t = "state", state = state, you = client.playerIndex))
        }
    }

    private fun send(client: Client, message: WireMessage) {
        client.outbound.trySend(message)
    }

    fun stop() {
        running = false
        runCatching { discovery?.close() }
        discovery = null
        discoveryJob?.cancel()
        acceptJob?.cancel()
        clients.values.toList().forEach { client ->
            runCatching { client.outbound.close() }
            client.outbound.trySend(WireMessage(t = "closed", message = "The host surfaced."))
        }
        clients.clear()
        runCatching { server?.close() }
        server = null
    }
}

class LanPartyClient(
    private val scope: CoroutineScope,
    private val onState: (PartyUi, Int) -> Unit,
    private val onClosed: (String) -> Unit,
) {
    private var socket: Socket? = null
    private var writer: BufferedWriter? = null
    private var readJob: Job? = null
    private var connected = false

    suspend fun discover(code: String, timeoutMs: Long = 2600): LanRoom? = withContext(Dispatchers.IO) {
        withTimeoutOrNull(timeoutMs) {
        val socket = DatagramSocket().apply { broadcast = true; soTimeout = 500 }
        val request = "WHALION_DISCOVER|" + code.trim()
        val bytes = request.toByteArray(Charsets.UTF_8)
        broadcastTargets().forEach { target ->
            runCatching { socket.send(DatagramPacket(bytes, bytes.size, target, DISCOVERY_PORT)) }
        }
        val started = System.currentTimeMillis()
        val buffer = ByteArray(512)
        var found: LanRoom? = null
        while (System.currentTimeMillis() - started < timeoutMs) {
            val packet = DatagramPacket(buffer, buffer.size)
            val ok = runCatching { socket.receive(packet) }.isSuccess
            if (!ok) continue
            val text = runCatching { String(packet.data, 0, packet.length, Charsets.UTF_8) }.getOrNull() ?: continue
            if (!text.startsWith("WHALION_ROOM|")) continue
            val parts = text.split('|')
            if (parts.size < 4 || parts[1] != code.trim()) continue
            val port = parts[2].toIntOrNull() ?: continue
            val host = packet.address?.hostAddress ?: continue
            found = LanRoom(parts[1], parts[3], host, port)
            break
        }
            socket.close()
            found
        }
    }

    suspend fun connect(host: String, port: Int, code: String, name: String, timeoutMs: Long = 5000): Boolean = withContext(Dispatchers.IO) {
        connectBlocking(host, port, code, name, timeoutMs)
    }

    private suspend fun connectBlocking(host: String, port: Int, code: String, name: String, timeoutMs: Long = 5000): Boolean {
        disconnect()
        val target = host.removePrefix("[").removeSuffix("]").trim()
        val socket = runCatching { Socket() }.getOrNull() ?: return false
        val opened = runCatching {
            socket.connect(InetSocketAddress(target, port), 3200)
            socket.tcpNoDelay = true
        }.isSuccess
        if (!opened) {
            runCatching { socket.close() }
            onClosed("Could not reach " + target + ":" + port + ". Check that both phones are on the same Wi-Fi.")
            return false
        }
        this.socket = socket
        val out = runCatching { BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8)) }.getOrNull()
        val input = runCatching { BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8)) }.getOrNull()
        if (out == null || input == null) {
            disconnect()
            return false
        }
        writer = out
        val ready = withTimeoutOrNull(timeoutMs) {
            var ack = false
            runCatching {
                synchronized(out) {
                    out.write(wireJson.encodeToString(WireMessage(t = "join", code = code, name = name.take(14))))
                    out.newLine(); out.flush()
                }
            }
            // Read the first state synchronously so the lobby knows the join result.
            while (!ack) {
                val line = input.readLine() ?: break
                val message = runCatching { wireJson.decodeFromString<WireMessage>(line) }.getOrNull() ?: continue
                when (message.t) {
                    "state" -> {
                        val state = message.state
                        if (state != null && message.you != null) {
                            onState(state, message.you)
                            ack = true
                        }
                    }
                    "error" -> {
                        onClosed(message.message ?: "The room refused the join.")
                        break
                    }
                }
            }
            ack
        } ?: false
        if (!ready) {
            disconnect()
            return false
        }
        connected = true
        readJob = scope.launch(Dispatchers.IO) {
            try {
                while (connected) {
                    val line = input.readLine() ?: break
                    if (line.isBlank()) continue
                    val message = runCatching { wireJson.decodeFromString<WireMessage>(line) }.getOrNull() ?: continue
                    when (message.t) {
                        "state" -> {
                            val state = message.state
                            if (state != null && message.you != null) onState(state, message.you)
                        }
                        "error" -> onClosed(message.message ?: "The room reported an error.")
                        "closed" -> {
                            onClosed(message.message ?: "The host ended the room.")
                            break
                        }
                    }
                }
            } catch (_: Throwable) {
            } finally {
                if (connected) onClosed("The LAN room closed.")
                connected = false
            }
        }
        return true
    }

    fun submit(text: String) {
        send(WireMessage(t = "submit", text = text))
    }

    fun pass() = send(WireMessage(t = "pass"))

    private fun send(message: WireMessage) {
        val out = writer ?: return
        runCatching {
            synchronized(out) {
                out.write(wireJson.encodeToString(message))
                out.newLine(); out.flush()
            }
        }
    }

    fun disconnect() {
        connected = false
        readJob?.cancel()
        readJob = null
        runCatching { socket?.close() }
        socket = null
        writer = null
    }
}