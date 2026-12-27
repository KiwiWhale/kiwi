package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.AuditLogEntry
import io.github.kiwiwhale.kiwi.discord.entity.Guild
import io.github.kiwiwhale.kiwi.discord.entity.Integration
import io.github.kiwiwhale.kiwi.discord.entity.VoiceRegion
import io.github.kiwiwhale.kiwi.discord.entity.parseAuditLogEntry
import io.github.kiwiwhale.kiwi.discord.entity.parseGuild
import io.github.kiwiwhale.kiwi.discord.entity.parseIntegration
import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.objects
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.*
import java.time.Instant

/** Server settings and its audit log. */
sealed interface GuildApi : DiscordApi {
    suspend fun myGuildIds(): List<String> = list("/users/@me/guilds").map { it.string("id") }

    suspend fun editGuild(guildId: String, name: String? = null, description: String? = null, reason: String? = null) {
        call("PATCH", "/guilds/$guildId", buildJsonObject {
            name?.let { put("name", it) }
            description?.let { put("description", it) }
        }, reason)
    }

    suspend fun leaveGuild(guildId: String) {
        call("DELETE", "/users/@me/guilds/$guildId")
    }

    /** The custom invite code of a boosted server, or null. */
    suspend fun vanityCode(guildId: String): String? = get("/guilds/$guildId/vanity-url").stringOrNull("code")

    suspend fun integrations(guildId: String): List<Integration> =
        list("/guilds/$guildId/integrations").map(::parseIntegration)

    suspend fun deleteIntegration(guildId: String, integrationId: String, reason: String? = null) {
        call("DELETE", "/guilds/$guildId/integrations/$integrationId", reason = reason)
    }

    /** Newest first. */
    suspend fun auditLog(
        guildId: String, userId: String? = null, action: Int? = null, limit: Int = 50, before: String? = null,
    ): List<AuditLogEntry> {
        val query = query("limit" to limit, "user_id" to userId, "action_type" to action, "before" to before)
        return get("/guilds/$guildId/audit-logs$query").objects("audit_log_entries").map(::parseAuditLogEntry)
    }

    suspend fun welcomeScreen(guildId: String): JsonObject = get("/guilds/$guildId/welcome-screen")

    suspend fun editWelcomeScreen(guildId: String, settings: JsonObject, reason: String? = null) =
        call("PATCH", "/guilds/$guildId/welcome-screen", settings, reason)

    suspend fun widget(guildId: String): JsonObject = get("/guilds/$guildId/widget")

    suspend fun editWidget(guildId: String, enabled: Boolean, channelId: String? = null, reason: String? = null) {
        call("PATCH", "/guilds/$guildId/widget", buildJsonObject {
            put("enabled", enabled)
            channelId?.let { put("channel_id", it) }
        }, reason)
    }

    suspend fun onboarding(guildId: String): JsonObject = get("/guilds/$guildId/onboarding")

    suspend fun editOnboarding(guildId: String, settings: JsonObject, reason: String? = null) =
        call("PUT", "/guilds/$guildId/onboarding", settings, reason)

    suspend fun guildPreview(guildId: String): JsonObject = get("/guilds/$guildId/preview")

    suspend fun voiceRegions(): List<VoiceRegion> = list("/voice/regions").map {
        VoiceRegion(it.string("id"), it.string("name"), it.flag("optimal"))
    }

    /** Newest first. */
    fun auditLogFlow(guildId: String, userId: String? = null, action: Int? = null): Flow<AuditLogEntry> =
        paged(null) { before ->
            val page = auditLog(guildId, userId, action, 100, before)
            page to page.lastOrNull()?.id.takeIf { page.size == 100 }
        }

    /** Pauses invites or direct messages between members for up to a day. null lifts the pause. */
    suspend fun setIncidentActions(guildId: String, invitesPausedUntil: Instant?, dmsPausedUntil: Instant?) {
        call("PUT", "/guilds/$guildId/incident-actions", buildJsonObject {
            put("invites_disabled_until", invitesPausedUntil?.let { JsonPrimitive(it.toString()) } ?: JsonNull)
            put("dms_disabled_until", dmsPausedUntil?.let { JsonPrimitive(it.toString()) } ?: JsonNull)
        })
    }

    suspend fun newMemberWelcome(guildId: String): JsonObject = get("/guilds/$guildId/new-member-welcome")

    suspend fun guild(guildId: String): Guild = parseGuild(get("/guilds/$guildId?with_counts=true"))
}
