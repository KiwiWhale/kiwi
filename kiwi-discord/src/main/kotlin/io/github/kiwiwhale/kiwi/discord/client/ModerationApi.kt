package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.bot.discord
import io.github.kiwiwhale.kiwi.discord.entity.Ban
import io.github.kiwiwhale.kiwi.discord.entity.parseUser
import io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.*
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.toJavaDuration

/** Kicks, bans, timeouts and pruning. */
sealed interface ModerationApi : DiscordApi {
    suspend fun bans(guildId: String, limit: Int = 100, after: String? = null): List<Ban> =
        list("/guilds/$guildId/bans${query("limit" to limit, "after" to after)}").map(::parseBan)

    suspend fun banOf(guildId: String, userId: String): Ban? =
        try {
            parseBan(get("/guilds/$guildId/bans/$userId"))
        } catch (e: io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException) {
            if (e.status != 404) throw e
            null
        }

    /** Bans up to 200 users at once. */
    suspend fun bulkBan(
        guildId: String, userIds: List<String>, reason: String? = null, deleteMessages: Duration = Duration.ZERO,
    ) {
        if (userIds.size !in 1..200) throw KiwiException("bulkBan takes 1 to 200 users")
        call("POST", "/guilds/$guildId/bulk-ban", buildJsonObject {
            putJsonArray("user_ids") { userIds.forEach { add(it) } }
            put("delete_message_seconds", deleteMessages.inWholeSeconds)
        }, reason)
    }

    /** How many members [prune] would remove. */
    suspend fun pruneCount(guildId: String, days: Int = 7): Int =
        get("/guilds/$guildId/prune?days=$days").int("pruned") ?: 0

    /** Kicks members who have been inactive for [days] and have no roles. */
    suspend fun prune(guildId: String, days: Int = 7, reason: String? = null) {
        call("POST", "/guilds/$guildId/prune", buildJsonObject {
            put("days", days)
            put("compute_prune_count", false)
        }, reason)
    }

    fun bansFlow(guildId: String): Flow<Ban> = paged(null) { after ->
        val page = bans(guildId, 1000, after)
        page to page.lastOrNull()?.user?.id.takeIf { page.size == 1000 }
    }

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
        editMember(guildId, userId, "communication_disabled_until", JsonPrimitive(until), reason)
    }

    suspend fun removeTimeout(guildId: String, userId: String, reason: String? = null) {
        editMember(guildId, userId, "communication_disabled_until", JsonNull, reason)
    }

    private fun parseBan(json: JsonObject) = Ban(parseUser(json.obj("user")!!), json.stringOrNull("reason"))
}
