package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.discord.http.RestClient
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.net.URLEncoder

/** REST actions. Inject it into any component. */
class DiscordClient internal constructor(private val rest: RestClient) {
    suspend fun send(channelId: String, text: String): Message = send(channelId, message { content = text })

    suspend fun send(channelId: String, message: OutgoingMessage): Message =
        parseMessage(
            rest.request("POST", "/channels/$channelId/messages", message.json, message.files) as JsonObject,
        )

    suspend fun edit(channelId: String, messageId: String, message: OutgoingMessage) {
        rest.request("PATCH", "/channels/$channelId/messages/$messageId", message.json, message.files)
    }

    suspend fun delete(channelId: String, messageId: String) {
        rest.request("DELETE", "/channels/$channelId/messages/$messageId")
    }

    suspend fun react(channelId: String, messageId: String, emoji: String) {
        val encoded = URLEncoder.encode(emoji, Charsets.UTF_8).replace("+", "%20")
        rest.request("PUT", "/channels/$channelId/messages/$messageId/reactions/$encoded/@me")
    }

    suspend fun directMessage(userId: String, message: OutgoingMessage): Message {
        val channel = rest.request("POST", "/users/@me/channels", buildJsonObject { put("recipient_id", userId) })
        return send((channel as JsonObject).string("id"), message)
    }

    suspend fun addRole(guildId: String, userId: String, roleId: String) {
        rest.request("PUT", "/guilds/$guildId/members/$userId/roles/$roleId")
    }

    suspend fun removeRole(guildId: String, userId: String, roleId: String) {
        rest.request("DELETE", "/guilds/$guildId/members/$userId/roles/$roleId")
    }

    suspend fun kick(guildId: String, userId: String) {
        rest.request("DELETE", "/guilds/$guildId/members/$userId")
    }

    suspend fun ban(guildId: String, userId: String) {
        rest.request("PUT", "/guilds/$guildId/bans/$userId", JsonObject(emptyMap()))
    }

    /** Any endpoint that has no helper yet. */
    suspend fun request(method: String, path: String, body: JsonElement? = null): JsonElement? =
        rest.request(method, path, body)
}
