package io.github.kiwiwhale.kiwi.discord.action

import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration
import io.github.kiwiwhale.kiwi.discord.entity.Webhook
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.Invite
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

suspend fun Channel.edit(
    name: String? = null, topic: String? = null, reason: String? = null, nsfw: Boolean? = null,
    parentId: String? = null, slowmodeSeconds: Int? = null, userLimit: Int? = null,
) = currentClient().editChannel(id, name, topic, reason, nsfw, parentId, slowmodeSeconds, userLimit)

/** Lets a role, or with [member] a user, do [allow] and not [deny] here. */
suspend fun Channel.setPermissions(
    targetId: String, member: Boolean = false, allow: Set<Permission> = emptySet(), deny: Set<Permission> = emptySet(),
    reason: String? = null,
) = currentClient().setPermissions(id, targetId, member, allow, deny, reason)

suspend fun Channel.removePermissions(targetId: String, reason: String? = null) =
    currentClient().removePermissions(id, targetId, reason)

suspend fun Channel.createInvite(
    maxAge: Duration = 24.hours, maxUses: Int = 0, temporary: Boolean = false, reason: String? = null,
): Invite = currentClient().createInvite(id, maxAge, maxUses, temporary, reason)

suspend fun Channel.invites(): List<Invite> = currentClient().channelInvites(id)

/** Shows "is typing" for a few seconds. */
suspend fun Channel.typing() = currentClient().typing(id)

suspend fun Channel.pins(): List<Message> = currentClient().pins(id)

suspend fun Channel.bulkDelete(messageIds: List<String>, reason: String? = null) =
    currentClient().bulkDelete(id, messageIds, reason)

suspend fun Channel.createWebhook(name: String, reason: String? = null): Webhook =
    currentClient().createWebhook(id, name, reason)

suspend fun Channel.webhooks(): List<Webhook> = currentClient().webhooks(id)

/** Copies what is published here into [targetChannelId]. For announcement channels. */
suspend fun Channel.follow(targetChannelId: String) = currentClient().follow(id, targetChannelId)
