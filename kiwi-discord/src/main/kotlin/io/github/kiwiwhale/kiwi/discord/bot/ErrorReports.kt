package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.log.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

/**
 * Copies logged errors to a Discord channel. The same error is sent once in ten minutes,
 * and no more than five messages go out in a minute. The log still has all of them.
 */
internal class ErrorReports(
    private val client: DiscordClient,
    private val channelId: String,
    private val token: String,
) {
    private val log = Log("kiwi.discord")
    private val queue = Channel<Pair<String, Throwable?>>(20, BufferOverflow.DROP_OLDEST)
    private val seen = HashMap<String, TimeSource.Monotonic.ValueTimeMark>()
    private val sent = ArrayDeque<TimeSource.Monotonic.ValueTimeMark>()
    private var listening: AutoCloseable? = null
    private var sender: Job? = null

    fun start(scope: CoroutineScope) {
        listening = Log.onError { message, cause -> queue.trySend(message to cause) }
        sender = scope.launch {
            for ((message, cause) in queue) report(message, cause)
        }
    }

    fun stop() {
        listening?.close()
        sender?.cancel()
    }

    private suspend fun report(message: String, cause: Throwable?) {
        seen.values.removeAll { it.elapsedNow() > 10.minutes }
        while (sent.firstOrNull()?.let { it.elapsedNow() > 1.minutes } == true) sent.removeFirst()
        val key = "$message|${cause?.javaClass?.name}|${cause?.message}"
        if (key in seen || sent.size >= 5) return
        seen[key] = TimeSource.Monotonic.markNow()
        sent.addLast(TimeSource.Monotonic.markNow())
        try {
            client.send(channelId, format(message, cause))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A warning, so that this isn't reported in turn.
            log.warn("Could not send an error to channel $channelId: ${e.message}")
        }
    }

    private fun format(message: String, cause: Throwable?): String {
        val trace = cause?.stackTraceToString()?.lineSequence()?.take(8)?.joinToString("\n")
        val title = "**${message.take(200)}**"
        val text = if (trace == null) title else "$title\n```\n${trace.replace("```", "` ` `").take(1500)}\n```"
        return text.replace(token, "<token>")
    }
}
