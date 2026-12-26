package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import kotlinx.serialization.json.JsonObject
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

private fun limit(value: String, max: Int, what: String): String {
    if (value.length > max) throw KiwiException("$what is longer than $max characters")
    return value
}

class Embed internal constructor(internal val json: JsonObject)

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

    fun button(id: String, label: String, style: ButtonStyle = ButtonStyle.PRIMARY, disabled: Boolean = false) {
        components += buildJsonObject {
            put("type", 2)
            put("style", style.value)
            put("custom_id", limit(id, 100, "custom_id"))
            put("label", limit(label, 80, "Button label"))
            put("disabled", disabled)
        }
    }

    fun link(url: String, label: String) {
        components += buildJsonObject {
            put("type", 2)
            put("style", 5)
            put("url", url)
            put("label", limit(label, 80, "Button label"))
        }
    }
}

@KiwiDsl
class SelectBuilder {
    private val options = ArrayList<JsonObject>()

    fun option(value: String, label: String = value, description: String? = null, default: Boolean = false) {
        options += buildJsonObject {
            put("value", limit(value, 100, "Option value"))
            put("label", limit(label, 100, "Option label"))
            description?.let { put("description", limit(it, 100, "Option description")) }
            put("default", default)
        }
    }

    internal fun build(): List<JsonObject> {
        if (options.size !in 1..25) throw KiwiException("A select menu needs 1 to 25 options")
        return options
    }
}

private fun selectJson(
    type: Int, id: String, placeholder: String?, min: Int, max: Int, options: List<JsonObject>?,
) = buildJsonObject {
    put("type", type)
    put("custom_id", limit(id, 100, "custom_id"))
    placeholder?.let { put("placeholder", limit(it, 150, "Placeholder")) }
    put("min_values", min)
    put("max_values", max)
    if (options != null) putJsonArray("options") { options.forEach { add(it) } }
}

/** A file to send with a message. */
class Upload internal constructor(val name: String, val content: ByteArray, val description: String?)

private const val MAX_FILES = 10
private const val MAX_UPLOAD_BYTES = 25 * 1024 * 1024

class OutgoingMessage internal constructor(
    internal val json: JsonObject,
    val ephemeral: Boolean,
    internal val files: List<Upload> = emptyList(),
)

@KiwiDsl
class MessageBuilder {
    var content: String? = null
    var ephemeral: Boolean = false
    private val embeds = ArrayList<Embed>()
    private val rows = ArrayList<List<JsonObject>>()
    private val mentionUsers = LinkedHashSet<String>()
    private val mentionRoles = LinkedHashSet<String>()
    private val files = ArrayList<Upload>()

    /** Show it inside an embed with `image = "attachment://name"`. */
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

    fun row(block: RowBuilder.() -> Unit) {
        val row = RowBuilder().apply(block).components
        if (row.size !in 1..5) throw KiwiException("A row needs 1 to 5 buttons")
        rows += row
    }

    fun stringSelect(
        id: String, placeholder: String? = null, min: Int = 1, max: Int = 1, block: SelectBuilder.() -> Unit,
    ) {
        rows += listOf(selectJson(3, id, placeholder, min, max, SelectBuilder().apply(block).build()))
    }

    fun userSelect(id: String, placeholder: String? = null, min: Int = 1, max: Int = 1) {
        rows += listOf(selectJson(5, id, placeholder, min, max, null))
    }

    fun roleSelect(id: String, placeholder: String? = null, min: Int = 1, max: Int = 1) {
        rows += listOf(selectJson(6, id, placeholder, min, max, null))
    }

    fun channelSelect(id: String, placeholder: String? = null, min: Int = 1, max: Int = 1) {
        rows += listOf(selectJson(8, id, placeholder, min, max, null))
    }

    /** Nobody is pinged unless listed here. */
    fun mentionUsers(vararg ids: String) {
        mentionUsers.addAll(ids)
    }

    fun mentionRoles(vararg ids: String) {
        mentionRoles.addAll(ids)
    }

    internal fun build(): OutgoingMessage {
        if (embeds.size > 10) throw KiwiException("A message has at most 10 embeds")
        if (rows.size > 5) throw KiwiException("A message has at most 5 component rows")
        if (files.size > MAX_FILES) throw KiwiException("A message has at most $MAX_FILES files")
        if (files.sumOf { it.content.size.toLong() } > MAX_UPLOAD_BYTES) {
            throw KiwiException("Files are larger than 25 MiB in total")
        }
        val json = buildJsonObject {
            put("content", limit(content.orEmpty(), 2000, "Content"))
            putJsonArray("embeds") { embeds.forEach { add(it.json) } }
            putJsonArray("components") {
                rows.forEach { row ->
                    addJsonObject {
                        put("type", 1)
                        put("components", buildJsonArray { row.forEach { add(it) } })
                    }
                }
            }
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
}

fun message(block: MessageBuilder.() -> Unit): OutgoingMessage = MessageBuilder().apply(block).build()

class ModalData internal constructor(internal val json: JsonObject)

@KiwiDsl
class ModalBuilder internal constructor(private val id: String, private val title: String) {
    private val inputs = ArrayList<JsonObject>()

    fun short(
        id: String, label: String, required: Boolean = true, placeholder: String? = null,
        value: String? = null, maxLength: Int? = null,
    ) = input(1, id, label, required, placeholder, value, maxLength)

    fun paragraph(
        id: String, label: String, required: Boolean = true, placeholder: String? = null,
        value: String? = null, maxLength: Int? = null,
    ) = input(2, id, label, required, placeholder, value, maxLength)

    private fun input(
        style: Int, id: String, label: String, required: Boolean, placeholder: String?, value: String?, maxLength: Int?,
    ) {
        inputs += buildJsonObject {
            put("type", 18)
            put("label", limit(label, 45, "Label"))
            putJsonObject("component") {
                put("type", 4)
                put("custom_id", limit(id, 100, "custom_id"))
                put("style", style)
                put("required", required)
                placeholder?.let { put("placeholder", limit(it, 100, "Placeholder")) }
                value?.let { put("value", limit(it, 4000, "Value")) }
                maxLength?.let { put("max_length", it) }
            }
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
