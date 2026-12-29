package io.github.kiwiwhale.kiwi.discord.http

import io.github.kiwiwhale.kiwi.discord.guard.RateWindow
import io.github.kiwiwhale.kiwi.discord.message.Upload
import io.github.kiwiwhale.kiwi.log.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds

class DiscordHttpException(val status: Int, route: String, val response: String) :
    RuntimeException("Discord API $status on $route: ${response.take(500)}")

internal class RestClient(private val transport: HttpTransport) {
    private class Bucket {
        val mutex = Mutex()
        var blockedUntil = 0L
    }

    private val log = Log("kiwi.discord.rest")
    private val buckets = ConcurrentHashMap<String, Bucket>()

    // Routes that Discord says share a limit share a bucket.
    private val shared = ConcurrentHashMap<String, String>()

    // Discord allows a bot 50 requests a second over all routes.
    private val overall = RateWindow(permits = 50, windowMillis = 1_000)

    @Volatile
    private var globalBlockedUntil = 0L

    suspend fun request(
        method: String, path: String, body: JsonElement? = null, files: List<Upload> = emptyList(),
        reason: String? = null, form: Map<String, String> = emptyMap(),
    ): JsonElement? {
        val call = HttpCall(method, path, body?.toString(), files, reason, form)
        // Interaction routes carry one-time tokens, so they are not worth tracking per bucket.
        if (path.startsWith("/interactions/") || path.startsWith("/webhooks/")) return execute(call, null)
        val route = routeKey(method, path)
        val bucket = buckets.getOrPut(shared[route] ?: route) { Bucket() }
        return bucket.mutex.withLock { execute(call, bucket) }
    }

    private suspend fun execute(call: HttpCall, bucket: Bucket?): JsonElement? {
        val route = "${call.method} ${redact(call.path)}"
        val idempotent = call.method != "POST"
        var attempt = 0
        while (true) {
            attempt++
            waitUntil(maxOf(bucket?.blockedUntil ?: 0, globalBlockedUntil))
            if (bucket != null) overall.acquire()
            val began = System.nanoTime()
            val reply = try {
                transport.send(call)
            } catch (e: IOException) {
                if (!idempotent || attempt >= MAX_ATTEMPTS) throw e
                delay((500L * attempt).milliseconds)
                continue
            }

            log.debug { "$route -> ${reply.status} in ${(System.nanoTime() - began) / 1_000_000} ms" }
            if (bucket != null) reply.headers["x-ratelimit-bucket"]?.let { share(call, it, bucket) }
            if (bucket != null && reply.headers["x-ratelimit-remaining"] == "0") {
                bucket.blockedUntil = after(reply.headers["x-ratelimit-reset-after"]?.toDoubleOrNull() ?: 1.0)
            }
            when {
                reply.status in 200..299 ->
                    return reply.body.takeIf { it.isNotBlank() }?.let(Json::parseToJsonElement)
                reply.status == 429 && attempt < MAX_ATTEMPTS -> {
                    val json = runCatching { Json.parseToJsonElement(reply.body) as JsonObject }.getOrNull()
                    val seconds = json?.get("retry_after")?.jsonPrimitive?.content?.toDoubleOrNull()
                        ?: reply.headers["retry-after"]?.toDoubleOrNull() ?: 1.0
                    if (json?.get("global")?.jsonPrimitive?.content == "true") globalBlockedUntil = after(seconds)
                    log.warn("Rate limited on $route, retrying in ${seconds}s")
                    delay((seconds * 1000).toLong().milliseconds)
                }
                reply.status >= 500 && idempotent && attempt < MAX_ATTEMPTS -> delay((500L * attempt).milliseconds)
                else -> throw DiscordHttpException(reply.status, route, reply.body)
            }
        }
    }

    // The same hash counts separately for each channel or server.
    private fun share(call: HttpCall, hash: String, bucket: Bucket) {
        val major = MAJOR.find(call.path)?.value.orEmpty()
        val key = "$hash:$major"
        buckets.putIfAbsent(key, bucket)
        shared[routeKey(call.method, call.path)] = key
    }

    private fun after(seconds: Double) = System.nanoTime() + (seconds * 1_000_000_000).toLong()

    private suspend fun waitUntil(deadline: Long) {
        if (deadline == 0L) return
        val remaining = deadline - System.nanoTime()
        if (remaining > 0) delay((remaining / 1_000_000 + 1).milliseconds)
    }

    private fun routeKey(method: String, path: String): String {
        val parts = path.substringBefore('?').split('/')
        return method + parts.mapIndexed { index, part ->
            val major = parts.getOrNull(index - 1) in setOf("channels", "guilds")
            if (!major && part.length > 15 && part.all(Char::isDigit)) ":id" else part
        }.joinToString("/")
    }

    private fun redact(path: String) = path.replace(Regex("(/(?:webhooks|interactions)/[^/]+)/[^/]+"), "$1/***")

    private companion object {
        const val MAX_ATTEMPTS = 5
        val MAJOR = Regex("/(?:channels|guilds)/\\d+")
    }
}
