package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.instant
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.serialization.json.JsonObject
import java.time.Instant

enum class EventStatus(internal val code: Int) { SCHEDULED(1), ACTIVE(2), COMPLETED(3), CANCELED(4) }

/** An event in the server's event list. [location] is set for events outside Discord. */
data class ScheduledEvent(
    val id: String,
    val guildId: String,
    val name: String,
    val description: String?,
    val channelId: String?,
    val location: String?,
    val startsAt: Instant?,
    val endsAt: Instant?,
    val status: EventStatus,
    val userCount: Int = 0,
)

data class StageInstance(val id: String, val guildId: String, val channelId: String, val topic: String)

internal fun parseScheduledEvent(json: JsonObject) = ScheduledEvent(
    json.string("id"), json.string("guild_id"), json.string("name"), json.stringOrNull("description"),
    json.stringOrNull("channel_id"), json.obj("entity_metadata")?.stringOrNull("location"),
    json.instant("scheduled_start_time"), json.instant("scheduled_end_time"),
    EventStatus.entries.firstOrNull { it.code == json.int("status") } ?: EventStatus.SCHEDULED,
    json.int("user_count") ?: 0,
)

internal fun parseStage(json: JsonObject) =
    StageInstance(json.string("id"), json.string("guild_id"), json.string("channel_id"), json.string("topic"))
