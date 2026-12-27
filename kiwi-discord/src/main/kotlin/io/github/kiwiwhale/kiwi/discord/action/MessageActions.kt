package io.github.kiwiwhale.kiwi.discord.action

import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.message.MessageBuilder
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.message

suspend fun Message.reply(text: String): Message = currentClient().reply(this, text)

suspend fun Message.reply(message: OutgoingMessage): Message = currentClient().reply(this, message)

suspend fun Message.reply(block: MessageBuilder.() -> Unit): Message = reply(message(block))

/** Only the bot's own messages can be edited. */
suspend fun Message.edit(message: OutgoingMessage) = currentClient().edit(channelId, id, message)

suspend fun Message.edit(text: String) = edit(message { content = text })

suspend fun Message.edit(block: MessageBuilder.() -> Unit) = edit(message(block))

suspend fun Message.delete() = currentClient().delete(channelId, id)

suspend fun Message.react(emoji: String) = currentClient().react(channelId, id, emoji)

suspend fun Message.unreact(emoji: String) = currentClient().unreact(channelId, id, emoji)

suspend fun Message.pin() = currentClient().pin(channelId, id)

suspend fun Message.unpin() = currentClient().unpin(channelId, id)

suspend fun Message.startThread(name: String): Channel = currentClient().startThread(channelId, id, name)

/** The message as it is now. */
suspend fun Message.refresh(): Message = currentClient().message(channelId, id)

// Channels
