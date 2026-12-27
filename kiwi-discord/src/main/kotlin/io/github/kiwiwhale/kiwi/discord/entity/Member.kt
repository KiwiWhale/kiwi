package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.instant
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.long
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.internal.strings
import kotlinx.serialization.json.JsonObject
import java.time.Instant

data class Member(
    val user: User,
    val nick: String? = null,
    val roleIds: List<String> = emptyList(),
    /** Filled in by interactions. For anything else, ask the cache with `bot.cache.permissions`. */
    val permissions: Long = 0,
    val joinedAt: Instant? = null,
    val timedOutUntil: Instant? = null,
    /** An avatar for this server only. */
    val avatar: String? = null,
    /** The server this membership is in, when Discord or the request says so. */
    val guildId: String? = null,
    /** Since when they have been boosting the server. */
    val boostingSince: Instant? = null,
    val deafened: Boolean = false,
    val muted: Boolean = false,
    /** Has not passed the server's membership screening yet. */
    val pending: Boolean = false,
    val flags: Int = 0,
    /** A banner for this server only, as an image hash. */
    val banner: String? = null,
) {
    val displayName: String get() = nick ?: user.displayName
    val mention: String get() = user.mention

    /** The server avatar if there is one, otherwise the account's. */
    fun avatarUrl(guildId: String, size: Int = 1024): String =
        avatar?.let { image("guilds/$guildId/users/${user.id}/avatars", it, size) } ?: user.avatarUrl(size)

    fun has(permission: Permission): Boolean =
        permissions and Permission.ADMINISTRATOR.bit != 0L || permissions and permission.bit != 0L
}

internal fun parseMember(
    json: JsonObject, user: JsonObject? = json.obj("user"), guildId: String? = json.stringOrNull("guild_id"),
) = Member(
    user = user?.let(::parseUser) ?: User("", ""),
    nick = json.stringOrNull("nick"),
    roleIds = json.strings("roles"),
    permissions = json.long("permissions"),
    joinedAt = json.instant("joined_at"),
    timedOutUntil = json.instant("communication_disabled_until"),
    avatar = json.stringOrNull("avatar"),
    guildId = guildId,
    boostingSince = json.instant("premium_since"),
    deafened = json.flag("deaf"),
    muted = json.flag("mute"),
    pending = json.flag("pending"),
    flags = json.int("flags") ?: 0,
    banner = json.stringOrNull("banner"),
)
