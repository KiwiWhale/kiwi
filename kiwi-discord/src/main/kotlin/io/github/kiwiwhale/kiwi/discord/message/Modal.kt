package io.github.kiwiwhale.kiwi.discord.message

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.entity.ChannelType
import kotlinx.serialization.json.*

class ModalData internal constructor(internal val json: JsonObject)

/** Options of a radio or checkbox group. */
@KiwiDsl
class ChoiceGroupBuilder internal constructor() {
    internal val options = ArrayList<JsonObject>()

    fun option(value: String, label: String = value, description: String? = null, default: Boolean = false) {
        options += buildJsonObject {
            put("value", limit(value, 100, "Option value"))
            put("label", limit(label, 100, "Option label"))
            description?.let { put("description", limit(it, 100, "Option description")) }
            put("default", default)
        }
    }
}

/** Up to five fields. Read them by id from the handler's parameters or from [ModalContext]. */
@KiwiDsl
class ModalBuilder internal constructor(private val id: String, private val title: String) {
    private val inputs = ArrayList<JsonObject>()

    fun short(
        id: String, label: String, required: Boolean = true, placeholder: String? = null,
        value: String? = null, maxLength: Int? = null, description: String? = null,
    ) = input(1, id, label, required, placeholder, value, maxLength, description)

    fun paragraph(
        id: String, label: String, required: Boolean = true, placeholder: String? = null,
        value: String? = null, maxLength: Int? = null, description: String? = null,
    ) = input(2, id, label, required, placeholder, value, maxLength, description)

    /** A line of Markdown between fields. */
    fun text(markdown: String) {
        inputs += buildJsonObject {
            put("type", 10)
            put("content", limit(markdown, MAX_TEXT, "Text"))
        }
    }

    fun select(
        id: String, label: String, placeholder: String? = null, min: Int = 1, max: Int = 1, required: Boolean = true,
        description: String? = null, block: SelectBuilder.() -> Unit,
    ) {
        val options = SelectBuilder().apply(block).build()
        field(label, description, selectJson(3, id, placeholder, min, max, options, required = required))
    }

    fun userSelect(
        id: String, label: String, max: Int = 1, required: Boolean = true, description: String? = null,
        placeholder: String? = null,
    ) = field(label, description, selectJson(5, id, placeholder, 1, max, null, required = required))

    fun roleSelect(
        id: String, label: String, max: Int = 1, required: Boolean = true, description: String? = null,
        placeholder: String? = null,
    ) = field(label, description, selectJson(6, id, placeholder, 1, max, null, required = required))

    fun mentionableSelect(
        id: String, label: String, max: Int = 1, required: Boolean = true, description: String? = null,
    ) = field(label, description, selectJson(7, id, null, 1, max, null, required = required))

    fun channelSelect(
        id: String, label: String, max: Int = 1, required: Boolean = true, description: String? = null,
        types: List<ChannelType> = emptyList(), placeholder: String? = null,
    ) = field(label, description, selectJson(8, id, placeholder, 1, max, null, types, required))

    /** A file upload. [types] such as "image" or ".pdf" limit what can be picked. */
    fun files(
        id: String, label: String, max: Int = 1, required: Boolean = true, description: String? = null,
        types: List<String> = emptyList(),
    ) {
        if (max !in 1..10) throw KiwiException("A file upload takes 1 to 10 files")
        field(label, description, buildJsonObject {
            put("type", 19)
            put("custom_id", limit(id, 100, "custom_id"))
            put("max_values", max)
            put("required", required)
            if (types.isNotEmpty()) putJsonArray("file_types") { types.forEach { add(it) } }
        })
    }

    /** Discord's color picker. Read it with `context.color(id)`. */
    fun color(id: String, label: String, default: Color? = null, required: Boolean = true, description: String? = null) =
        field(label, description, buildJsonObject {
            put("type", 28)
            put("custom_id", limit(id, 100, "custom_id"))
            put("required", required)
            default?.let { put("default", it.rgb) }
        })

    /** Pick one of 2 to 10. */
    fun radio(
        id: String, label: String, required: Boolean = true, description: String? = null,
        block: ChoiceGroupBuilder.() -> Unit,
    ) = group(21, 2, id, label, required, description, block)

    /** Tick any of 1 to 10. */
    fun checkboxes(
        id: String, label: String, required: Boolean = true, description: String? = null,
        block: ChoiceGroupBuilder.() -> Unit,
    ) = group(22, 1, id, label, required, description, block)

    fun checkbox(id: String, label: String, checked: Boolean = false, description: String? = null) =
        field(label, description, buildJsonObject {
            put("type", 23)
            put("custom_id", limit(id, 100, "custom_id"))
            put("default", checked)
        })

    private fun group(
        type: Int, least: Int, id: String, label: String, required: Boolean, description: String?,
        block: ChoiceGroupBuilder.() -> Unit,
    ) {
        val options = ChoiceGroupBuilder().apply(block).options
        if (options.size !in least..10) throw KiwiException("'$label' needs $least to 10 options")
        field(label, description, buildJsonObject {
            put("type", type)
            put("custom_id", limit(id, 100, "custom_id"))
            put("required", required)
            put("options", buildJsonArray { options.forEach { add(it) } })
        })
    }

    private fun input(
        style: Int, id: String, label: String, required: Boolean, placeholder: String?, value: String?,
        maxLength: Int?, description: String?,
    ) = field(label, description, buildJsonObject {
        put("type", 4)
        put("custom_id", limit(id, 100, "custom_id"))
        put("style", style)
        put("required", required)
        placeholder?.let { put("placeholder", limit(it, 100, "Placeholder")) }
        value?.let { put("value", limit(it, 4000, "Value")) }
        maxLength?.let { put("max_length", it) }
    })

    private fun field(label: String, description: String?, component: JsonObject) {
        inputs += buildJsonObject {
            put("type", 18)
            put("label", limit(label, 45, "Label"))
            description?.let { put("description", limit(it, 100, "Field description")) }
            put("component", component)
        }
    }

    internal fun build(): ModalData {
        if (inputs.size !in 1..5) throw KiwiException("A modal needs 1 to 5 inputs")
        return ModalData(buildJsonObject {
            put("custom_id", limit(id, 100, "custom_id"))
            put("title", limit(title, 45, "Modal title"))
            putJsonArray("components") { inputs.forEach { add(it) } }
        })
    }
}

fun modal(id: String, title: String, block: ModalBuilder.() -> Unit): ModalData =
    ModalBuilder(id, title).apply(block).build()
