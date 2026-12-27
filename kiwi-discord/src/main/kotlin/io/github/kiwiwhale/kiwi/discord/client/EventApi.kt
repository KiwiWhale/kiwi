package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.bot.Discord
import io.github.kiwiwhale.kiwi.discord.entity.EventStatus
import io.github.kiwiwhale.kiwi.discord.entity.ScheduledEvent
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.entity.parseScheduledEvent
import io.github.kiwiwhale.kiwi.discord.entity.parseUser
import io.github.kiwiwhale.kiwi.discord.internal.obj
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.*
import java.time.Instant

/** Scheduled events. */
sealed interface EventApi : DiscordApi {
    suspend fun scheduledEvents(guildId: String): List<ScheduledEvent> =
        list("/guilds/$guildId/scheduled-events?with_user_count=true").map(::parseScheduledEvent)

    suspend fun scheduledEvent(guildId: String, eventId: String): ScheduledEvent =
        parseScheduledEvent(get("/guilds/$guildId/scheduled-events/$eventId?with_user_count=true"))

    /** An event somewhere outside Discord. */
    suspend fun createExternalEvent(
        guildId: String, name: String, location: String, startsAt: Instant, endsAt: Instant,
        description: String? = null, reason: String? = null,
    ): ScheduledEvent = createEvent(guildId, name, 3, startsAt, description, reason) {
        put("scheduled_end_time", endsAt.toString())
        putJsonObject("entity_metadata") { put("location", location) }
    }

    /** An event in a voice channel, or a stage channel when [stage] is true. */
    suspend fun createVoiceEvent(
        guildId: String, name: String, channelId: String, startsAt: Instant,
        description: String? = null, stage: Boolean = false, reason: String? = null,
    ): ScheduledEvent = createEvent(guildId, name, if (stage) 1 else 2, startsAt, description, reason) {
        put("channel_id", channelId)
    }

    suspend fun editEvent(
        guildId: String, eventId: String, name: String? = null, description: String? = null,
        startsAt: Instant? = null, status: EventStatus? = null, reason: String? = null,
    ) {
        call("PATCH", "/guilds/$guildId/scheduled-events/$eventId", buildJsonObject {
            name?.let { put("name", it) }
            description?.let { put("description", it) }
            startsAt?.let { put("scheduled_start_time", it.toString()) }
            status?.let { put("status", it.code) }
        }, reason)
    }

    suspend fun deleteEvent(guildId: String, eventId: String) {
        call("DELETE", "/guilds/$guildId/scheduled-events/$eventId")
    }

    /** People who marked themselves interested. */
    suspend fun eventUsers(guildId: String, eventId: String, limit: Int = 100): List<User> =
        list("/guilds/$guildId/scheduled-events/$eventId/users?limit=$limit")
            .mapNotNull { it.obj("user")?.let(::parseUser) }

    fun eventUsersFlow(guildId: String, eventId: String): Flow<User> = paged(null) { after ->
        val page = list("/guilds/$guildId/scheduled-events/$eventId/users" + query("limit" to 100, "after" to after))
            .mapNotNull { it.obj("user")?.let(::parseUser) }
        page to page.lastOrNull()?.id.takeIf { page.size == 100 }
    }

    private suspend fun createEvent(
        guildId: String, name: String, type: Int, startsAt: Instant, description: String?, reason: String?,
        extra: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit,
    ) = parseScheduledEvent(
        obj("POST", "/guilds/$guildId/scheduled-events", buildJsonObject {
            put("name", name)
            put("privacy_level", 2)
            put("entity_type", type)
            put("scheduled_start_time", startsAt.toString())
            description?.let { put("description", it) }
            extra()
        }, reason),
    )
}
