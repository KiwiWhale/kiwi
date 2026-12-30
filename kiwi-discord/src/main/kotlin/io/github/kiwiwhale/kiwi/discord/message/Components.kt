package io.github.kiwiwhale.kiwi.discord.message

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.entity.ChannelType
import io.github.kiwiwhale.kiwi.discord.entity.Emoji
import io.github.kiwiwhale.kiwi.discord.interaction.customId
import kotlinx.serialization.json.*

internal fun emojiJson(text: String) = Emoji.of(text).let { emoji ->
    buildJsonObject {
        put("name", emoji.name)
        emoji.id?.let { put("id", it) }
        if (emoji.animated) put("animated", true)
    }
}

internal fun limit(value: String, max: Int, what: String): String {
    if (value.length > max) throw KiwiException("$what is longer than $max characters")
    return value
}

@KiwiDsl
class RowBuilder {
    internal val components = ArrayList<JsonObject>()

    /** [emoji] is a Unicode emoji or `<:name:id>`. With one, [label] may be empty. */
    fun button(
        id: String, label: String, style: ButtonStyle = ButtonStyle.PRIMARY, disabled: Boolean = false,
        emoji: String? = null,
    ) {
        components += buildJsonObject {
            put("type", 2)
            put("style", style.value)
            put("custom_id", limit(id, 100, "custom_id"))
            if (label.isNotEmpty()) put("label", limit(label, 80, "Button label"))
            emoji?.let { put("emoji", emojiJson(it)) }
            put("disabled", disabled)
        }
    }

    /** A button whose click reaches the `@Button` function that takes [data]'s class. */
    fun button(
        data: Any, label: String, style: ButtonStyle = ButtonStyle.PRIMARY, disabled: Boolean = false,
        emoji: String? = null,
    ) = button(customId(data), label, style, disabled, emoji)

    /** A button that opens a menu of more actions. The message then can't have `content` or embeds. */
    fun overflow(block: OverflowBuilder.() -> Unit) {
        components += OverflowBuilder().apply(block).build()
    }

    fun link(url: String, label: String, emoji: String? = null) {
        components += buildJsonObject {
            put("type", 2)
            put("style", 5)
            put("url", url)
            put("label", limit(label, 80, "Button label"))
            emoji?.let { put("emoji", emojiJson(it)) }
        }
    }
}

/** The items of an overflow menu: at most 8, counting those in groups. */
@KiwiDsl
class OverflowBuilder internal constructor() {
    private val loose = ArrayList<JsonObject>()
    private val groups = ArrayList<Pair<String?, List<JsonObject>>>()
    private var grouped = false

    /** Clicking it reaches the `@Button` function for [id]. */
    fun item(
        id: String, label: String, description: String? = null, danger: Boolean = false, disabled: Boolean = false,
        emoji: String? = null,
    ) {
        loose += menuItem(label, description, emoji) {
            put("style", if (danger) 2 else 1)
            put("custom_id", limit(id, 100, "custom_id"))
            put("disabled", disabled)
        }
    }

    /** An item whose click reaches the `@Button` function that takes [data]'s class. */
    fun item(
        data: Any, label: String, description: String? = null, danger: Boolean = false, disabled: Boolean = false,
        emoji: String? = null,
    ) = item(customId(data), label, description, danger, disabled, emoji)

    fun link(url: String, label: String, description: String? = null, emoji: String? = null) {
        loose += menuItem(label, description, emoji) {
            put("style", 3)
            put("url", limit(url, 512, "url"))
        }
    }

    /** Items shown together under [label]. */
    fun group(label: String? = null, block: OverflowBuilder.() -> Unit) {
        if (grouped) throw KiwiException("A group can't be inside another group")
        flush()
        val inner = OverflowBuilder().also { it.grouped = true }.apply(block)
        if (inner.loose.isEmpty()) throw KiwiException("A menu group needs an item")
        groups += label?.let { limit(it, 80, "Group label") } to inner.loose.toList()
    }

    private fun flush() {
        if (loose.isEmpty()) return
        groups += null to loose.toList()
        loose.clear()
    }

    internal fun build(): JsonObject {
        flush()
        if (groups.sumOf { it.second.size } !in 1..8) throw KiwiException("An overflow menu needs 1 to 8 items")
        return buildJsonObject {
            put("type", 25)
            putJsonArray("groups") {
                groups.forEach { [label, items] ->
                    addJsonObject {
                        label?.let { put("label", it) }
                        put("components", buildJsonArray { items.forEach { add(it) } })
                    }
                }
            }
        }
    }

    private fun menuItem(label: String, description: String?, emoji: String?, rest: JsonObjectBuilder.() -> Unit) =
        buildJsonObject {
            put("type", 26)
            put("label", limit(label, 80, "Menu item label"))
            description?.let { put("description", limit(it, 100, "Menu item description")) }
            emoji?.let { put("emoji", emojiJson(it)) }
            rest()
        }
}

@KiwiDsl
class SelectBuilder {
    private val options = ArrayList<JsonObject>()

    fun option(
        value: String, label: String = value, description: String? = null, default: Boolean = false,
        emoji: String? = null,
    ) {
        options += buildJsonObject {
            put("value", limit(value, 100, "Option value"))
            put("label", limit(label, 100, "Option label"))
            description?.let { put("description", limit(it, 100, "Option description")) }
            put("default", default)
            emoji?.let { put("emoji", emojiJson(it)) }
        }
    }

    internal fun build(): List<JsonObject> {
        if (options.size !in 1..25) throw KiwiException("A select menu needs 1 to 25 options")
        return options
    }
}

internal fun selectJson(
    type: Int, id: String, placeholder: String?, min: Int, max: Int, options: List<JsonObject>?,
    channelTypes: List<ChannelType> = emptyList(), required: Boolean? = null,
) = buildJsonObject {
    put("type", type)
    put("custom_id", limit(id, 100, "custom_id"))
    placeholder?.let { put("placeholder", limit(it, 150, "Placeholder")) }
    put("min_values", min)
    put("max_values", max)
    if (options != null) putJsonArray("options") { options.forEach { add(it) } }
    if (channelTypes.isNotEmpty()) putJsonArray("channel_types") { channelTypes.forEach { add(it.code) } }
    required?.let { put("required", it) }
}
