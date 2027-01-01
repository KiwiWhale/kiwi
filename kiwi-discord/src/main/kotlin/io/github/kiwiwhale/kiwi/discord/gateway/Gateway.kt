package io.github.kiwiwhale.kiwi.discord.gateway

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.guard.RateWindow
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.log.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.future.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.WebSocket
import java.nio.ByteBuffer
import java.time.Duration
import java.util.concurrent.CompletionStage
import java.util.zip.DataFormatException
import java.util.zip.Inflater
import kotlin.random.Random

private val FLUSH = listOf<Byte>(0, 0, -1, -1)

// Discord closes a connection that sends more than 120 commands a minute. The rest is for heartbeats.
private fun commandWindow() = RateWindow(permits = 110, windowMillis = 60_000)

internal data class Identity(val token: String, val intents: Int, val shard: Int, val shards: Int)

internal class Gateway(
    private val url: String,
    private val identity: Identity,
    presence: JsonObject?,
    private val onDispatch: (String, JsonObject) -> Unit,
    private val compress: Boolean = false,
    private val identifyGate: IdentifyGate = IdentifyGate(),
    private val timing: GatewayTiming = GatewayTiming(),
    private val etf: Boolean = false,
) {
    private sealed interface Frame {
        data class Text(val payload: String) : Frame
        class Binary(val payload: ByteArray) : Frame
        data class Closed(val code: Int, val reason: String) : Frame
    }

    private val log = Log("kiwi.discord.gateway")
    private val client = HttpClient.newHttpClient()
    private val sending = Mutex()
    private var limiter = commandWindow()

    private var sessionId: String? = null
    private var resumeUrl: String? = null
    private var sequence: Int? = null
    private var failures = 0
    private var heartbeatSentAt = 0L

    @Volatile
    private var presence = presence

    @Volatile
    private var socket: WebSocket? = null

    /** Round trip of the last heartbeat, or null before the first one. */
    @Volatile
    var latencyNanos: Long? = null
        private set

    suspend fun updatePresence(presence: JsonObject) {
        this.presence = presence
        val current = socket ?: return
        // If the connection just dropped, the next identify carries it.
        runCatching { send(current, 3, presence) }.onFailure { if (it is CancellationException) throw it }
    }

    suspend fun send(op: Int, data: JsonElement) {
        val current = socket ?: throw KiwiException("Not connected to Discord right now")
        send(current, op, data)
    }

    /** Completes on the first READY, or fails if the connection can never succeed. */
    val ready = CompletableDeferred<Unit>()

    /** False from a lost connection until the session is ready or resumed again. */
    @Volatile
    var connected = false
        private set

    suspend fun run() {
        try {
            while (true) {
                try {
                    connect()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: KiwiException) {
                    throw e
                } catch (e: Exception) {
                    log.warn("Gateway connection failed: ${e.message}")
                }
                failures++
                val backoff = minOf(timing.maxBackoffMillis, timing.backoffMillis shl minOf(failures - 1, 6))
                delay(backoff / 2 + Random.nextLong(backoff / 2 + 1))
            }
        } catch (e: Throwable) {
            ready.completeExceptionally(e)
            throw e
        }
    }

    private suspend fun connect() {
        val frames = Channel<Frame>(Channel.UNLIMITED)
        val base = (if (sessionId != null) resumeUrl ?: url else url).trimEnd('/')
        val socket = client.newWebSocketBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .buildAsync(URI.create("$base/?v=10&encoding=${if (etf) "etf" else "json"}" + if (compress) "&compress=zlib-stream" else ""), listener(frames))
            .await()
        var stopping = false
        // The limit is per connection.
        limiter = commandWindow()
        try {
            session(socket, frames)
        } catch (e: CancellationException) {
            stopping = true
            throw e
        } finally {
            this.socket = null
            connected = false
            if (stopping) withContext(NonCancellable) {
                withTimeoutOrNull(2000) { socket.sendClose(WebSocket.NORMAL_CLOSURE, "shutdown").await() }
            }
            socket.abort()
        }
    }

    private suspend fun session(socket: WebSocket, frames: Channel<Frame>) = coroutineScope {
        var acknowledged = true
        val first = withTimeoutOrNull(timing.helloTimeoutMillis) { frames.receive() } ?: return@coroutineScope
        val hello = read(first)
        if (hello == null || hello.int("op") != 10) {
            if (first is Frame.Closed) closed(first)
            return@coroutineScope
        }
        val interval = hello.obj("d")!!.int("heartbeat_interval")!!.toLong()

        val heartbeat = launch {
            delay((interval * Random.nextDouble()).toLong())
            while (true) {
                if (!acknowledged) {
                    log.warn("Heartbeat was not acknowledged, reconnecting")
                    frames.trySend(Frame.Closed(4000, "zombie"))
                    break
                }
                acknowledged = false
                heartbeat(socket)
                delay(interval)
            }
        }

        try {
            if (sessionId == null) identify(socket) else {
                resume(socket)
                presence?.let { send(socket, 3, it) }
            }
            this@Gateway.socket = socket
            for (frame in frames) {
                if (frame is Frame.Closed) {
                    closed(frame)
                    break
                }
                val payload = read(frame) ?: continue
                payload.int("s")?.let { sequence = it }
                val op = payload.int("op")
                if (op == 0) dispatch(payload.string("t"), payload.obj("d") ?: JsonObject(emptyMap()))
                if (op == 1) heartbeat(socket)
                if (op == 11) {
                    acknowledged = true
                    latencyNanos = System.nanoTime() - heartbeatSentAt
                }
                if (op == 7) break
                if (op == 9) {
                    if (payload.stringOrNull("d") != "true") reset()
                    delay(timing.invalidSessionMillis.random())
                    break
                }
            }
        } finally {
            heartbeat.cancel()
        }
    }

    private fun read(frame: Frame): JsonObject? = when (frame) {
        is Frame.Text -> Json.parseToJsonElement(frame.payload) as JsonObject
        is Frame.Binary -> Etf.decode(frame.payload) as JsonObject
        is Frame.Closed -> null
    }

    private fun dispatch(type: String, data: JsonObject) {
        if (type == "READY") {
            sessionId = data.stringOrNull("session_id")
            resumeUrl = data.stringOrNull("resume_gateway_url")
        }
        if (type == "READY" || type == "RESUMED") {
            failures = 0
            connected = true
            ready.complete(Unit)
        }
        onDispatch(type, data)
    }

    private fun closed(frame: Frame.Closed) {
        val fatal = when (frame.code) {
            4004 -> "The bot token is invalid"
            4010 -> "Invalid shard"
            4011 -> "Sharding is required, increase `shards`"
            4012 -> "Invalid API version"
            4013 -> "Invalid intents"
            4014 -> "Disallowed intents. Enable privileged intents in the Discord Developer Portal"
            else -> null
        }
        if (fatal != null) throw KiwiException("$fatal (close code ${frame.code})")
        // Not authenticated, bad sequence or timed out: the session can't be resumed.
        if (frame.code == 4003 || frame.code == 4007 || frame.code == 4009) reset()
        log.warn("Gateway closed (${frame.code} ${frame.reason}), reconnecting")
    }

    private fun reset() {
        sessionId = null
        resumeUrl = null
        sequence = null
    }

    private suspend fun heartbeat(socket: WebSocket) {
        heartbeatSentAt = System.nanoTime()
        send(socket, 1, sequence?.let { JsonPrimitive(it) } ?: JsonNull)
    }

    private suspend fun identify(socket: WebSocket) {
        identifyGate.pass(identity.shard)
        send(socket, 2, identifyPayload())
    }

    private fun identifyPayload() = buildJsonObject {
        put("token", identity.token)
        put("intents", identity.intents)
        putJsonObject("properties") {
            put("os", System.getProperty("os.name"))
            put("browser", "kiwi")
            put("device", "kiwi")
        }
        if (identity.shards > 1) putJsonArray("shard") {
            add(identity.shard)
            add(identity.shards)
        }
        presence?.let { put("presence", it) }
    }

    private suspend fun resume(socket: WebSocket) = send(socket, 6, buildJsonObject {
        put("token", identity.token)
        put("session_id", sessionId)
        put("seq", sequence)
    })

    private suspend fun send(socket: WebSocket, op: Int, data: JsonElement) {
        val payload = buildJsonObject {
            put("op", op)
            put("d", data)
        }
        // Heartbeats never wait: a late one looks like a dead connection.
        if (op != 1) limiter.acquire()
        sending.withLock {
            if (etf) socket.sendBinary(ByteBuffer.wrap(Etf.encode(payload)), true).await()
            else socket.sendText(payload.toString(), true).await()
        }
    }

    private fun listener(frames: Channel<Frame>) = object : WebSocket.Listener {
        private val buffer = StringBuilder()

        // One zlib stream spans the whole connection; each message ends with a sync flush.
        private val inflater = Inflater()
        private val compressed = ByteArrayOutputStream()

        override fun onBinary(webSocket: WebSocket, data: ByteBuffer, last: Boolean): CompletionStage<*>? {
            val chunk = ByteArray(data.remaining()).also(data::get)
            compressed.write(chunk)
            val bytes = if (last) compressed.toByteArray() else null
            if (bytes != null && !compress) {
                compressed.reset()
                frames.trySend(Frame.Binary(bytes))
            } else if (bytes != null && bytes.takeLast(4) == FLUSH) {
                compressed.reset()
                frames.trySend(inflate(bytes))
            }
            webSocket.request(1)
            return null
        }

        private fun inflate(bytes: ByteArray): Frame {
            val out = ByteArrayOutputStream(bytes.size * 4)
            val block = ByteArray(8192)
            return try {
                inflater.setInput(bytes)
                while (true) {
                    val count = inflater.inflate(block)
                    if (count == 0) break
                    out.write(block, 0, count)
                }
                if (etf) Frame.Binary(out.toByteArray()) else Frame.Text(out.toString(Charsets.UTF_8))
            } catch (e: DataFormatException) {
                Frame.Closed(4000, "bad compressed data")
            }
        }

        override fun onText(webSocket: WebSocket, data: CharSequence, last: Boolean): CompletionStage<*>? {
            buffer.append(data)
            if (last) {
                frames.trySend(Frame.Text(buffer.toString()))
                buffer.setLength(0)
            }
            webSocket.request(1)
            return null
        }

        override fun onClose(webSocket: WebSocket, statusCode: Int, reason: String): CompletionStage<*>? {
            frames.trySend(Frame.Closed(statusCode, reason))
            return null
        }

        override fun onError(webSocket: WebSocket, error: Throwable) {
            frames.trySend(Frame.Closed(1006, error.message.orEmpty()))
        }
    }
}
