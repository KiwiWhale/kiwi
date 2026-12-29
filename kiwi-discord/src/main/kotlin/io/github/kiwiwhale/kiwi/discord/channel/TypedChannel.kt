package io.github.kiwiwhale.kiwi.discord.channel

import io.github.kiwiwhale.kiwi.discord.action.currentClient
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.Invite
import io.github.kiwiwhale.kiwi.discord.action.setPermissions
import io.github.kiwiwhale.kiwi.discord.action.edit
import io.github.kiwiwhale.kiwi.discord.action.createInvite
import io.github.kiwiwhale.kiwi.discord.action.delete
import io.github.kiwiwhale.kiwi.discord.entity.Channel

/**
 * A channel seen as its kind, with what that kind can do. Take one as a command parameter and Discord only
 * offers channels of that kind, or get one with [Channel.typed].
 */
sealed class TypedChannel(val channel: Channel) {
    val id: String get() = channel.id
    val name: String get() = channel.name
    val guildId: String? get() = channel.guildId
    val mention: String get() = channel.mention

    suspend fun delete(reason: String? = null) = channel.delete(reason)

    suspend fun edit(
        name: String? = null, topic: String? = null, reason: String? = null, nsfw: Boolean? = null,
        parentId: String? = null, slowmodeSeconds: Int? = null, userLimit: Int? = null,
    ) = channel.edit(name, topic, reason, nsfw, parentId, slowmodeSeconds, userLimit)

    suspend fun setPermissions(
        targetId: String, member: Boolean = false, allow: Set<Permission> = emptySet(),
        deny: Set<Permission> = emptySet(), reason: String? = null,
    ) = channel.setPermissions(targetId, member, allow, deny, reason)

    suspend fun createInvite(
        maxAge: Duration = 24.hours, maxUses: Int = 0, temporary: Boolean = false, reason: String? = null,
    ): Invite = channel.createInvite(maxAge, maxUses, temporary, reason)

    override fun equals(other: Any?) = other is TypedChannel && other.channel == channel

    override fun hashCode() = channel.hashCode()

    override fun toString() = "${this::class.simpleName}($name)"
}

/** The channel as its kind, or null for a kind kiwi doesn't know. */
val Channel.typed: TypedChannel?
    get() = when (type) {
        0, 5 -> TextChannel(this)
        1, 3 -> DirectChannel(this)
        2, 13 -> VoiceChannel(this)
        4 -> CategoryChannel(this)
        10, 11, 12 -> ThreadChannel(this)
        15, 16 -> ForumChannel(this)
        else -> null
    }

/** A channel from the cache, or from Discord when it isn't there. */
internal suspend fun lookUp(channelId: String): Channel =
    currentClient().let { it.cache?.channel(channelId) ?: it.channel(channelId) }

/** `channel.asKind<VoiceChannel>()`, null if the channel is something else. */
inline fun <reified T : TypedChannel> Channel.asKind(): T? = typed as? T
