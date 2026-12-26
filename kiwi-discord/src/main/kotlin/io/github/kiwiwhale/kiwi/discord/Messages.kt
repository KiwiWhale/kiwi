package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.nio.file.Path
import java.time.Instant
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

@DslMarker
annotation class KiwiDsl

object Colors {
    const val KIWI = 0x9BD33F
    const val GREEN = 0x57F287
    const val RED = 0xED4245
    const val YELLOW = 0xFEE75C
    const val BLURPLE = 0x5865F2
}

enum class ButtonStyle(internal val value: Int) { PRIMARY(1), SECONDARY(2), SUCCESS(3), DANGER(4) }

private fun emojiJson(text: String) = Emoji.of(text).let { emoji ->
    buildJsonObject {
        put("name", emoji.name)
        emoji.id?.let { put("id", it) }
        if (emoji.animated) put("animated", true)
    }
}

private fun limit(value: String, max: Int, what: String): String {
    if (value.length > max) throw KiwiException("$what is longer than $max characters")
    return value
}

/** Built with [embed] to send, and read from [Message.embeds] when received. */
class Embed internal constructor(internal val json: JsonObject) {
    val title: String? get() = json.stringOrNull("title")
    val description: String? get() = json.stringOrNull("description")
    val url: String? get() = json.stringOrNull("url")
    val color: Int? get() = json.int("color")
    val timestamp: Instant? get() = json.instant("timestamp")
    val image: String? get() = json.obj("image")?.stringOrNull("url")
    val thumbnail: String? get() = json.obj("thumbnail")?.stringOrNull("url")
    val footer: String? get() = json.obj("footer")?.stringOrNull("text")
    val author: String? get() = json.obj("author")?.stringOrNull("name")
    val fields: List<EmbedField>
        get() = json.objects("fields").map { EmbedField(it.string("name"), it.string("value"), it.flag("inline")) }

    override fun equals(other: Any?) = other is Embed && other.json == json

    override fun hashCode() = json.hashCode()

    override fun toString() = "Embed($json)"
}

data class EmbedField(val name: String, val value: String, val inline: Boolean = false)

@KiwiDsl
class EmbedBuilder {
    var title: String? = null
    var description: String? = null
    var url: String? = null
    var color: Int? = null
    var timestamp: Instant? = null
    var image: String? = null
    var thumbnail: String? = null
    var footer: String? = null
    var author: String? = null
    private val fields = ArrayList<Triple<String, String, Boolean>>()

    fun field(name: String, value: String, inline: Boolean = false) {
        fields += Triple(limit(name, 256, "Field name"), limit(value, 1024, "Field value"), inline)
    }

    internal fun build(): Embed {
        if (fields.size > 25) throw KiwiException("An embed has at most 25 fields")
        val total = listOfNotNull(title, description, footer, author).sumOf { it.length } +
            fields.sumOf { it.first.length + it.second.length }
        if (total > 6000) throw KiwiException("Embed text is longer than 6000 characters")
        return Embed(buildJsonObject {
            title?.let { put("title", limit(it, 256, "Title")) }
            description?.let { put("description", limit(it, 4096, "Description")) }
            url?.let { put("url", it) }
            color?.let { put("color", it) }
            timestamp?.let { put("timestamp", it.toString()) }
            image?.let { putJsonObject("image") { put("url", it) } }
            thumbnail?.let { putJsonObject("thumbnail") { put("url", it) } }
            footer?.let { putJsonObject("footer") { put("text", limit(it, 2048, "Footer")) } }
            author?.let { putJsonObject("author") { put("name", limit(it, 256, "Author")) } }
            if (fields.isNotEmpty()) putJsonArray("fields") {
                fields.forEach { (name, value, inline) ->
                    addJsonObject {
                        put("name", name)
                        put("value", value)
                        put("inline", inline)
                    }
                }
            }
        })
    }
}

fun embed(block: EmbedBuilder.() -> Unit): Embed = EmbedBuilder().apply(block).build()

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

private fun selectJson(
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

/** A file to send with a message. */
class Upload internal constructor(val name: String, val content: ByteArray, val description: String?)

private const val MAX_FILES = 10
private const val MAX_UPLOAD_BYTES = 25 * 1024 * 1024

private const val COMPONENTS_V2_FLAG = 1 shl 15
private const val MAX_COMPONENTS = 40
private const val MAX_TEXT = 4000

class OutgoingMessage internal constructor(
    internal val json: JsonObject,
    val ephemeral: Boolean,
    internal val files: List<Upload> = emptyList(),
) {
    // Turning an existing message into a layout message means clearing what layouts don't allow.
    internal val editJson: JsonObject
        get() = if ("flags" !in json) json
        else JsonObject(json + ("content" to JsonNull) + ("embeds" to JsonArray(emptyList())))
}

/**
 * What a message and a container can both hold. [text], [section], [gallery], [separator] and [fileCard] are
 * Components V2: a message using them cannot also have `content` or embeds.
 */
@KiwiDsl
abstract class LayoutBuilder internal constructor() {
    internal val components = ArrayList<JsonObject>()
    internal var layout = false

    fun row(block: RowBuilder.() -> Unit) {
        val row = RowBuilder().apply(block).components
        if (row.size !in 1..5) throw KiwiException("A row needs 1 to 5 buttons")
        addRow(row)
    }

    fun stringSelect(
        id: String, placeholder: String? = null, min: Int = 1, max: Int = 1, block: SelectBuilder.() -> Unit,
    ) = addRow(listOf(selectJson(3, id, placeholder, min, max, SelectBuilder().apply(block).build())))

    fun userSelect(id: String, placeholder: String? = null, min: Int = 1, max: Int = 1) =
        addRow(listOf(selectJson(5, id, placeholder, min, max, null)))

    fun roleSelect(id: String, placeholder: String? = null, min: Int = 1, max: Int = 1) =
        addRow(listOf(selectJson(6, id, placeholder, min, max, null)))

    fun mentionableSelect(id: String, placeholder: String? = null, min: Int = 1, max: Int = 1) =
        addRow(listOf(selectJson(7, id, placeholder, min, max, null)))

    fun channelSelect(
        id: String, placeholder: String? = null, min: Int = 1, max: Int = 1, types: List<ChannelType> = emptyList(),
    ) = addRow(listOf(selectJson(8, id, placeholder, min, max, null, types)))

    /** A block of Markdown. */
    fun text(markdown: String) = addLayout(textJson(markdown))

    /**
     * Up to three texts with something beside them: a [thumbnail] image URL,
     * or one button or link declared in [accessory].
     */
    fun section(vararg texts: String, thumbnail: String? = null, accessory: (RowBuilder.() -> Unit)? = null) {
        if (texts.size !in 1..3) throw KiwiException("A section needs 1 to 3 texts")
        val buttons = accessory?.let { RowBuilder().apply(it).components }.orEmpty()
        if (buttons.size + (if (thumbnail != null) 1 else 0) != 1) {
            throw KiwiException("A section needs a thumbnail or exactly one button")
        }
        addLayout(buildJsonObject {
            put("type", 9)
            putJsonArray("components") { texts.forEach { add(textJson(it)) } }
            put("accessory", buttons.singleOrNull() ?: buildJsonObject {
                put("type", 11)
                putJsonObject("media") { put("url", thumbnail) }
            })
        })
    }

    /** One to ten images. Use `attachment://name` for a file sent with the message. */
    fun gallery(vararg urls: String) {
        if (urls.size !in 1..10) throw KiwiException("A gallery needs 1 to 10 images")
        addLayout(buildJsonObject {
            put("type", 12)
            putJsonArray("items") { urls.forEach { url -> addJsonObject { putJsonObject("media") { put("url", url) } } } }
        })
    }

    fun separator(divider: Boolean = true, large: Boolean = false) = addLayout(buildJsonObject {
        put("type", 14)
        put("divider", divider)
        put("spacing", if (large) 2 else 1)
    })

    /** Shows a file added with `file(...)`. */
    fun fileCard(name: String) = addLayout(buildJsonObject {
        put("type", 13)
        putJsonObject("file") { put("url", "attachment://$name") }
    })

    private fun addRow(children: List<JsonObject>) {
        components += buildJsonObject {
            put("type", 1)
            put("components", buildJsonArray { children.forEach { add(it) } })
        }
    }

    internal fun addLayout(component: JsonObject) {
        layout = true
        components += component
    }

    private fun textJson(markdown: String) = buildJsonObject {
        put("type", 10)
        put("content", limit(markdown, MAX_TEXT, "Text"))
    }
}

class ContainerBuilder internal constructor() : LayoutBuilder()

@KiwiDsl
class PollBuilder internal constructor() {
    internal val answers = ArrayList<JsonObject>()

    fun answer(text: String, emoji: String? = null) {
        answers += buildJsonObject {
            putJsonObject("poll_media") {
                put("text", limit(text, 55, "Poll answer"))
                emoji?.let { put("emoji", emojiJson(it)) }
            }
        }
    }
}

private fun JsonObject.nested(): Sequence<JsonObject> = sequence {
    yield(this@nested)
    (this@nested["components"] as? JsonArray)?.forEach { yieldAll((it as JsonObject).nested()) }
    (this@nested["accessory"] as? JsonObject)?.let { yield(it) }
}

class MessageBuilder : LayoutBuilder() {
    var content: String? = null
    var ephemeral: Boolean = false
    private val embeds = ArrayList<Embed>()
    private val mentionUsers = LinkedHashSet<String>()
    private val mentionRoles = LinkedHashSet<String>()
    private val files = ArrayList<Upload>()
    private var poll: JsonObject? = null

    /** A vote with 1 to 10 answers that closes after [duration]. */
    fun poll(
        question: String, duration: Duration = 24.hours, multiple: Boolean = false, block: PollBuilder.() -> Unit,
    ) {
        val answers = PollBuilder().apply(block).answers
        if (answers.size !in 1..10) throw KiwiException("A poll needs 1 to 10 answers")
        if (duration < 1.hours || duration > 32.days) throw KiwiException("A poll lasts 1 hour to 32 days")
        poll = buildJsonObject {
            putJsonObject("question") { put("text", limit(question, 300, "Poll question")) }
            put("answers", buildJsonArray { answers.forEach { add(it) } })
            put("duration", duration.inWholeHours)
            put("allow_multiselect", multiple)
        }
    }

    /** A bordered box with an optional colored edge. Components V2. */
    fun container(accent: Int? = null, spoiler: Boolean = false, block: ContainerBuilder.() -> Unit) {
        val children = ContainerBuilder().apply(block).components
        if (children.isEmpty()) throw KiwiException("A container needs at least one component")
        addLayout(buildJsonObject {
            put("type", 17)
            accent?.let { put("accent_color", it) }
            put("spoiler", spoiler)
            put("components", buildJsonArray { children.forEach { add(it) } })
        })
    }

    /** Show it inside an embed or gallery with `attachment://name`. */
    fun file(name: String, content: ByteArray, description: String? = null) {
        if (name.isBlank() || name.any { it == '"' || it == '/' || it == '\\' || it.isISOControl() }) {
            throw KiwiException("'$name' is not a usable file name")
        }
        files += Upload(name, content, description?.let { limit(it, 1024, "File description") })
    }

    fun file(name: String, text: String, description: String? = null) = file(name, text.toByteArray(), description)

    fun file(path: Path, description: String? = null) = file(path.name, path.readBytes(), description)

    fun embed(block: EmbedBuilder.() -> Unit) {
        embeds += EmbedBuilder().apply(block).build()
    }

    fun embed(embed: Embed) {
        embeds += embed
    }

    /** Nobody is pinged unless listed here. */
    fun mentionUsers(vararg ids: String) {
        mentionUsers.addAll(ids)
    }

    fun mentionRoles(vararg ids: String) {
        mentionRoles.addAll(ids)
    }

    internal fun build(): OutgoingMessage {
        validate()
        val json = buildJsonObject {
            if (layout) {
                put("flags", COMPONENTS_V2_FLAG)
            } else {
                put("content", limit(content.orEmpty(), 2000, "Content"))
                putJsonArray("embeds") { embeds.forEach { add(it.json) } }
            }
            putJsonArray("components") { components.forEach { add(it) } }
            poll?.let { put("poll", it) }
            // Left out when there are no files, so editing a message keeps the ones it has.
            if (files.isNotEmpty()) putJsonArray("attachments") {
                files.forEachIndexed { index, file ->
                    addJsonObject {
                        put("id", index)
                        put("filename", file.name)
                        file.description?.let { put("description", it) }
                    }
                }
            }
            putJsonObject("allowed_mentions") {
                putJsonArray("parse") {}
                putJsonArray("users") { mentionUsers.forEach { add(it) } }
                putJsonArray("roles") { mentionRoles.forEach { add(it) } }
            }
        }
        return OutgoingMessage(json, ephemeral, files.toList())
    }

    private fun validate() {
        if (embeds.size > 10) throw KiwiException("A message has at most 10 embeds")
        if (layout) {
            if (content != null || embeds.isNotEmpty() || poll != null) {
                throw KiwiException("A message with layout components can't have content, embeds or a poll. Use text() instead.")
            }
            val all = components.flatMap { it.nested().toList() }
            if (all.size > MAX_COMPONENTS) throw KiwiException("A message has at most $MAX_COMPONENTS components")
            val length = all.filter { "content" in it }.sumOf { (it["content"] as JsonPrimitive).content.length }
            if (length > MAX_TEXT) throw KiwiException("Text is longer than $MAX_TEXT characters in total")
        } else if (components.size > 5) {
            throw KiwiException("A message has at most 5 component rows")
        }
        if (files.size > MAX_FILES) throw KiwiException("A message has at most $MAX_FILES files")
        if (files.sumOf { it.content.size.toLong() } > MAX_UPLOAD_BYTES) {
            throw KiwiException("Files are larger than 25 MiB in total")
        }
    }
}

fun message(block: MessageBuilder.() -> Unit): OutgoingMessage = MessageBuilder().apply(block).build()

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

    fun userSelect(id: String, label: String, max: Int = 1, required: Boolean = true, description: String? = null) =
        field(label, description, selectJson(5, id, null, 1, max, null, required = required))

    fun roleSelect(id: String, label: String, max: Int = 1, required: Boolean = true, description: String? = null) =
        field(label, description, selectJson(6, id, null, 1, max, null, required = required))

    fun mentionableSelect(
        id: String, label: String, max: Int = 1, required: Boolean = true, description: String? = null,
    ) = field(label, description, selectJson(7, id, null, 1, max, null, required = required))

    fun channelSelect(
        id: String, label: String, max: Int = 1, required: Boolean = true, description: String? = null,
        types: List<ChannelType> = emptyList(),
    ) = field(label, description, selectJson(8, id, null, 1, max, null, types, required))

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
