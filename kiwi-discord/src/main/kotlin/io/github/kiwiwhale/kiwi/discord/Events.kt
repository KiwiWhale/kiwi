package io.github.kiwiwhale.kiwi.discord

import kotlinx.serialization.json.JsonObject
import kotlin.reflect.KClass

sealed interface DiscordEvent

data class Ready(val user: User, val guildIds: List<String>) : DiscordEvent
data class GuildAvailable(val id: String, val name: String) : DiscordEvent
data class GuildLeft(val id: String) : DiscordEvent
data class MessageCreate(val message: Message) : DiscordEvent
data class MessageUpdate(val message: Message) : DiscordEvent
data class MessageDelete(val id: String, val channelId: String, val guildId: String?) : DiscordEvent
data class MemberJoin(val guildId: String, val member: Member) : DiscordEvent
data class MemberLeave(val guildId: String, val user: User) : DiscordEvent
data class ReactionAdd(val userId: String, val channelId: String, val messageId: String, val emoji: String) : DiscordEvent
data class ReactionRemove(val userId: String, val channelId: String, val messageId: String, val emoji: String) : DiscordEvent

/** Every dispatch, including ones without a typed class. */
data class RawEvent(val name: String, val data: JsonObject) : DiscordEvent

internal fun parseEvent(name: String, data: JsonObject): DiscordEvent? = when (name) {
    "READY" -> Ready(parseUser(data.obj("user")!!), data.objects("guilds").map { it.string("id") })
    "GUILD_CREATE" -> GuildAvailable(data.string("id"), data.string("name"))
    "GUILD_DELETE" -> GuildLeft(data.string("id"))
    "MESSAGE_CREATE" -> MessageCreate(parseMessage(data))
    "MESSAGE_UPDATE" -> MessageUpdate(parseMessage(data))
    "MESSAGE_DELETE" -> MessageDelete(data.string("id"), data.string("channel_id"), data.stringOrNull("guild_id"))
    "GUILD_MEMBER_ADD" -> MemberJoin(data.string("guild_id"), parseMember(data))
    "GUILD_MEMBER_REMOVE" -> MemberLeave(data.string("guild_id"), parseUser(data.obj("user")!!))
    "MESSAGE_REACTION_ADD" -> ReactionAdd(
        data.string("user_id"), data.string("channel_id"), data.string("message_id"), data.obj("emoji")!!.string("name"),
    )
    "MESSAGE_REACTION_REMOVE" -> ReactionRemove(
        data.string("user_id"), data.string("channel_id"), data.string("message_id"), data.obj("emoji")!!.string("name"),
    )
    else -> null
}

private val messageIntents = setOf(Intent.GUILD_MESSAGES, Intent.DIRECT_MESSAGES)
private val reactionIntents = setOf(Intent.GUILD_MESSAGE_REACTIONS, Intent.DIRECT_MESSAGE_REACTIONS)

/** Intents added automatically when an event is subscribed. MESSAGE_CONTENT is always opt-in. */
internal fun intentsFor(event: KClass<*>): Set<Intent> = when (event) {
    MessageCreate::class, MessageUpdate::class, MessageDelete::class -> messageIntents
    ReactionAdd::class, ReactionRemove::class -> reactionIntents
    MemberJoin::class, MemberLeave::class -> setOf(Intent.GUILD_MEMBERS)
    else -> emptySet()
}
