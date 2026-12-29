package io.github.kiwiwhale.kiwi.discord.action

import io.github.kiwiwhale.kiwi.discord.entity.VoiceState
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import kotlin.time.Duration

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

suspend fun Member.setRoles(roleIds: List<String>, reason: String? = null) =
    currentClient().setRoles(server(), user.id, roleIds, reason)

suspend fun Member.mute(muted: Boolean = true, reason: String? = null) =
    currentClient().serverMute(server(), user.id, muted, reason)

suspend fun Member.deafen(deafened: Boolean = true, reason: String? = null) =
    currentClient().serverDeafen(server(), user.id, deafened, reason)

/** Where they are in voice, or null. */
suspend fun Member.voiceState(): VoiceState? = currentClient().voiceState(server(), user.id)
