package io.github.kiwiwhale.kiwi.discord.action

import io.github.kiwiwhale.kiwi.discord.client.MessageSearch
import io.github.kiwiwhale.kiwi.discord.client.SearchResult
import io.github.kiwiwhale.kiwi.discord.entity.AuditLogEntry
import io.github.kiwiwhale.kiwi.discord.entity.Ban
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.ChannelType
import io.github.kiwiwhale.kiwi.discord.entity.Emoji
import io.github.kiwiwhale.kiwi.discord.entity.Guild
import io.github.kiwiwhale.kiwi.discord.entity.Invite
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.PermissionOverwrite
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.entity.ScheduledEvent
import io.github.kiwiwhale.kiwi.discord.entity.SoundboardSound
import io.github.kiwiwhale.kiwi.discord.entity.Sticker
import io.github.kiwiwhale.kiwi.discord.entity.WebhookInfo
import java.time.Instant
import kotlin.time.Duration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

// Channels

suspend fun Guild.channels(): List<Channel> = currentClient().channels(id)

suspend fun Guild.createChannel(
    name: String, type: ChannelType = ChannelType.TEXT, parentId: String? = null, topic: String? = null,
    reason: String? = null, nsfw: Boolean = false, overwrites: List<PermissionOverwrite> = emptyList(),
): Channel = currentClient().createChannel(id, name, type, parentId, topic, reason, nsfw, overwrites)

suspend fun Guild.activeThreads(): List<Channel> = currentClient().activeThreads(id)

// Roles

suspend fun Guild.roles(): List<Role> = currentClient().roles(id)

suspend fun Guild.role(roleId: String): Role = currentClient().role(id, roleId)

suspend fun Guild.createRole(name: String, permissions: Set<Permission> = emptySet(), reason: String? = null): Role =
    currentClient().createRole(id, name, permissions, reason)

suspend fun Guild.editRole(
    roleId: String, name: String? = null, permissions: Set<Permission>? = null, color: Int? = null,
    hoist: Boolean? = null, mentionable: Boolean? = null, reason: String? = null,
) = currentClient().editRole(id, roleId, name, permissions, color, hoist, mentionable, reason)

suspend fun Guild.moveRole(roleId: String, position: Int, reason: String? = null) =
    currentClient().moveRole(id, roleId, position, reason)

suspend fun Guild.deleteRole(roleId: String, reason: String? = null) = currentClient().deleteRole(id, roleId, reason)

// Members

/** Every member, page by page. Needs the GUILD_MEMBERS intent. */
fun Guild.members(): Flow<Member> = flow { emitAll(currentClient().membersFlow(id)) }

suspend fun Guild.member(userId: String): Member = currentClient().member(id, userId)

suspend fun Guild.searchMembers(query: String, limit: Int = 25): List<Member> =
    currentClient().searchMembers(id, query, limit)

// Moderation

suspend fun Guild.kick(userId: String, reason: String? = null) = currentClient().kick(id, userId, reason)

suspend fun Guild.ban(userId: String, reason: String? = null, deleteMessages: Duration = Duration.ZERO) =
    currentClient().ban(id, userId, reason, deleteMessages)

suspend fun Guild.unban(userId: String, reason: String? = null) = currentClient().unban(id, userId, reason)

fun Guild.bans(): Flow<Ban> = flow { emitAll(currentClient().bansFlow(id)) }

suspend fun Guild.pruneCount(days: Int = 7): Int = currentClient().pruneCount(id, days)

suspend fun Guild.prune(days: Int = 7, reason: String? = null) = currentClient().prune(id, days, reason)

fun Guild.auditLog(userId: String? = null, action: Int? = null): Flow<AuditLogEntry> =
    flow { emitAll(currentClient().auditLogFlow(id, userId, action)) }

// The server itself

suspend fun Guild.edit(name: String? = null, description: String? = null, reason: String? = null) =
    currentClient().editGuild(id, name, description, reason)

suspend fun Guild.leave() = currentClient().leaveGuild(id)

suspend fun Guild.invites(): List<Invite> = currentClient().invites(id)

suspend fun Guild.webhooks(): List<WebhookInfo> = currentClient().guildWebhooks(id)

suspend fun Guild.search(limit: Int = 25, offset: Int = 0, block: MessageSearch.() -> Unit): SearchResult =
    currentClient().searchMessages(id, limit, offset, block)

// Emoji, stickers, sounds and events

suspend fun Guild.emojis(): List<Emoji> = currentClient().emojis(id)

suspend fun Guild.createEmoji(name: String, image: ByteArray, reason: String? = null): Emoji =
    currentClient().createEmoji(id, name, image, reason)

suspend fun Guild.deleteEmoji(emojiId: String, reason: String? = null) = currentClient().deleteEmoji(id, emojiId, reason)

suspend fun Guild.stickers(): List<Sticker> = currentClient().stickers(id)

suspend fun Guild.sounds(): List<SoundboardSound> = currentClient().sounds(id)

suspend fun Guild.scheduledEvents(): List<ScheduledEvent> = currentClient().scheduledEvents(id)

/** An event somewhere outside Discord. For one in a voice channel, see `createVoiceEvent`. */
suspend fun Guild.createEvent(
    name: String, location: String, startsAt: Instant, endsAt: Instant, description: String? = null,
    reason: String? = null,
): ScheduledEvent = currentClient().createExternalEvent(id, name, location, startsAt, endsAt, description, reason)
