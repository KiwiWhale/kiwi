package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.serialization.json.JsonObject

/** A Unicode emoji (only [name]) or a custom one (with [id]). */
data class Emoji(val name: String, val id: String? = null, val animated: Boolean = false) {
    /** How to write it inside a message. */
    val format: String get() = if (id == null) name else "<${if (animated) "a" else ""}:$name:$id>"

    /** How reactions refer to it. */
    val reaction: String get() = if (id == null) name else "$name:$id"

    companion object {
        private val custom = Regex("<(a?):(\\w+):(\\d+)>")

        /** Reads "🎉", "<:kiwi:123>" or "kiwi:123". */
        fun of(text: String): Emoji {
            custom.matchEntire(text)?.let { return Emoji(it.groupValues[2], it.groupValues[3], it.groupValues[1] == "a") }
            val parts = text.split(':')
            return if (parts.size == 2 && parts[1].all(Char::isDigit)) Emoji(parts[0], parts[1]) else Emoji(text)
        }
    }
}

data class Sticker(val id: String, val name: String, val tags: String, val description: String? = null)

/** A soundboard sound. [guildId] is null for Discord's built-in ones. */
data class SoundboardSound(
    val id: String, val name: String, val volume: Double, val guildId: String?, val emoji: String?,
)

internal fun parseEmoji(json: JsonObject) = Emoji(json.string("name"), json.stringOrNull("id"), json.flag("animated"))

internal fun parseSticker(json: JsonObject) =
    Sticker(json.string("id"), json.string("name"), json.string("tags"), json.stringOrNull("description"))

internal fun parseSound(json: JsonObject) = SoundboardSound(
    json.string("sound_id"), json.string("name"), json.stringOrNull("volume")?.toDoubleOrNull() ?: 1.0,
    json.stringOrNull("guild_id"), json.stringOrNull("emoji_name"),
)
