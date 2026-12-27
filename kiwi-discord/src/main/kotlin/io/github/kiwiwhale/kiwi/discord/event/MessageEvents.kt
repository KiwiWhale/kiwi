package io.github.kiwiwhale.kiwi.discord.event

import io.github.kiwiwhale.kiwi.discord.entity.Message

data class MessageCreate(val message: Message) : DiscordEvent

/** [old] is the cached copy from before the edit, if the message was recent. */
data class MessageUpdate(val message: Message, val old: Message? = null) : DiscordEvent

data class MessageDelete(
    val id: String, val channelId: String, val guildId: String?, val message: Message? = null,
) : DiscordEvent

data class MessageBulkDelete(
    val ids: List<String>, val channelId: String, val guildId: String?, val messages: List<Message> = emptyList(),
) : DiscordEvent

data class ReactionAdd(val userId: String, val channelId: String, val messageId: String, val emoji: String) : DiscordEvent

data class ReactionRemove(val userId: String, val channelId: String, val messageId: String, val emoji: String) : DiscordEvent

data class ReactionRemoveAll(val channelId: String, val messageId: String) : DiscordEvent

/** Every reaction with one emoji was removed. */
data class ReactionRemoveEmoji(val channelId: String, val messageId: String, val emoji: String) : DiscordEvent

data class PollVoteAdd(val userId: String, val channelId: String, val messageId: String, val answerId: Int) : DiscordEvent

data class PollVoteRemove(val userId: String, val channelId: String, val messageId: String, val answerId: Int) : DiscordEvent

data class TypingStart(val userId: String, val channelId: String, val guildId: String?) : DiscordEvent
