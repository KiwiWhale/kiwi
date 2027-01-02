package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.*
import io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.*

/** Members, users and voice states. */
sealed interface MemberApi : DiscordApi {
    /** Pages through members by id. Needs the GUILD_MEMBERS intent enabled for the application. */
    suspend fun members(guildId: String, limit: Int = 100, after: String? = null): List<Member> =
        list("/guilds/$guildId/members${query("limit" to limit, "after" to after)}")
            .map { parseMember(it, guildId = guildId) }

    /** Members whose name starts with [query]. */
    suspend fun searchMembers(guildId: String, query: String, limit: Int = 25): List<Member> =
        list("/guilds/$guildId/members/search${query("query" to query, "limit" to limit)}")
            .map { parseMember(it, guildId = guildId) }

    /**
     * Adds a user to a server with the access token they granted through OAuth2 (`guilds.join`).
     * null when they are in it already.
     */
    suspend fun addMember(
        guildId: String, userId: String, accessToken: String, nick: String? = null, roleIds: List<String> = emptyList(),
    ): Member? {
        val body = buildJsonObject {
            put("access_token", accessToken)
            nick?.let { put("nick", it) }
            if (roleIds.isNotEmpty()) put("roles", buildJsonArray { roleIds.forEach { add(it) } })
        }
        val reply = rest.request("PUT", "/guilds/$guildId/members/$userId", body) as? JsonObject ?: return null
        return parseMember(reply, guildId = guildId)
    }

    suspend fun setRoles(guildId: String, userId: String, roleIds: List<String>, reason: String? = null) {
        editMember(guildId, userId, "roles", buildJsonArray { roleIds.forEach { add(it) } }, reason)
    }

    /** Moves a member between voice channels. null disconnects them. */
    suspend fun moveMember(guildId: String, userId: String, channelId: String?, reason: String? = null) {
        editMember(guildId, userId, "channel_id", channelId?.let(::JsonPrimitive) ?: JsonNull, reason)
    }

    suspend fun serverMute(guildId: String, userId: String, muted: Boolean, reason: String? = null) {
        editMember(guildId, userId, "mute", JsonPrimitive(muted), reason)
    }

    suspend fun serverDeafen(guildId: String, userId: String, deafened: Boolean, reason: String? = null) {
        editMember(guildId, userId, "deaf", JsonPrimitive(deafened), reason)
    }

    /** The bot's own nickname in one server. */
    suspend fun setMyNickname(guildId: String, nick: String?, reason: String? = null) {
        editMember(guildId, "@me", "nick", nick?.let(::JsonPrimitive) ?: JsonNull, reason)
    }

    /** Every member. Needs the GUILD_MEMBERS intent enabled for the application. */
    fun membersFlow(guildId: String): Flow<Member> = paged(null) { after ->
        val page = members(guildId, 1000, after)
        page to page.lastOrNull()?.user?.id.takeIf { page.size == 1000 }
    }

    /** null when the user isn't in a voice channel of the server. */
    suspend fun voiceState(guildId: String, userId: String = "@me"): VoiceState? = try {
        parseVoiceState(get("/guilds/$guildId/voice-states/$userId"), guildId)
    } catch (e: DiscordHttpException) {
        if (e.status != 404) throw e
        null
    }

    suspend fun user(userId: String): User = parseUser(get("/users/$userId"))

    suspend fun member(guildId: String, userId: String): Member = parseMember(get("/guilds/$guildId/members/$userId"), guildId = guildId)

    /** null restores the username. */
    suspend fun setNickname(guildId: String, userId: String, nick: String?, reason: String? = null) {
        editMember(guildId, userId, "nick", nick?.let(::JsonPrimitive) ?: JsonNull, reason)
    }

    /** What a member may do in the server, computed by Discord. [io.github.kiwiwhale.kiwi.discord.cache.Cache.permissions] asks nothing. */
    suspend fun memberPermissions(guildId: String, userId: String): Set<Permission> =
        permissionSet("/guilds/$guildId/permissions/member/$userId")

    /** [implicit] also takes away what is useless without VIEW_CHANNEL or, in voice, CONNECT. */
    suspend fun memberPermissionsIn(channelId: String, userId: String, implicit: Boolean = true): Set<Permission> =
        permissionSet("/channels/$channelId/permissions/member/$userId" + query("implicit" to implicit.takeUnless { it }))
}
