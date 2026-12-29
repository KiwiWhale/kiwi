package io.github.kiwiwhale.kiwi.discord.action

import io.github.kiwiwhale.kiwi.discord.entity.EventStatus
import io.github.kiwiwhale.kiwi.discord.entity.Invite
import io.github.kiwiwhale.kiwi.discord.entity.ScheduledEvent
import io.github.kiwiwhale.kiwi.discord.entity.StageInstance
import io.github.kiwiwhale.kiwi.discord.entity.User
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

suspend fun Invite.delete(reason: String? = null) = currentClient().deleteInvite(code, reason)

suspend fun ScheduledEvent.edit(
    name: String? = null, description: String? = null, startsAt: Instant? = null, status: EventStatus? = null,
    reason: String? = null,
) = currentClient().editEvent(guildId, id, name, description, startsAt, status, reason)

suspend fun ScheduledEvent.delete() = currentClient().deleteEvent(guildId, id)

/** Who said they are interested. */
fun ScheduledEvent.users(): Flow<User> = flow { emitAll(currentClient().eventUsersFlow(guildId, id)) }

suspend fun StageInstance.setTopic(topic: String, reason: String? = null) =
    currentClient().setStageTopic(channelId, topic, reason)

suspend fun StageInstance.end(reason: String? = null) = currentClient().endStage(channelId, reason)
