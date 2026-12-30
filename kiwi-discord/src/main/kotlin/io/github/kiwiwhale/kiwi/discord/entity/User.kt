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
    val displayName: String get() = globalName ?: username
    val mention: String get() = "<@$id>"
    val createdAt: Instant get() = snowflakeTime(id)

    fun avatarUrl(size: Int = 1024): String = avatar?.let { image("avatars/$id", it, size) } ?: defaultAvatar(id)

    /** The same picture as [format]. Someone without one has a PNG only. */
    fun avatarUrl(format: ImageFormat, size: Int = 1024): String =
        avatar?.let { image("avatars/$id", it, size, format) } ?: defaultAvatar(id)
}

internal fun parseUser(json: JsonObject) =
    User(
        json.string("id"), json.string("username"), json.stringOrNull("global_name"), json.flag("bot"),
        json.stringOrNull("avatar"),
    )
