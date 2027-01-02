package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.*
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
    /** One color, a gradient between two, or the three of the holographic style. */
    var colors: RoleColors = RoleColors(color)
        internal set

    val mention: String get() = "<@&$id>"

    fun iconUrl(size: Int = 64): String? = icon?.let { image("role-icons/$id", it, size) }

    fun iconUrl(format: ImageFormat, size: Int = 64): String? = icon?.let { image("role-icons/$id", it, size, format) }
}

data class RoleColors(val primary: Int, val secondary: Int? = null, val tertiary: Int? = null)

internal fun parseRole(json: JsonObject) = Role(
    json.string("id"), json.string("name"), json.long("permissions"), json.int("color") ?: 0,
    json.int("position") ?: 0, json.flag("hoist"), json.flag("mentionable"), json.flag("managed"),
    icon = json.stringOrNull("icon"),
    unicodeEmoji = json.stringOrNull("unicode_emoji"),
    botId = json.obj("tags")?.stringOrNull("bot_id"),
    // Discord marks this tag by the key being there, with a null value.
    isBoosterRole = json.obj("tags")?.containsKey("premium_subscriber") == true,
).also { role ->
    json.obj("colors")?.let {
        role.colors = RoleColors(it.int("primary_color") ?: 0, it.int("secondary_color"), it.int("tertiary_color"))
    }
}
