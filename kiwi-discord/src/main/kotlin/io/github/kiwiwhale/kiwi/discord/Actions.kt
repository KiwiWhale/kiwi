package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration

/** Which bot the current coroutine works for. kiwi puts it on everything it starts. */
internal class CurrentClient(val client: DiscordClient) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<CurrentClient>
}

/** The clients of the running main bots, for coroutines kiwi didn't start, such as scheduled tasks. */
internal val runningClients = CopyOnWriteArrayList<DiscordClient>()

@PublishedApi
internal suspend fun currentClient(): DiscordClient = currentCoroutineContext()[CurrentClient]?.client
    ?: runningClients.singleOrNull()
    ?: throw KiwiException(
        if (runningClients.isEmpty()) "No bot is running" else "Several bots are running here: use a DiscordClient",
    )

// Messages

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

private fun Member.server(): String = guildId
    ?: throw KiwiException("This member doesn't say which server it is from: use a DiscordClient")

suspend fun Member.timeout(duration: Duration, reason: String? = null) =
    currentClient().timeout(server(), user.id, duration, reason)

suspend fun Member.removeTimeout(reason: String? = null) = currentClient().removeTimeout(server(), user.id, reason)

suspend fun Member.kick(reason: String? = null) = currentClient().kick(server(), user.id, reason)

suspend fun Member.ban(reason: String? = null, deleteMessages: Duration = Duration.ZERO) =
    currentClient().ban(server(), user.id, reason, deleteMessages)

suspend fun Member.addRole(roleId: String, reason: String? = null) =
    currentClient().addRole(server(), user.id, roleId, reason)

suspend fun Member.removeRole(roleId: String, reason: String? = null) =
    currentClient().removeRole(server(), user.id, roleId, reason)

suspend fun Member.setNickname(nick: String?, reason: String? = null) =
    currentClient().setNickname(server(), user.id, nick, reason)

/** Moves them to another voice channel, or out of voice with null. */
suspend fun Member.moveTo(channelId: String?, reason: String? = null) =
    currentClient().moveMember(server(), user.id, channelId, reason)

/** From the cache: false when the server or channel isn't in it. */
suspend fun Member.can(permission: Permission, channel: Channel? = null): Boolean =
    currentClient().cache?.permissions(server(), this, channel?.id)?.contains(permission) == true

/** Whether the role order lets this member kick, ban or time out [target]. */
suspend fun Member.canModerate(target: Member): Boolean =
    currentClient().cache?.canModerate(server(), user.id, target.user.id) == true

suspend fun User.directMessage(text: String): Message = currentClient().directMessage(id, text)

suspend fun User.directMessage(message: OutgoingMessage): Message = currentClient().directMessage(id, message)
