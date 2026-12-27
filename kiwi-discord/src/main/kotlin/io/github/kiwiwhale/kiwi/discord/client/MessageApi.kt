package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.bot.Discord
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.Webhook
import io.github.kiwiwhale.kiwi.discord.entity.parseMessage
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.objects
import io.github.kiwiwhale.kiwi.discord.message.MessageBuilder
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.Upload
import io.github.kiwiwhale.kiwi.discord.message.message
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.*
import java.time.Instant
import kotlin.time.Duration.Companion.days
import kotlin.time.toJavaDuration

/** Sending, reading and managing messages. */
sealed interface MessageApi : DiscordApi {
    suspend fun send(channelId: String, text: String): Message = send(channelId, message { content = text })

    suspend fun send(channelId: String, message: OutgoingMessage): Message =
        post("/channels/$channelId/messages", message.json, message.files)

    suspend fun send(channelId: String, block: MessageBuilder.() -> Unit): Message = send(channelId, message(block))

    /** Answers a message with Discord's reply feature. */
    suspend fun reply(to: Message, text: String): Message = reply(to, message { content = text })

    suspend fun reply(to: Message, message: OutgoingMessage): Message {
        val reference = buildJsonObject { put("message_id", to.id) }
        return post(
            "/channels/${to.channelId}/messages",
            JsonObject(message.json + ("message_reference" to reference)),
            message.files,
        )
    }

    suspend fun message(channelId: String, messageId: String): Message =
        parseMessage(get("/channels/$channelId/messages/$messageId"))

    @Deprecated("The same as message", ReplaceWith("message(channelId, messageId)"))
    suspend fun fetchMessage(channelId: String, messageId: String): Message = message(channelId, messageId)

    /** Newest first. [historyFlow] goes further back than 100. */
    suspend fun history(channelId: String, limit: Int = 50, before: String? = null): List<Message> {
        if (limit !in 1..100) throw KiwiException("history limit must be 1-100")
        val query = "limit=$limit" + if (before == null) "" else "&before=$before"
        return list("/channels/$channelId/messages?$query").map(::parseMessage)
    }

    suspend fun edit(channelId: String, messageId: String, message: OutgoingMessage) {
        rest.request("PATCH", "/channels/$channelId/messages/$messageId", message.editJson, message.files)
    }

    suspend fun delete(channelId: String, messageId: String) {
        rest.request("DELETE", "/channels/$channelId/messages/$messageId")
    }

    /** Every message of a channel from the newest back, fetched as the flow is collected. */
    fun historyFlow(channelId: String, before: String? = null): Flow<Message> = paged(before) { cursor ->
        val page = history(channelId, 100, cursor)
        page to page.lastOrNull()?.id.takeIf { page.size == 100 }
    }

    /**
     * Deletes up to [count] recent messages that match, and returns how many.
     * Messages older than two weeks are left, as Discord won't bulk delete them.
     */
    suspend fun purge(channelId: String, count: Int, matching: (Message) -> Boolean = { true }): Int {
        if (count < 1) throw KiwiException("purge needs a count of at least 1")
        val oldest = Instant.now().minus(14.days.toJavaDuration()).plusSeconds(60)
        val ids = historyFlow(channelId).takeWhile { it.createdAt > oldest }.filter(matching).take(count)
            .map { it.id }.toList()
        ids.chunked(100).forEach {
            if (it.size == 1) delete(channelId, it.single()) else bulkDelete(channelId, it)
        }
        return ids.size
    }

    suspend fun pin(channelId: String, messageId: String) {
        rest.request("PUT", "/channels/$channelId/messages/pins/$messageId")
    }

    suspend fun unpin(channelId: String, messageId: String) {
        rest.request("DELETE", "/channels/$channelId/messages/pins/$messageId")
    }

    /** Shows "is typing" for a few seconds. */
    suspend fun typing(channelId: String) {
        rest.request("POST", "/channels/$channelId/typing")
    }

    suspend fun pins(channelId: String): List<Message> =
        get("/channels/$channelId/messages/pins").objects("items").mapNotNull { it.obj("message") }.map(::parseMessage)

    /** Deletes 2 to 100 messages at once. Discord refuses ones older than two weeks. */
    suspend fun bulkDelete(channelId: String, messageIds: List<String>, reason: String? = null) {
        if (messageIds.size !in 2..100) throw KiwiException("bulkDelete takes 2 to 100 messages")
        call("POST", "/channels/$channelId/messages/bulk-delete", buildJsonObject {
            putJsonArray("messages") { messageIds.forEach { add(it) } }
        }, reason)
    }

    /** Publishes a message of an announcement channel to the servers following it. */
    suspend fun crosspost(channelId: String, messageId: String) {
        call("POST", "/channels/$channelId/messages/$messageId/crosspost")
    }

    suspend fun forward(fromChannelId: String, messageId: String, toChannelId: String): Message =
        post("/channels/$toChannelId/messages", buildJsonObject {
            putJsonObject("message_reference") {
                put("type", 1)
                put("channel_id", fromChannelId)
                put("message_id", messageId)
            }
        }, emptyList())

    suspend fun send(webhook: Webhook, text: String, username: String? = null, avatarUrl: String? = null): Message =
        send(webhook, message { content = text }, username, avatarUrl)

    /** Posts through a webhook, optionally under another name and avatar, or into one of its channel's threads. */
    suspend fun send(
        webhook: Webhook, message: OutgoingMessage, username: String? = null, avatarUrl: String? = null,
        threadId: String? = null,
    ): Message {
        val json = JsonObject(buildMap {
            putAll(message.json)
            username?.let { put("username", JsonPrimitive(it)) }
            avatarUrl?.let { put("avatar_url", JsonPrimitive(it)) }
        })
        val thread = if (threadId == null) "" else "&thread_id=$threadId"
        return post("${webhook.path}?wait=true&with_components=true$thread", json, message.files)
    }

    suspend fun edit(webhook: Webhook, messageId: String, message: OutgoingMessage) {
        val path = "${webhook.path}/messages/$messageId?with_components=true"
        rest.request("PATCH", path, message.editJson, message.files)
    }

    suspend fun delete(webhook: Webhook, messageId: String) {
        rest.request("DELETE", "${webhook.path}/messages/$messageId")
    }

    private suspend fun post(path: String, body: JsonObject, files: List<Upload>): Message =
        parseMessage(rest.request("POST", path, body, files) as JsonObject)
}
