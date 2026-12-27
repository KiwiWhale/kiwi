package io.github.kiwiwhale.kiwi.lavalink.model

import io.github.kiwiwhale.kiwi.lavalink.Lavalink
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** A song Lavalink found. [encoded] is what it needs to play it. */
data class LavalinkTrack(
    val encoded: String,
    val title: String,
    val author: String,
    /** Meaningless for a stream. */
    val length: Duration,
    val isStream: Boolean,
    val uri: String?,
    val artworkUrl: String?,
    val source: String,
) {
    override fun toString() = title
}

sealed interface LoadResult {
    data class Single(val track: LavalinkTrack) : LoadResult
    data class Playlist(val name: String, val tracks: List<LavalinkTrack>) : LoadResult
    data class Search(val tracks: List<LavalinkTrack>) : LoadResult
    data object Empty : LoadResult
    data class Failed(val message: String) : LoadResult

    /** The track of a link, or the first match of a search. */
    val first: LavalinkTrack?
        get() = when (this) {
            is Single -> track
            is Playlist -> tracks.firstOrNull()
            is Search -> tracks.firstOrNull()
            Empty, is Failed -> null
        }
}

internal fun JsonObject.text(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

internal fun JsonObject.raw(key: String): String? = (this[key] as? JsonPrimitive)?.content

internal fun JsonObject.child(key: String): JsonObject? = this[key] as? JsonObject

private fun tracks(json: Any?): List<LavalinkTrack> =
    (json as? JsonArray)?.filterIsInstance<JsonObject>()?.map(::parseTrack).orEmpty()

internal fun parseTrack(json: JsonObject): LavalinkTrack {
    val info = json.child("info") ?: JsonObject(emptyMap())
    return LavalinkTrack(
        encoded = json.text("encoded").orEmpty(),
        title = info.text("title").orEmpty(),
        author = info.text("author").orEmpty(),
        length = (info.raw("length")?.toLongOrNull() ?: 0).milliseconds,
        isStream = info.raw("isStream") == "true",
        uri = info.text("uri"),
        artworkUrl = info.text("artworkUrl"),
        source = info.text("sourceName").orEmpty(),
    )
}

internal fun parseLoadResult(json: JsonObject): LoadResult {
    val data = json["data"]
    return when (json.text("loadType")) {
        "track" -> LoadResult.Single(parseTrack(data as JsonObject))
        "playlist" -> {
            val playlist = data as JsonObject
            LoadResult.Playlist(playlist.child("info")?.text("name").orEmpty(), tracks(playlist["tracks"]))
        }
        "search" -> LoadResult.Search(tracks(data))
        "error" -> LoadResult.Failed((data as? JsonObject)?.text("message") ?: "Lavalink could not load it")
        else -> LoadResult.Empty
    }
}
