package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.ChannelType
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.PermissionOverwrite
import io.github.kiwiwhale.kiwi.discord.entity.parseChannel
import io.github.kiwiwhale.kiwi.discord.internal.obj
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*

/** Channels and their permissions. */
sealed interface ChannelApi : DiscordApi {
    /** The line shown under a voice channel's name. An empty text removes it. */
    suspend fun setVoiceStatus(channelId: String, status: String) =
        call("PUT", "/channels/$channelId/voice-status", buildJsonObject { put("status", status) })

    suspend fun channel(channelId: String): Channel = parseChannel(get("/channels/$channelId"))

    suspend fun channels(guildId: String): List<Channel> = list("/guilds/$guildId/channels").map { parseChannel(it) }

    suspend fun createChannel(
        guildId: String, name: String, type: ChannelType = ChannelType.TEXT,
        parentId: String? = null, topic: String? = null, reason: String? = null,
        nsfw: Boolean = false, overwrites: List<PermissionOverwrite> = emptyList(),
    ): Channel = parseChannel(
        obj("POST", "/guilds/$guildId/channels", buildJsonObject {
            put("name", name)
            put("type", type.code)
            parentId?.let { put("parent_id", it) }
            topic?.let { put("topic", it) }
            if (nsfw) put("nsfw", true)
            if (overwrites.isNotEmpty()) putJsonArray("permission_overwrites") {
                overwrites.forEach {
                    addJsonObject {
                        put("id", it.id)
                        put("type", if (it.member) 1 else 0)
                        put("allow", it.allow.toString())
                        put("deny", it.deny.toString())
                    }
                }
            }
        }, reason),
    )

    /** [slowmodeSeconds] is the wait between a member's messages, and [userLimit] applies to voice channels. */
    suspend fun editChannel(
        channelId: String, name: String? = null, topic: String? = null, reason: String? = null,
        nsfw: Boolean? = null, parentId: String? = null, slowmodeSeconds: Int? = null, userLimit: Int? = null,
    ) {
        call("PATCH", "/channels/$channelId", buildJsonObject {
            name?.let { put("name", it) }
            topic?.let { put("topic", it) }
            nsfw?.let { put("nsfw", it) }
            parentId?.let { put("parent_id", it) }
            slowmodeSeconds?.let { put("rate_limit_per_user", it) }
            userLimit?.let { put("user_limit", it) }
        }, reason)
    }

    suspend fun moveChannel(guildId: String, channelId: String, position: Int) {
        call("PATCH", "/guilds/$guildId/channels", positions(channelId, position))
    }

    /** Allows and denies permissions for one role, or one member, in a channel. */
    suspend fun setPermissions(
        channelId: String, id: String, member: Boolean = false, allow: Set<Permission> = emptySet(),
        deny: Set<Permission> = emptySet(), reason: String? = null,
    ) {
        call("PUT", "/channels/$channelId/permissions/$id", buildJsonObject {
            put("type", if (member) 1 else 0)
            put("allow", bits(allow).toString())
            put("deny", bits(deny).toString())
        }, reason)
    }

    suspend fun removePermissions(channelId: String, id: String, reason: String? = null) {
        call("DELETE", "/channels/$channelId/permissions/$id", reason = reason)
    }

    /** Copies posts of an announcement channel into [targetChannelId]. */
    suspend fun follow(channelId: String, targetChannelId: String) {
        call("POST", "/channels/$channelId/followers", buildJsonObject { put("webhook_channel_id", targetChannelId) })
    }

    /** Reorders channels, or moves them between categories, in one request. */
    suspend fun moveChannels(guildId: String, moves: List<ChannelMove>, reason: String? = null) {
        val body = buildJsonArray {
            moves.forEach { move ->
                addJsonObject {
                    put("id", move.channelId)
                    move.position?.let { put("position", it) }
                    move.parentId?.let { put("parent_id", it) }
                    if (move.syncPermissions) put("lock_permissions", true)
                }
            }
        }
        rest.request("PATCH", "/guilds/$guildId/channels", body, reason = reason)
    }

    suspend fun deleteChannel(channelId: String, reason: String? = null) {
        rest.request("DELETE", "/channels/$channelId", reason = reason)
    }
}
