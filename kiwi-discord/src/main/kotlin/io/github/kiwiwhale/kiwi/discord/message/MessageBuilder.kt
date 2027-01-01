package io.github.kiwiwhale.kiwi.discord.message

import java.util.Base64
import io.github.kiwiwhale.kiwi.KiwiException
import kotlinx.serialization.json.*
import java.nio.file.Path
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

private const val COMPONENTS_V2_FLAG = 1 shl 15

private const val MAX_COMPONENTS = 40

internal const val MAX_TEXT = 4000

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

class MessageBuilder : LayoutBuilder() {
    var content: String? = null
    var ephemeral: Boolean = false
    private val embeds = ArrayList<Embed>()
    private val mentionUsers = LinkedHashSet<String>()
    private val mentionRoles = LinkedHashSet<String>()
    private val files = ArrayList<Upload>()
    private var voice: OggOpus? = null
    private var waveform = ByteArray(0)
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

    /**
     * Makes this a voice message from Ogg Opus audio. It can't carry anything else, and can't be edited.
     * [waveform] is up to 256 loudness values; one is estimated from the audio when left out.
     */
    fun voiceMessage(ogg: ByteArray, waveform: ByteArray? = null) {
        if (voice != null) throw KiwiException("A message holds one voice recording")
        val audio = OggOpus.read(ogg)
        if (waveform != null && waveform.size !in 1..256) throw KiwiException("A waveform has 1 to 256 values")
        voice = audio
        this.waveform = waveform ?: audio.waveform()
        files += Upload("voice-message.ogg", ogg, null).also { it.contentType = "audio/ogg" }
    }

    fun voiceMessage(path: Path) = voiceMessage(path.readBytes())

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
        val recording = voice
        val json = buildJsonObject {
            if (recording != null) {
                put("flags", VOICE_MESSAGE_FLAG)
            } else if (layout) {
                put("flags", COMPONENTS_V2_FLAG)
            } else {
                put("content", limit(content.orEmpty(), 2000, "Content"))
                putJsonArray("embeds") { embeds.forEach { add(it.json) } }
            }
            if (recording == null) putJsonArray("components") { components.forEach { add(it) } }
            poll?.let { put("poll", it) }
            // Left out when there are no files, so editing a message keeps the ones it has.
            if (files.isNotEmpty()) putJsonArray("attachments") {
                files.forEachIndexed { index, file ->
                    addJsonObject {
                        put("id", index)
                        put("filename", file.name)
                        file.description?.let { put("description", it) }
                        if (recording != null) {
                            put("duration_secs", recording.seconds)
                            put("waveform", Base64.getEncoder().encodeToString(waveform))
                        }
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
        if (voice != null && (content != null || embeds.isNotEmpty() || components.isNotEmpty() ||
                poll != null || files.size > 1)
        ) throw KiwiException("A voice message can't carry text, embeds, components, a poll or other files")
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
