package io.github.kiwiwhale.kiwi.discord.channel

import io.github.kiwiwhale.kiwi.discord.action.history
import io.github.kiwiwhale.kiwi.discord.action.bulkDelete
import io.github.kiwiwhale.kiwi.discord.action.pins
import io.github.kiwiwhale.kiwi.discord.action.typing
import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.action.purge
import io.github.kiwiwhale.kiwi.discord.action.send
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.message.MessageBuilder
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import kotlinx.coroutines.flow.Flow

/** A channel with a chat: text, announcement, voice, stage, thread or direct. */
sealed class MessageChannel(channel: Channel) : TypedChannel(channel) {
    suspend fun send(text: String): Message = channel.send(text)

    suspend fun send(message: OutgoingMessage): Message = channel.send(message)

    suspend fun send(block: MessageBuilder.() -> Unit): Message = channel.send(block)

    suspend fun message(messageId: String): Message = channel.message(messageId)

    fun history(): Flow<Message> = channel.history()

    suspend fun typing() = channel.typing()

    suspend fun pins(): List<Message> = channel.pins()

    suspend fun bulkDelete(messageIds: List<String>, reason: String? = null) = channel.bulkDelete(messageIds, reason)

    suspend fun purge(count: Int, matching: (Message) -> Boolean = { true }): Int = channel.purge(count, matching)
}
