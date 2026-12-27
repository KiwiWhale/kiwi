package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.message
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private val CANNOT_MESSAGE = Regex("\"code\"\\s*:\\s*50007\\b")

/** Direct messages. */
sealed interface DirectMessageApi : MessageApi {
    suspend fun directMessage(userId: String, text: String): Message = directMessage(userId, message { content = text })

    suspend fun directMessage(userId: String, message: OutgoingMessage): Message {
        val channel = rest.request("POST", "/users/@me/channels", buildJsonObject { put("recipient_id", userId) })
        return send((channel as JsonObject).string("id"), message)
    }

    /** Like [directMessage], but null when the user doesn't accept direct messages from the bot. */
    suspend fun tryDirectMessage(userId: String, text: String): Message? =
        tryDirectMessage(userId, message { content = text })

    suspend fun tryDirectMessage(userId: String, message: OutgoingMessage): Message? = try {
        directMessage(userId, message)
    } catch (e: DiscordHttpException) {
        if (e.status != 403 || !CANNOT_MESSAGE.containsMatchIn(e.response)) throw e
        null
    }

    /** The next direct message this user sends to the bot, or null after [timeout]. */
    suspend fun awaitDirectMessage(userId: String, timeout: Duration = 5.minutes): Message? =
        directReplies.expect { it.author?.id == userId }.await(timeout)

    /** Sends [question] and waits for the answer. null when the user can't be reached or doesn't answer. */
    suspend fun askDirectMessage(userId: String, question: String, timeout: Duration = 5.minutes): Message? {
        // Registered first, so that a quick answer isn't missed.
        val answer = directReplies.expect { it.author?.id == userId }
        return try {
            if (tryDirectMessage(userId, question) == null) null else answer.await(timeout)
        } finally {
            answer.cancel()
        }
    }

    /** The newest direct messages between the bot and this user, newest first. */
    suspend fun directHistory(userId: String, limit: Int = 50): List<Message> {
        val channel = rest.request("POST", "/users/@me/channels", buildJsonObject { put("recipient_id", userId) })
        return history((channel as JsonObject).string("id"), limit)
    }
}
