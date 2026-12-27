package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.long
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.serialization.json.JsonObject

data class Role(
    val id: String,
    val name: String,
    val permissions: Long = 0,
    val color: Int = 0,
    val position: Int = 0,
    val hoist: Boolean = false,
    val mentionable: Boolean = false,
    /** Created by an integration, so it can't be given out by hand. */
    val managed: Boolean = false,
    /** The role icon's image hash, see [iconUrl]. */
    val icon: String? = null,
    val unicodeEmoji: String? = null,
    /** The bot this role belongs to. */
    val botId: String? = null,
    /** The role Discord gives to boosters. */
    val isBoosterRole: Boolean = false,
) {
    val mention: String get() = "<@&$id>"

    fun iconUrl(size: Int = 64): String? = icon?.let { image("role-icons/$id", it, size) }
}

internal fun parseRole(json: JsonObject) = Role(
    json.string("id"), json.string("name"), json.long("permissions"), json.int("color") ?: 0,
    json.int("position") ?: 0, json.flag("hoist"), json.flag("mentionable"), json.flag("managed"),
    icon = json.stringOrNull("icon"),
    unicodeEmoji = json.stringOrNull("unicode_emoji"),
    botId = json.obj("tags")?.stringOrNull("bot_id"),
    // Discord marks this tag by the key being there, with a null value.
    isBoosterRole = json.obj("tags")?.containsKey("premium_subscriber") == true,
)
