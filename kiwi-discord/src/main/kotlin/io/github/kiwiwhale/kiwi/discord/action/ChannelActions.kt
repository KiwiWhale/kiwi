package io.github.kiwiwhale.kiwi.discord.action

import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.message.MessageBuilder
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.message
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

suspend fun Channel.send(text: String): Message = currentClient().send(id, text)

suspend fun Channel.send(message: OutgoingMessage): Message = currentClient().send(id, message)

suspend fun Channel.send(block: MessageBuilder.() -> Unit): Message = send(message(block))

suspend fun Channel.message(messageId: String): Message = currentClient().message(id, messageId)

/** From the newest message back. */
fun Channel.history(): Flow<Message> = flow { emitAll(currentClient().historyFlow(id)) }

suspend fun Channel.purge(count: Int, matching: (Message) -> Boolean = { true }): Int =
    currentClient().purge(id, count, matching)

suspend fun Channel.delete(reason: String? = null) = currentClient().deleteChannel(id, reason)

// Members and users
