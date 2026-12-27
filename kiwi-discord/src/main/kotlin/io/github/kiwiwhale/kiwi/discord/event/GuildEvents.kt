package io.github.kiwiwhale.kiwi.discord.event

import io.github.kiwiwhale.kiwi.discord.entity.AuditLogEntry
import io.github.kiwiwhale.kiwi.discord.entity.AutoModRule
import io.github.kiwiwhale.kiwi.discord.entity.Emoji
import io.github.kiwiwhale.kiwi.discord.entity.Guild
import io.github.kiwiwhale.kiwi.discord.entity.Invite
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.entity.ScheduledEvent
import io.github.kiwiwhale.kiwi.discord.entity.Sticker
import io.github.kiwiwhale.kiwi.discord.entity.User

/** Sent for every server at startup, and again after an outage. */
data class GuildAvailable(val id: String, val name: String) : DiscordEvent

/** The bot was added to a server. */
data class GuildJoin(val id: String, val name: String) : DiscordEvent

data class GuildLeft(val id: String) : DiscordEvent

data class GuildUpdate(val guild: Guild, val old: Guild? = null) : DiscordEvent

data class BanAdd(val guildId: String, val user: User) : DiscordEvent

data class BanRemove(val guildId: String, val user: User) : DiscordEvent

data class AuditLogEntryCreate(val guildId: String, val entry: AuditLogEntry) : DiscordEvent

data class RoleCreate(val guildId: String, val role: Role) : DiscordEvent

data class RoleUpdate(val guildId: String, val role: Role, val old: Role? = null) : DiscordEvent

data class RoleDelete(val guildId: String, val roleId: String, val role: Role? = null) : DiscordEvent

data class EmojisUpdate(val guildId: String, val emojis: List<Emoji>) : DiscordEvent

data class StickersUpdate(val guildId: String, val stickers: List<Sticker>) : DiscordEvent

data class IntegrationsUpdate(val guildId: String) : DiscordEvent

data class WebhooksUpdate(val guildId: String, val channelId: String) : DiscordEvent

data class InviteCreate(val invite: Invite) : DiscordEvent

data class InviteDelete(val code: String, val channelId: String, val guildId: String?) : DiscordEvent

data class ScheduledEventCreate(val event: ScheduledEvent) : DiscordEvent

data class ScheduledEventUpdate(val event: ScheduledEvent) : DiscordEvent

data class ScheduledEventDelete(val event: ScheduledEvent) : DiscordEvent

data class ScheduledEventUserAdd(val eventId: String, val userId: String, val guildId: String) : DiscordEvent

data class ScheduledEventUserRemove(val eventId: String, val userId: String, val guildId: String) : DiscordEvent

data class AutoModRuleCreate(val rule: AutoModRule) : DiscordEvent

data class AutoModRuleUpdate(val rule: AutoModRule) : DiscordEvent

data class AutoModRuleDelete(val rule: AutoModRule) : DiscordEvent

/** AutoMod acted on something. [content] needs the MESSAGE_CONTENT intent. */
data class AutoModAction(
    val guildId: String,
    val ruleId: String,
    val userId: String,
    val channelId: String?,
    val messageId: String?,
    val content: String,
    val matchedKeyword: String?,
) : DiscordEvent
