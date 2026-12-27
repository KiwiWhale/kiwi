package io.github.kiwiwhale.kiwi.discord.entity

import java.time.Instant

private const val DISCORD_EPOCH = 1_420_070_400_000

/** When the thing with this id was made. */
fun snowflakeTime(id: String): Instant = Instant.ofEpochMilli((id.toLong() shr 22) + DISCORD_EPOCH)

/** The smallest id made at [time], for `before` and `after` arguments. */
fun snowflakeAt(time: Instant): String = ((time.toEpochMilli() - DISCORD_EPOCH).coerceAtLeast(0) shl 22).toString()

private const val CDN = "https://cdn.discordapp.com"

internal fun image(path: String, hash: String, size: Int): String {
    require(size in 16..4096 && size and (size - 1) == 0) { "size must be a power of two from 16 to 4096" }
    return "$CDN/$path/$hash.${if (hash.startsWith("a_")) "gif" else "png"}?size=$size"
}

internal fun defaultAvatar(userId: String): String =
    "$CDN/embed/avatars/${((userId.toLongOrNull() ?: 0) shr 22) % 6}.png"
