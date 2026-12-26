package io.github.kiwiwhale.kiwi.discord

import kotlinx.serialization.json.JsonObject
import kotlin.reflect.KClass

sealed interface DiscordEvent

data class Ready(val user: User, val guildIds: List<String>) : DiscordEvent

/** Sent for every server at startup, and again after an outage. */
data class GuildAvailable(val id: String, val name: String) : DiscordEvent

/** The bot was added to a server. */
data class GuildJoin(val id: String, val name: String) : DiscordEvent
data class GuildLeft(val id: String) : DiscordEvent
data class MessageCreate(val message: Message) : DiscordEvent
data class MessageUpdate(val message: Message) : DiscordEvent
data class MessageDelete(val id: String, val channelId: String, val guildId: String?) : DiscordEvent
data class MessageBulkDelete(val ids: List<String>, val channelId: String, val guildId: String?) : DiscordEvent
data class MemberJoin(val guildId: String, val member: Member) : DiscordEvent
data class MemberUpdate(val guildId: String, val member: Member) : DiscordEvent
data class MemberLeave(val guildId: String, val user: User) : DiscordEvent
data class BanAdd(val guildId: String, val user: User) : DiscordEvent
data class BanRemove(val guildId: String, val user: User) : DiscordEvent
data class ReactionAdd(val userId: String, val channelId: String, val messageId: String, val emoji: String) : DiscordEvent
data class ReactionRemove(val userId: String, val channelId: String, val messageId: String, val emoji: String) : DiscordEvent
data class ChannelCreate(val channel: Channel) : DiscordEvent
data class ChannelUpdate(val channel: Channel) : DiscordEvent
data class ChannelDelete(val channel: Channel) : DiscordEvent
data class ThreadCreate(val thread: Channel) : DiscordEvent
data class RoleCreate(val guildId: String, val role: Role) : DiscordEvent
data class RoleDelete(val guildId: String, val roleId: String) : DiscordEvent

/** [channelId] is null when the user left voice. */
data class VoiceStateUpdate(val guildId: String?, val userId: String, val channelId: String?) : DiscordEvent

/** Every dispatch, including ones without a typed class. */
data class RawEvent(val name: String, val data: JsonObject) : DiscordEvent

internal fun parseEvent(name: String, data: JsonObject): DiscordEvent? = when (name) {
    "READY" -> Ready(parseUser(data.obj("user")!!), data.objects("guilds").map { it.string("id") })
    "GUILD_CREATE" -> GuildAvailable(data.string("id"), data.string("name"))
    // An "unavailable" server is an outage, not the bot being removed.
    "GUILD_DELETE" -> if (data.flag("unavailable")) null else GuildLeft(data.string("id"))
    "MESSAGE_CREATE" -> MessageCreate(parseMessage(data))
    "MESSAGE_UPDATE" -> MessageUpdate(parseMessage(data))
    "MESSAGE_DELETE" -> MessageDelete(data.string("id"), data.string("channel_id"), data.stringOrNull("guild_id"))
    "MESSAGE_DELETE_BULK" ->
        MessageBulkDelete(data.strings("ids"), data.string("channel_id"), data.stringOrNull("guild_id"))
    "GUILD_MEMBER_ADD" -> MemberJoin(data.string("guild_id"), parseMember(data))
    "GUILD_MEMBER_UPDATE" -> MemberUpdate(data.string("guild_id"), parseMember(data))
    "GUILD_MEMBER_REMOVE" -> MemberLeave(data.string("guild_id"), parseUser(data.obj("user")!!))
    "GUILD_BAN_ADD" -> BanAdd(data.string("guild_id"), parseUser(data.obj("user")!!))
    "GUILD_BAN_REMOVE" -> BanRemove(data.string("guild_id"), parseUser(data.obj("user")!!))
    "MESSAGE_REACTION_ADD" -> ReactionAdd(
        data.string("user_id"), data.string("channel_id"), data.string("message_id"), data.obj("emoji")!!.string("name"),
    )
    "MESSAGE_REACTION_REMOVE" -> ReactionRemove(
        data.string("user_id"), data.string("channel_id"), data.string("message_id"), data.obj("emoji")!!.string("name"),
    )
    "CHANNEL_CREATE" -> ChannelCreate(parseChannel(data))
    "CHANNEL_UPDATE" -> ChannelUpdate(parseChannel(data))
    "CHANNEL_DELETE" -> ChannelDelete(parseChannel(data))
    "THREAD_CREATE" -> ThreadCreate(parseChannel(data))
    "GUILD_ROLE_CREATE" -> RoleCreate(data.string("guild_id"), parseRole(data.obj("role")!!))
    "GUILD_ROLE_DELETE" -> RoleDelete(data.string("guild_id"), data.string("role_id"))
    "VOICE_STATE_UPDATE" ->
        VoiceStateUpdate(data.stringOrNull("guild_id"), data.string("user_id"), data.stringOrNull("channel_id"))
    else -> null
}

private val messageIntents = setOf(Intent.GUILD_MESSAGES, Intent.DIRECT_MESSAGES)
private val reactionIntents = setOf(Intent.GUILD_MESSAGE_REACTIONS, Intent.DIRECT_MESSAGE_REACTIONS)

/** Intents added automatically when an event is subscribed. MESSAGE_CONTENT is always opt-in. */
internal fun intentsFor(event: KClass<*>): Set<Intent> = when (event) {
    MessageCreate::class, MessageUpdate::class, MessageDelete::class, MessageBulkDelete::class -> messageIntents
    ReactionAdd::class, ReactionRemove::class -> reactionIntents
    MemberJoin::class, MemberUpdate::class, MemberLeave::class -> setOf(Intent.GUILD_MEMBERS)
    BanAdd::class, BanRemove::class -> setOf(Intent.GUILD_MODERATION)
    VoiceStateUpdate::class -> setOf(Intent.GUILD_VOICE_STATES)
    else -> emptySet()
}
