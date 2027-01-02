package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.serialization.json.JsonObject
import java.time.Instant

data class User(
    val id: String,
    val username: String,
    val globalName: String? = null,
    val bot: Boolean = false,
    /** The image hash, see [avatarUrl]. */
    val avatar: String? = null,
) {
    /** The server tag shown next to the name, if they wear one. */
    var serverTag: ServerTag? = null
        internal set

    val displayName: String get() = globalName ?: username
    val mention: String get() = "<@$id>"
    val createdAt: Instant get() = snowflakeTime(id)

    fun avatarUrl(size: Int = 1024): String = avatar?.let { image("avatars/$id", it, size) } ?: defaultAvatar(id)

    /** The same picture as [format]. Someone without one has a PNG only. */
    fun avatarUrl(format: ImageFormat, size: Int = 1024): String =
        avatar?.let { image("avatars/$id", it, size, format) } ?: defaultAvatar(id)
}

data class ServerTag(val guildId: String, val tag: String, val badge: String? = null) {
    fun badgeUrl(size: Int = 64): String? = badge?.let { image("guild-tag-badges/$guildId", it, size) }
}

internal fun parseUser(json: JsonObject) =
    User(
        json.string("id"), json.string("username"), json.stringOrNull("global_name"), json.flag("bot"),
        json.stringOrNull("avatar"),
    ).also { user ->
        val worn = json["primary_guild"] as? JsonObject ?: return@also
        // null or false means they have no tag on, whatever else is filled in.
        if (!worn.flag("identity_enabled")) return@also
        val guildId = worn.stringOrNull("identity_guild_id") ?: return@also
        val tag = worn.stringOrNull("tag") ?: return@also
        user.serverTag = ServerTag(guildId, tag, worn.stringOrNull("badge"))
    }
