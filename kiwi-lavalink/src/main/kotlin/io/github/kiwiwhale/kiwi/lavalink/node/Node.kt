package io.github.kiwiwhale.kiwi.lavalink.node

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.lavalink.model.LoadResult
import io.github.kiwiwhale.kiwi.lavalink.model.parseLoadResult
import io.github.kiwiwhale.kiwi.lavalink.model.text
import io.github.kiwiwhale.kiwi.log.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.future.await
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.WebSocket
import java.time.Duration
import java.util.concurrent.CompletionStage
import kotlin.time.Duration.Companion.milliseconds

/** One Lavalink server: its REST API and the socket it reports on. */
internal class Node(
    url: String,
    private val password: String,
    private val onMessage: (JsonObject) -> Unit,
) {
    private val log = Log("kiwi.lavalink")
    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
    @Suppress("HttpUrlsUsage")
    private val base = url.trimEnd('/').also {
        if (!it.startsWith("http://") && !it.startsWith("https://")) {
            throw KiwiException("The Lavalink URL must start with http:// or https://")
        }
    }

    /** Completes with the session id once the server has said hello. */
    @Volatile
    var session = CompletableDeferred<String>()
        private set

    /** Connects and keeps reconnecting until cancelled. */
    suspend fun run(userId: String) {
        var previous: String? = null
        var failures = 0
        while (true) {
            val closed = Channel<String>(1)
            try {
                val builder = client.newWebSocketBuilder()
                    .header("Authorization", password)
                    .header("User-Id", userId)
                    .header("Client-Name", "kiwi/2.0.0")
                previous?.let { builder.header("Session-Id", it) }
                val address = URI.create("ws" + base.removePrefix("http") + "/v4/websocket")
                val socket = builder.buildAsync(address, listener(closed) { id ->
                    previous = id
                    failures = 0
                    session.complete(id)
                }).await()
                try {
                    log.warn("Lavalink connection closed: ${closed.receive()}")
                } finally {
                    socket.abort()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.warn("Could not reach Lavalink at $base: ${e.message}")
            }
            if (session.isCompleted) session = CompletableDeferred()
            delay(minOf(30_000L, 1000L shl minOf(failures++, 5)).milliseconds)
        }
    }

    suspend fun load(identifier: String): LoadResult {
        val encoded = URLEncoder.encode(identifier, Charsets.UTF_8)
        return parseLoadResult(request("GET", "/v4/loadtracks?identifier=$encoded")!!)
    }

    suspend fun update(sessionId: String, guildId: String, body: JsonObject) {
        request("PATCH", "/v4/sessions/$sessionId/players/$guildId", body)
    }

    suspend fun destroy(sessionId: String, guildId: String) {
        request("DELETE", "/v4/sessions/$sessionId/players/$guildId")
    }

    /** Lets a dropped socket come back to its players. */
    suspend fun keepSession(sessionId: String) {
        request("PATCH", "/v4/sessions/$sessionId", buildJsonObject {
            put("resuming", true)
            put("timeout", 60)
        })
    }

    private suspend fun request(method: String, path: String, body: JsonObject? = null): JsonObject? {
        val publisher = if (body == null) HttpRequest.BodyPublishers.noBody()
        else HttpRequest.BodyPublishers.ofString(body.toString())
        val request = HttpRequest.newBuilder(URI.create(base + path))
            .timeout(Duration.ofSeconds(30))
            .header("Authorization", password)
            .header("Content-Type", "application/json")
            .method(method, publisher)
            .build()
        val response = client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).await()
        if (response.statusCode() !in 200..299) {
            throw KiwiException("Lavalink ${response.statusCode()} on $method ${path.substringBefore('?')}: ${response.body().take(300)}")
        }
        return response.body().takeIf { it.isNotBlank() }?.let { Json.parseToJsonElement(it) as? JsonObject }
    }

    private fun listener(closed: Channel<String>, onReady: (String) -> Unit) = object : WebSocket.Listener {
        private val buffer = StringBuilder()

        override fun onText(webSocket: WebSocket, data: CharSequence, last: Boolean): CompletionStage<*>? {
            buffer.append(data)
            if (last) {
                val text = buffer.toString()
                buffer.setLength(0)
                runCatching {
                    val message = Json.parseToJsonElement(text) as JsonObject
                    if (message.text("op") == "ready") onReady(message.text("sessionId")!!)
                    onMessage(message)
                }.onFailure { log.error("Could not handle a Lavalink message", it) }
            }
            webSocket.request(1)
            return null
        }

        override fun onClose(webSocket: WebSocket, statusCode: Int, reason: String): CompletionStage<*>? {
            closed.trySend("$statusCode $reason")
            return null
        }

        override fun onError(webSocket: WebSocket, error: Throwable) {
            closed.trySend(error.message ?: error.javaClass.simpleName)
        }
    }
}
