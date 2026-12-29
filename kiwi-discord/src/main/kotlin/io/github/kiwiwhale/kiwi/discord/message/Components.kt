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
