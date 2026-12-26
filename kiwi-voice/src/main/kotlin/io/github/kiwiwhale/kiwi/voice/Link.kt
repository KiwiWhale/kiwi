package io.github.kiwiwhale.kiwi.voice

import io.github.kiwiwhale.kiwi.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.WebSocket
import java.nio.ByteBuffer
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException
import java.util.concurrent.CompletionStage
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.random.Random

/** What Discord gives out for one voice connection. */
internal data class VoiceServer(val endpoint: String, val token: String, val sessionId: String)

internal enum class Outcome {
    /** Kicked or moved. A new server follows if it was a move. */
    DISCONNECTED,
    ENDED,

    /** The session is gone, leave and join again. */
    RESTART,
    FAILED,
}

private suspend fun <T> CompletableFuture<T>.await(): T = suspendCancellableCoroutine { continuation ->
    whenComplete { value, error ->
        if (error == null) continuation.resume(value)
        else continuation.resumeWithException((error as? CompletionException)?.cause ?: error)
    }
    continuation.invokeOnCancellation { cancel(true) }
}

/** The connection to one voice server: the websocket, the UDP socket and the keys. */
internal class Link(
    private val guildId: String,
    private val channelId: String,
    private val selfId: String,
    private val server: VoiceServer,
    private val lib: LibDave,
    private val deaf: Boolean,
    private val onAudio: (VoiceFrame) -> Unit,
    private val onConnected: (Link) -> Unit,
) : DaveOutput {
    private sealed interface Message {
        data class Text(val payload: String) : Message
        class Binary(val payload: ByteArray) : Message
        data class Closed(val code: Int, val reason: String) : Message
    }

    private val log = Log("kiwi.voice")
    private val client = HttpClient.newHttpClient()
    private val sending = Mutex()
    private val speakers = ConcurrentHashMap<Int, String>()
    private val dave = Dave(lib, selfId, channelId.toLong(), this)

    @Volatile
    private var socket: WebSocket? = null

    @Volatile
    private var udp: VoiceSocket? = null

    @Volatile
    private var crypto: VoiceCrypto? = null

    private var ssrc = 0
    private var mode = AES_MODE
    private var sequenceAck = -1
    private var spoke = false
    private var sequence = Random.nextInt(0x10000)
    private var timestamp = Random.nextInt()
    private var receiver: Job? = null

    val established: Boolean get() = crypto != null && socket != null

    /** Whether audio given to [send] now reaches the others. */
    val ready: Boolean get() = dave.ready

    val others: Boolean get() = dave.others

    val encrypted: Boolean get() = dave.encrypted

    /** Runs until the server ends the connection, resuming it when the websocket just drops. */
    suspend fun run(): Outcome {
        try {
            var resume = false
            var failures = 0
            while (true) {
                val closed = try {
                    session(resume)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Message.Closed(1006, e.message ?: e.javaClass.simpleName)
                }
                when (closed.code) {
                    4014 -> return Outcome.DISCONNECTED
                    4021, 4022 -> return Outcome.ENDED
                    4006, 4009, 4011 -> return Outcome.RESTART
                    4001, 4002, 4003, 4004, 4005, 4012, 4016, 4017 -> {
                        log.error("The voice server refused the connection (${closed.code} ${closed.reason})")
                        return Outcome.FAILED
                    }
                }
                // Resuming needs a session that got as far as receiving keys.
                resume = crypto != null
                failures = if (resume) failures + 1 else failures + 2
                if (failures > 6) return Outcome.RESTART
                log.warn("Voice connection closed (${closed.code} ${closed.reason}), reconnecting")
                delay(minOf(8000L, 250L shl failures))
            }
        } finally {
            release()
        }
    }

    private suspend fun session(resume: Boolean): Message.Closed = coroutineScope {
        val messages = Channel<Message>(Channel.UNLIMITED)
        val base = if ("://" in server.endpoint) server.endpoint else "wss://${server.endpoint}"
        val webSocket = client.newWebSocketBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .buildAsync(URI.create("${base.trimEnd('/')}/?v=8"), listener(messages))
            .await()
        var heartbeat: Job? = null
        var closing = true
        try {
            socket = webSocket
            sendJson(if (resume) 7 else 0, buildJsonObject {
                put("server_id", guildId)
                put("session_id", server.sessionId)
                put("token", server.token)
                if (resume) put("seq_ack", sequenceAck) else {
                    put("user_id", selfId)
                    put("max_dave_protocol_version", lib.protocolVersion)
                }
            })
            for (message in messages) {
                when (message) {
                    is Message.Closed -> {
                        closing = false
                        return@coroutineScope message
                    }
                    is Message.Binary -> binary(message.payload)
                    is Message.Text -> {
                        val payload = Json.parseToJsonElement(message.payload).jsonObject
                        payload["seq"]?.let { sequenceAck = it.jsonPrimitive.int }
                        val op = payload["op"]!!.jsonPrimitive.int
                        val data = payload["d"] as? JsonObject
                        if (op == 8 && data != null) {
                            val interval = data["heartbeat_interval"]!!.jsonPrimitive.content.toDouble().toLong()
                            heartbeat = launch { beat(interval) }
                        } else if (data != null) {
                            handle(op, data)
                        }
                        if (op == 9) onConnected(this@Link)
                    }
                }
            }
            closing = false
            Message.Closed(1006, "connection lost")
        } finally {
            heartbeat?.cancel()
            socket = null
            if (closing) withContext(NonCancellable) {
                withTimeoutOrNull(1000) { webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "").await() }
            }
            webSocket.abort()
        }
    }

    private suspend fun beat(interval: Long) {
        while (true) {
            delay(interval)
            sendJson(3, buildJsonObject {
                put("t", System.currentTimeMillis())
                put("seq_ack", sequenceAck)
            })
        }
    }

    private fun JsonObject.text(key: String) = (this[key] as JsonPrimitive).content

    private fun JsonObject.number(key: String) = text(key).toLong()

    private suspend fun handle(op: Int, data: JsonObject) {
        when (op) {
            2 -> {
                ssrc = data.number("ssrc").toInt()
                val modes = data["modes"]!!.jsonArray.map { it.jsonPrimitive.content }
                mode = if (AES_MODE in modes) AES_MODE else XCHACHA_MODE
                udp?.close()
                val opened = withContext(Dispatchers.IO) { VoiceSocket(data.text("ip"), data.number("port").toInt()) }
                udp = opened
                val (address, port) = withContext(Dispatchers.IO) { opened.discover(ssrc) }
                sendJson(1, buildJsonObject {
                    put("protocol", "udp")
                    putJsonObject("data") {
                        put("address", address)
                        put("port", port)
                        put("mode", mode)
                    }
                })
            }
            4 -> {
                val key = (data["secret_key"] as JsonArray).map { it.jsonPrimitive.int.toByte() }.toByteArray()
                val cipher = VoiceCrypto(data.text("mode"), key)
                crypto = cipher
                dave.assignSsrc(ssrc)
                dave.begin(data["dave_protocol_version"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0)
                if (!deaf) listen(cipher)
                onConnected(this)
            }
            5 -> speakers[data.number("ssrc").toInt()] = data.text("user_id")
            11 -> dave.usersConnected(data["user_ids"]!!.jsonArray.map { it.jsonPrimitive.content })
            13 -> {
                val userId = data.text("user_id")
                speakers.values.removeIf { it == userId }
                dave.userLeft(userId)
            }
            21 -> dave.prepareTransition(data.number("transition_id").toInt(), data.number("protocol_version").toInt())
            22 -> dave.executeTransition(data.number("transition_id").toInt())
            24 -> dave.prepareEpoch(data.number("epoch").toInt(), data.number("protocol_version").toInt())
        }
    }

    private suspend fun binary(message: ByteArray) {
        if (message.size < 3) return
        val buffer = ByteBuffer.wrap(message)
        sequenceAck = buffer.short.toInt() and 0xFFFF
        val op = buffer.get().toInt() and 0xFF
        val rest = ByteArray(buffer.remaining()).also(buffer::get)
        fun transition() = ((rest[0].toInt() and 0xFF) shl 8) or (rest[1].toInt() and 0xFF)
        when (op) {
            25 -> dave.externalSender(rest)
            27 -> dave.proposals(rest)
            29 -> if (rest.size > 2) dave.commit(transition(), rest.copyOfRange(2, rest.size))
            30 -> if (rest.size > 2) dave.welcome(transition(), rest.copyOfRange(2, rest.size))
        }
    }

    private fun CoroutineScope.listenOn(cipher: VoiceCrypto, socket: VoiceSocket): Job = launch(Dispatchers.IO) {
        val buffer = ByteArray(4096)
        // Audio can overtake the message that says whose it is, so it waits for that here.
        val unknown = HashMap<Int, ArrayDeque<RtpPacket>>()
        while (true) {
            val length = socket.receive(buffer) ?: break
            val packet = cipher.open(buffer, length) ?: continue
            val userId = speakers[packet.ssrc]
            if (userId == null) {
                if (unknown.size < 64 || packet.ssrc in unknown) {
                    val waiting = unknown.getOrPut(packet.ssrc) { ArrayDeque() }
                    if (waiting.size == 50) waiting.removeFirst()
                    waiting.addLast(packet)
                }
                continue
            }
            unknown.remove(packet.ssrc)?.forEach { deliver(userId, it) }
            deliver(userId, packet)
        }
    }

    private fun deliver(userId: String, packet: RtpPacket) {
        val opus = if (packet.payload.contentEquals(SILENCE)) packet.payload
        else dave.decrypt(userId, packet.payload) ?: return
        onAudio(VoiceFrame(userId, opus, packet.timestamp))
    }

    private val listening = CoroutineScope(Dispatchers.IO)

    private fun listen(cipher: VoiceCrypto) {
        val socket = udp ?: return
        receiver?.cancel()
        receiver = listening.listenOn(cipher, socket)
    }

    /** Sends one Opus packet. It is silently left out while there is no connection or key. */
    suspend fun send(opus: ByteArray) {
        val cipher = crypto ?: return
        val target = udp ?: return
        if (!spoke) {
            sendJson(5, buildJsonObject {
                put("speaking", 1)
                put("delay", 0)
                put("ssrc", ssrc.toLong() and 0xFFFFFFFFL)
            })
            spoke = true
        }
        // Silence carries nothing private, and Discord's clients expect it as it is.
        val payload = if (opus.contentEquals(SILENCE)) opus else dave.encrypt(ssrc, opus)
        if (payload != null) target.send(cipher.seal(sequence, timestamp, ssrc, payload))
        sequence = (sequence + 1) and 0xFFFF
        timestamp += opusSamples(opus)
    }

    override suspend fun sendJson(op: Int, data: JsonObject) {
        val current = socket ?: return
        val payload = buildJsonObject {
            put("op", op)
            put("d", data)
        }.toString()
        sending.withLock { current.sendText(payload, true).await() }
    }

    override suspend fun sendBinary(op: Int, payload: ByteArray) {
        val current = socket ?: return
        val message = ByteBuffer.allocate(payload.size + 1).put(op.toByte()).put(payload).flip()
        sending.withLock { current.sendBinary(message, true).await() }
    }

    private fun release() {
        crypto = null
        receiver?.cancel()
        udp?.close()
        udp = null
        dave.close()
    }

    private fun listener(messages: Channel<Message>) = object : WebSocket.Listener {
        private val text = StringBuilder()
        private val bytes = ByteArrayOutputStream()

        override fun onText(webSocket: WebSocket, data: CharSequence, last: Boolean): CompletionStage<*>? {
            text.append(data)
            if (last) {
                messages.trySend(Message.Text(text.toString()))
                text.setLength(0)
            }
            webSocket.request(1)
            return null
        }

        override fun onBinary(webSocket: WebSocket, data: ByteBuffer, last: Boolean): CompletionStage<*>? {
            bytes.write(ByteArray(data.remaining()).also(data::get))
            if (last) {
                messages.trySend(Message.Binary(bytes.toByteArray()))
                bytes.reset()
            }
            webSocket.request(1)
            return null
        }

        override fun onClose(webSocket: WebSocket, statusCode: Int, reason: String): CompletionStage<*>? {
            messages.trySend(Message.Closed(statusCode, reason))
            return null
        }

        override fun onError(webSocket: WebSocket, error: Throwable) {
            messages.trySend(Message.Closed(1006, error.message.orEmpty()))
        }
    }
}
