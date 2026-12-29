package io.github.kiwiwhale.kiwi.discord.action

import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.Flow
import io.github.kiwiwhale.kiwi.discord.entity.User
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

suspend fun Message.forward(toChannelId: String): Message = currentClient().forward(channelId, id, toChannelId)

/** Publishes a message of an announcement channel to the servers following it. */
suspend fun Message.publish() = currentClient().crosspost(channelId, id)

suspend fun Message.removeReaction(emoji: String, userId: String) =
    currentClient().removeReaction(channelId, id, emoji, userId)

/** Takes every reaction off, or every one of [emoji]. */
suspend fun Message.clearReactions(emoji: String? = null) = currentClient().clearReactions(channelId, id, emoji)

fun Message.reactionUsers(emoji: String): Flow<User> =
    flow { emitAll(currentClient().reactionUsersFlow(channelId, id, emoji)) }

suspend fun Message.endPoll(): Message = currentClient().endPoll(channelId, id)

suspend fun Message.pollVoters(answerId: Int): List<User> = currentClient().pollVoters(channelId, id, answerId)
