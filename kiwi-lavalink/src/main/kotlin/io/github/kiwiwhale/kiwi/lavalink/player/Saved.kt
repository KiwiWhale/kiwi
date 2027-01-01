package io.github.kiwiwhale.kiwi.lavalink.player

import io.github.kiwiwhale.kiwi.discord.music.LoopMode
import io.github.kiwiwhale.kiwi.lavalink.model.LavalinkTrack
import io.github.kiwiwhale.kiwi.lavalink.model.raw
import io.github.kiwiwhale.kiwi.lavalink.model.text
import kotlinx.serialization.json.*
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

// A very long queue would make the store file large.
private const val QUEUE_LIMIT = 100

/** What is needed to play on after a restart. */
internal data class Saved(
    val channelId: String,
    val tracks: List<LavalinkTrack>,
    val position: Duration,
    val volume: Int,
    val paused: Boolean,
    val loop: LoopMode,
    val note: String?,
    val savedAt: Long,
) {
    fun encode(): String = buildJsonObject {
        put("channel", channelId)
        put("position", position.inWholeMilliseconds)
        put("volume", volume)
        put("paused", paused)
        put("loop", loop.name)
        note?.let { put("note", it) }
        put("at", savedAt)
        putJsonArray("tracks") {
            tracks.take(QUEUE_LIMIT).forEach { track ->
                addJsonObject {
                    put("encoded", track.encoded)
                    put("title", track.title)
                    put("author", track.author)
                    put("length", track.length.inWholeMilliseconds)
                    put("stream", track.isStream)
                    track.uri?.let { put("uri", it) }
                    track.artworkUrl?.let { put("artwork", it) }
                    put("source", track.source)
                }
            }
        }
    }.toString()

    companion object {
        /** Null for something that can't be read, such as what another version wrote. */
        fun decode(saved: String): Saved? = runCatching {
            val json = Json.parseToJsonElement(saved) as JsonObject
            Saved(
                json.text("channel")!!,
                (json["tracks"] as JsonArray).map { element ->
                    val track = element as JsonObject
                    LavalinkTrack(
                        track.text("encoded")!!, track.text("title").orEmpty(), track.text("author").orEmpty(),
                        track.raw("length")!!.toLong().milliseconds, track.raw("stream") == "true",
                        track.text("uri"), track.text("artwork"), track.text("source").orEmpty(),
                    )
                },
                json.raw("position")!!.toLong().milliseconds,
                json.raw("volume")!!.toInt(),
                json.raw("paused") == "true",
                LoopMode.valueOf(json.text("loop")!!),
                json.text("note"),
                json.raw("at")!!.toLong(),
            )
        }.getOrNull()
    }
}

