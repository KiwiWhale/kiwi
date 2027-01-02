package io.github.kiwiwhale.kiwi.discord.message

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.internal.*
import kotlinx.serialization.json.*
import java.time.Instant

/** Built with [embed] to send, and read from [io.github.kiwiwhale.kiwi.discord.entity.Message.embeds] when received. */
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

    /** On the preview of a link to an audio file. Received only: a bot can't send it. */
    val audio: EmbedAudio?
        get() = json.obj("audio")?.let {
            EmbedAudio(
                it.stringOrNull("url"), it.stringOrNull("proxy_url"), it.stringOrNull("content_type"),
                it.stringOrNull("description"),
            )
        }
    val fields: List<EmbedField>
        get() = json.objects("fields").map { EmbedField(it.string("name"), it.string("value"), it.flag("inline")) }

    override fun equals(other: Any?) = other is Embed && other.json == json

    override fun hashCode() = json.hashCode()

    override fun toString() = "Embed($json)"
}

data class EmbedAudio(
    val url: String? = null, val proxyUrl: String? = null, val contentType: String? = null,
    val description: String? = null,
)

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
                fields.forEach { [name, value, inline] ->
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
