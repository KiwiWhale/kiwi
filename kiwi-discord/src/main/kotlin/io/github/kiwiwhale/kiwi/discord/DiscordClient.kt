package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.URLEncoder
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.toJavaDuration

private const val DISCORD_EPOCH = 1_420_070_400_000

/** REST actions. Inject it into any component. `reason` shows up in the server's audit log. */
class DiscordClient internal constructor(private val rest: RestClient) {
    // Messages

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

    /** Newest first. */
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

    /** Deletes up to [count] recent messages and returns how many. Messages older than two weeks are skipped. */
    suspend fun purge(channelId: String, count: Int): Int {
        val oldest = System.currentTimeMillis() - 14.days.inWholeMilliseconds + 60_000
        val ids = history(channelId, count).map { it.id }
            .filter { id -> id.toLongOrNull()?.let { (it shr 22) + DISCORD_EPOCH > oldest } == true }
        when (ids.size) {
            0 -> Unit
            1 -> delete(channelId, ids.single())
            else -> rest.request("POST", "/channels/$channelId/messages/bulk-delete", buildJsonObject {
                putJsonArray("messages") { ids.forEach { add(it) } }
            })
        }
        return ids.size
    }

    suspend fun pin(channelId: String, messageId: String) {
        rest.request("PUT", "/channels/$channelId/messages/pins/$messageId")
    }

    suspend fun unpin(channelId: String, messageId: String) {
        rest.request("DELETE", "/channels/$channelId/messages/pins/$messageId")
    }

    suspend fun react(channelId: String, messageId: String, emoji: String) {
        rest.request("PUT", "/channels/$channelId/messages/$messageId/reactions/${encode(emoji)}/@me")
    }

    suspend fun unreact(channelId: String, messageId: String, emoji: String) {
        rest.request("DELETE", "/channels/$channelId/messages/$messageId/reactions/${encode(emoji)}/@me")
    }

    /** Shows "is typing" for a few seconds. */
    suspend fun typing(channelId: String) {
        rest.request("POST", "/channels/$channelId/typing")
    }

    suspend fun directMessage(userId: String, text: String): Message = directMessage(userId, message { content = text })

    suspend fun directMessage(userId: String, message: OutgoingMessage): Message {
        val channel = rest.request("POST", "/users/@me/channels", buildJsonObject { put("recipient_id", userId) })
        return send((channel as JsonObject).string("id"), message)
    }

    // Webhooks

    suspend fun createWebhook(channelId: String, name: String, reason: String? = null): Webhook {
        val json = rest.request("POST", "/channels/$channelId/webhooks", buildJsonObject {
            put("name", name)
        }, reason = reason) as JsonObject
        return Webhook(json.string("id"), json.string("token"))
    }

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

    // Channels and threads

    suspend fun channel(channelId: String): Channel = parseChannel(get("/channels/$channelId"))

    suspend fun channels(guildId: String): List<Channel> = list("/guilds/$guildId/channels").map(::parseChannel)

    suspend fun createChannel(
        guildId: String, name: String, type: ChannelType = ChannelType.TEXT,
        parentId: String? = null, topic: String? = null, reason: String? = null,
    ): Channel = parseChannel(
        rest.request("POST", "/guilds/$guildId/channels", buildJsonObject {
            put("name", name)
            put("type", type.code)
            parentId?.let { put("parent_id", it) }
            topic?.let { put("topic", it) }
        }, reason = reason) as JsonObject,
    )

    suspend fun editChannel(channelId: String, name: String? = null, topic: String? = null, reason: String? = null) {
        rest.request("PATCH", "/channels/$channelId", buildJsonObject {
            name?.let { put("name", it) }
            topic?.let { put("topic", it) }
        }, reason = reason)
    }

    suspend fun deleteChannel(channelId: String, reason: String? = null) {
        rest.request("DELETE", "/channels/$channelId", reason = reason)
    }

    /** A public thread on an existing message. */
    suspend fun startThread(channelId: String, messageId: String, name: String): Channel = parseChannel(
        rest.request("POST", "/channels/$channelId/messages/$messageId/threads", buildJsonObject {
            put("name", name)
        }) as JsonObject,
    )

    /** A public thread without a starting message. */
    suspend fun createThread(channelId: String, name: String): Channel = parseChannel(
        rest.request("POST", "/channels/$channelId/threads", buildJsonObject {
            put("name", name)
            put("type", 11)
        }) as JsonObject,
    )

    // Servers, members and roles

    suspend fun guild(guildId: String): Guild = parseGuild(get("/guilds/$guildId?with_counts=true"))

    suspend fun user(userId: String): User = parseUser(get("/users/$userId"))

    suspend fun member(guildId: String, userId: String): Member = parseMember(get("/guilds/$guildId/members/$userId"))

    suspend fun roles(guildId: String): List<Role> = list("/guilds/$guildId/roles").map(::parseRole)

    suspend fun createRole(
        guildId: String, name: String, permissions: Set<Permission> = emptySet(), reason: String? = null,
    ): Role = parseRole(
        rest.request("POST", "/guilds/$guildId/roles", buildJsonObject {
            put("name", name)
            put("permissions", permissions.fold(0L) { all, p -> all or p.bit }.toString())
        }, reason = reason) as JsonObject,
    )

    suspend fun deleteRole(guildId: String, roleId: String, reason: String? = null) {
        rest.request("DELETE", "/guilds/$guildId/roles/$roleId", reason = reason)
    }

    suspend fun addRole(guildId: String, userId: String, roleId: String, reason: String? = null) {
        rest.request("PUT", "/guilds/$guildId/members/$userId/roles/$roleId", reason = reason)
    }

    suspend fun removeRole(guildId: String, userId: String, roleId: String, reason: String? = null) {
        rest.request("DELETE", "/guilds/$guildId/members/$userId/roles/$roleId", reason = reason)
    }

    // Moderation

    suspend fun kick(guildId: String, userId: String, reason: String? = null) {
        rest.request("DELETE", "/guilds/$guildId/members/$userId", reason = reason)
    }

    suspend fun ban(guildId: String, userId: String, reason: String? = null, deleteMessages: Duration = Duration.ZERO) {
        if (deleteMessages > 7.days) throw KiwiException("Only the last 7 days of messages can be deleted")
        rest.request("PUT", "/guilds/$guildId/bans/$userId", buildJsonObject {
            put("delete_message_seconds", deleteMessages.inWholeSeconds)
        }, reason = reason)
    }

    suspend fun unban(guildId: String, userId: String, reason: String? = null) {
        rest.request("DELETE", "/guilds/$guildId/bans/$userId", reason = reason)
    }

    /** Stops a member from talking for [duration], 28 days at most. */
    suspend fun timeout(guildId: String, userId: String, duration: Duration, reason: String? = null) {
        if (duration > 28.days) throw KiwiException("A timeout is 28 days at most")
        val until = Instant.now().plus(duration.toJavaDuration()).toString()
        modifyMember(guildId, userId, "communication_disabled_until", JsonPrimitive(until), reason)
    }

    suspend fun removeTimeout(guildId: String, userId: String, reason: String? = null) {
        modifyMember(guildId, userId, "communication_disabled_until", JsonNull, reason)
    }

    /** null restores the username. */
    suspend fun setNickname(guildId: String, userId: String, nick: String?, reason: String? = null) {
        modifyMember(guildId, userId, "nick", nick?.let(::JsonPrimitive) ?: JsonNull, reason)
    }

    /** Any endpoint that has no helper yet. */
    suspend fun request(method: String, path: String, body: JsonElement? = null): JsonElement? =
        rest.request(method, path, body)

    private suspend fun modifyMember(
        guildId: String, userId: String, key: String, value: JsonElement, reason: String?,
    ) {
        rest.request("PATCH", "/guilds/$guildId/members/$userId", JsonObject(mapOf(key to value)), reason = reason)
    }

    private suspend fun post(path: String, body: JsonObject, files: List<Upload>): Message =
        parseMessage(rest.request("POST", path, body, files) as JsonObject)

    private suspend fun get(path: String) = rest.request("GET", path) as? JsonObject
        ?: throw KiwiException("Discord returned nothing for $path")

    private suspend fun list(path: String) =
        (rest.request("GET", path) as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

    private fun encode(value: String) = URLEncoder.encode(value, Charsets.UTF_8).replace("+", "%20")
}
