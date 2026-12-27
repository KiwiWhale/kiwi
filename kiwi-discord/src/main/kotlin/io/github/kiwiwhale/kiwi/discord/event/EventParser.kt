package io.github.kiwiwhale.kiwi.discord.event

import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Guild
import io.github.kiwiwhale.kiwi.discord.entity.Intent
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.Presence
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.entity.VoiceState
import io.github.kiwiwhale.kiwi.discord.entity.parseAuditLogEntry
import io.github.kiwiwhale.kiwi.discord.entity.parseAutoModRule
import io.github.kiwiwhale.kiwi.discord.entity.parseChannel
import io.github.kiwiwhale.kiwi.discord.entity.parseEmoji
import io.github.kiwiwhale.kiwi.discord.entity.parseEntitlement
import io.github.kiwiwhale.kiwi.discord.entity.parseGuild
import io.github.kiwiwhale.kiwi.discord.entity.parseInvite
import io.github.kiwiwhale.kiwi.discord.entity.parseMember
import io.github.kiwiwhale.kiwi.discord.entity.parseMessage
import io.github.kiwiwhale.kiwi.discord.entity.parsePresence
import io.github.kiwiwhale.kiwi.discord.entity.parseRole
import io.github.kiwiwhale.kiwi.discord.entity.parseScheduledEvent
import io.github.kiwiwhale.kiwi.discord.entity.parseSound
import io.github.kiwiwhale.kiwi.discord.entity.parseStage
import io.github.kiwiwhale.kiwi.discord.entity.parseSticker
import io.github.kiwiwhale.kiwi.discord.entity.parseUser
import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.objects
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.internal.strings
import kotlinx.serialization.json.JsonObject
import kotlin.reflect.KClass

private fun JsonObject.emojiName(): String = obj("emoji")?.string("name").orEmpty()

/** [previous] is what the cache held before this dispatch. */
internal fun parseEvent(name: String, data: JsonObject, previous: Any? = null): DiscordEvent? = when (name) {
    "READY" -> Ready(parseUser(data.obj("user")!!), data.objects("guilds").map { it.string("id") })
    "RESUMED" -> Resumed
    "USER_UPDATE" -> UserUpdate(parseUser(data))
    "GUILD_CREATE" -> GuildAvailable(data.string("id"), data.string("name"))
    "GUILD_DELETE" -> if (data.flag("unavailable")) null else GuildLeft(data.string("id"))
    "GUILD_UPDATE" -> GuildUpdate(parseGuild(data), previous as? Guild)
    "MESSAGE_CREATE" -> MessageCreate(parseMessage(data))
    "MESSAGE_UPDATE" -> MessageUpdate(parseMessage(data), previous as? Message)
    "MESSAGE_DELETE" -> MessageDelete(data.string("id"), data.string("channel_id"), data.stringOrNull("guild_id"), previous as? Message)
    "MESSAGE_DELETE_BULK" -> MessageBulkDelete(data.strings("ids"), data.string("channel_id"), data.stringOrNull("guild_id"), (previous as? List<*>).orEmpty().filterIsInstance<Message>())
    "MESSAGE_REACTION_ADD" -> ReactionAdd(data.string("user_id"), data.string("channel_id"), data.string("message_id"), data.emojiName())
    "MESSAGE_REACTION_REMOVE" -> ReactionRemove(data.string("user_id"), data.string("channel_id"), data.string("message_id"), data.emojiName())
    "MESSAGE_REACTION_REMOVE_ALL" -> ReactionRemoveAll(data.string("channel_id"), data.string("message_id"))
    "MESSAGE_REACTION_REMOVE_EMOJI" -> ReactionRemoveEmoji(data.string("channel_id"), data.string("message_id"), data.emojiName())
    "MESSAGE_POLL_VOTE_ADD" -> PollVoteAdd(data.string("user_id"), data.string("channel_id"), data.string("message_id"), data.int("answer_id") ?: 0)
    "MESSAGE_POLL_VOTE_REMOVE" -> PollVoteRemove(data.string("user_id"), data.string("channel_id"), data.string("message_id"), data.int("answer_id") ?: 0)
    "TYPING_START" -> TypingStart(data.string("user_id"), data.string("channel_id"), data.stringOrNull("guild_id"))
    "GUILD_MEMBER_ADD" -> MemberJoin(data.string("guild_id"), parseMember(data))
    "GUILD_MEMBER_UPDATE" -> MemberUpdate(data.string("guild_id"), parseMember(data), previous as? Member)
    "GUILD_MEMBER_REMOVE" -> MemberLeave(data.string("guild_id"), parseUser(data.obj("user")!!), previous as? Member)
    "GUILD_BAN_ADD" -> BanAdd(data.string("guild_id"), parseUser(data.obj("user")!!))
    "GUILD_BAN_REMOVE" -> BanRemove(data.string("guild_id"), parseUser(data.obj("user")!!))
    "GUILD_AUDIT_LOG_ENTRY_CREATE" -> AuditLogEntryCreate(data.string("guild_id"), parseAuditLogEntry(data))
    "CHANNEL_CREATE" -> ChannelCreate(parseChannel(data))
    "CHANNEL_UPDATE" -> ChannelUpdate(parseChannel(data), previous as? Channel)
    "CHANNEL_DELETE" -> ChannelDelete(parseChannel(data))
    "CHANNEL_PINS_UPDATE" -> ChannelPinsUpdate(data.string("channel_id"), data.stringOrNull("guild_id"))
    "THREAD_CREATE" -> ThreadCreate(parseChannel(data), data.flag("newly_created"))
    "THREAD_UPDATE" -> ThreadUpdate(parseChannel(data), previous as? Channel)
    "THREAD_DELETE" -> ThreadDelete(data.string("id"), data.string("guild_id"), data.stringOrNull("parent_id"))
    "THREAD_MEMBERS_UPDATE" -> ThreadMembersUpdate(data.string("id"), data.string("guild_id"), data.objects("added_members").map { it.string("user_id") }, data.strings("removed_member_ids"))
    "GUILD_ROLE_CREATE" -> RoleCreate(data.string("guild_id"), parseRole(data.obj("role")!!))
    "GUILD_ROLE_UPDATE" -> RoleUpdate(data.string("guild_id"), parseRole(data.obj("role")!!), previous as? Role)
    "GUILD_ROLE_DELETE" -> RoleDelete(data.string("guild_id"), data.string("role_id"), previous as? Role)
    "GUILD_EMOJIS_UPDATE" -> EmojisUpdate(data.string("guild_id"), data.objects("emojis").map(::parseEmoji))
    "GUILD_STICKERS_UPDATE" -> StickersUpdate(data.string("guild_id"), data.objects("stickers").map(::parseSticker))
    "GUILD_INTEGRATIONS_UPDATE" -> IntegrationsUpdate(data.string("guild_id"))
    "WEBHOOKS_UPDATE" -> WebhooksUpdate(data.string("guild_id"), data.string("channel_id"))
    "INVITE_CREATE" -> InviteCreate(parseInvite(data))
    "INVITE_DELETE" -> InviteDelete(data.string("code"), data.string("channel_id"), data.stringOrNull("guild_id"))
    "VOICE_STATE_UPDATE" -> VoiceStateUpdate(data.stringOrNull("guild_id"), data.string("user_id"), data.stringOrNull("channel_id"), (previous as? VoiceState)?.channelId, data.stringOrNull("session_id").orEmpty())
    "VOICE_SERVER_UPDATE" -> VoiceServerUpdate(data.string("guild_id"), data.string("token"), data.stringOrNull("endpoint"))
    "VOICE_CHANNEL_EFFECT_SEND" -> VoiceChannelEffect(data.string("guild_id"), data.string("channel_id"), data.string("user_id"), data.obj("emoji")?.stringOrNull("name"), data.stringOrNull("sound_id"))
    "GUILD_SOUNDBOARD_SOUND_CREATE" -> SoundCreate(parseSound(data))
    "GUILD_SOUNDBOARD_SOUND_UPDATE" -> SoundUpdate(parseSound(data))
    "GUILD_SOUNDBOARD_SOUND_DELETE" -> SoundDelete(data.string("sound_id"), data.string("guild_id"))
    "PRESENCE_UPDATE" -> PresenceUpdate(data.string("guild_id"), parsePresence(data), previous as? Presence)
    "STAGE_INSTANCE_CREATE" -> StageInstanceCreate(parseStage(data))
    "STAGE_INSTANCE_UPDATE" -> StageInstanceUpdate(parseStage(data))
    "STAGE_INSTANCE_DELETE" -> StageInstanceDelete(parseStage(data))
    "GUILD_SCHEDULED_EVENT_CREATE" -> ScheduledEventCreate(parseScheduledEvent(data))
    "GUILD_SCHEDULED_EVENT_UPDATE" -> ScheduledEventUpdate(parseScheduledEvent(data))
    "GUILD_SCHEDULED_EVENT_DELETE" -> ScheduledEventDelete(parseScheduledEvent(data))
    "GUILD_SCHEDULED_EVENT_USER_ADD" -> ScheduledEventUserAdd(data.string("guild_scheduled_event_id"), data.string("user_id"), data.string("guild_id"))
    "GUILD_SCHEDULED_EVENT_USER_REMOVE" -> ScheduledEventUserRemove(data.string("guild_scheduled_event_id"), data.string("user_id"), data.string("guild_id"))
    "AUTO_MODERATION_RULE_CREATE" -> AutoModRuleCreate(parseAutoModRule(data))
    "AUTO_MODERATION_RULE_UPDATE" -> AutoModRuleUpdate(parseAutoModRule(data))
    "AUTO_MODERATION_RULE_DELETE" -> AutoModRuleDelete(parseAutoModRule(data))
    "AUTO_MODERATION_ACTION_EXECUTION" -> AutoModAction(data.string("guild_id"), data.string("rule_id"), data.string("user_id"), data.stringOrNull("channel_id"), data.stringOrNull("message_id"), data.string("content"), data.stringOrNull("matched_keyword"))
    "ENTITLEMENT_CREATE" -> EntitlementCreate(parseEntitlement(data))
    "ENTITLEMENT_UPDATE" -> EntitlementUpdate(parseEntitlement(data))
    "ENTITLEMENT_DELETE" -> EntitlementDelete(parseEntitlement(data))
    else -> null
}

/** Intents added automatically when an event is subscribed. MESSAGE_CONTENT is always opt-in. */
internal fun intentsFor(event: KClass<*>): Set<Intent> = when (event) {
    MessageCreate::class, MessageUpdate::class, MessageDelete::class, MessageBulkDelete::class ->
        setOf(Intent.GUILD_MESSAGES, Intent.DIRECT_MESSAGES)
    ReactionAdd::class, ReactionRemove::class, ReactionRemoveAll::class, ReactionRemoveEmoji::class ->
        setOf(Intent.GUILD_MESSAGE_REACTIONS, Intent.DIRECT_MESSAGE_REACTIONS)
    PollVoteAdd::class, PollVoteRemove::class ->
        setOf(Intent.GUILD_MESSAGE_POLLS, Intent.DIRECT_MESSAGE_POLLS)
    TypingStart::class ->
        setOf(Intent.GUILD_MESSAGE_TYPING, Intent.DIRECT_MESSAGE_TYPING)
    MemberJoin::class, MemberUpdate::class, MemberLeave::class ->
        setOf(Intent.GUILD_MEMBERS)
    BanAdd::class, BanRemove::class, AuditLogEntryCreate::class ->
        setOf(Intent.GUILD_MODERATION)
    EmojisUpdate::class, StickersUpdate::class ->
        setOf(Intent.GUILD_EXPRESSIONS)
    IntegrationsUpdate::class ->
        setOf(Intent.GUILD_INTEGRATIONS)
    WebhooksUpdate::class ->
        setOf(Intent.GUILD_WEBHOOKS)
    InviteCreate::class, InviteDelete::class ->
        setOf(Intent.GUILD_INVITES)
    VoiceStateUpdate::class, VoiceChannelEffect::class ->
        setOf(Intent.GUILD_VOICE_STATES)
    SoundCreate::class, SoundUpdate::class, SoundDelete::class ->
        setOf(Intent.GUILD_EXPRESSIONS)
    PresenceUpdate::class ->
        setOf(Intent.GUILD_PRESENCES)
    ScheduledEventCreate::class, ScheduledEventUpdate::class, ScheduledEventDelete::class, ScheduledEventUserAdd::class, ScheduledEventUserRemove::class ->
        setOf(Intent.GUILD_SCHEDULED_EVENTS)
    AutoModRuleCreate::class, AutoModRuleUpdate::class, AutoModRuleDelete::class ->
        setOf(Intent.AUTO_MODERATION_CONFIGURATION)
    AutoModAction::class ->
        setOf(Intent.AUTO_MODERATION_EXECUTION)
    else -> emptySet()
}
