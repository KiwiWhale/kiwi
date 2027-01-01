package io.github.kiwiwhale.kiwi.lavalink.player

import io.github.kiwiwhale.kiwi.discord.music.LoopMode
import io.github.kiwiwhale.kiwi.discord.music.PlayerEvent
import io.github.kiwiwhale.kiwi.discord.music.TrackQueue
import io.github.kiwiwhale.kiwi.lavalink.model.LavalinkTrack
import io.github.kiwiwhale.kiwi.lavalink.model.raw
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** The music of one server. The queue lives here, Lavalink only ever holds the current track. */
class LavalinkPlayer internal constructor(
    val guildId: String,
    private val update: suspend (JsonObject) -> Unit,
) {
    private val queue = TrackQueue<LavalinkTrack>()
    private val published = MutableSharedFlow<PlayerEvent<LavalinkTrack>>(extraBufferCapacity = 64)

    // One change at a time, so a skip and a finished track don't both advance the queue.
    private val changes = Mutex()

    val events: Flow<PlayerEvent<LavalinkTrack>> get() = published.asSharedFlow()
    val current: LavalinkTrack? get() = queue.current
    val upcoming: List<LavalinkTrack> get() = queue.upcoming

    var loop: LoopMode
        get() = queue.loop
        set(value) {
            queue.loop = value
        }

    /** As last reported, a few seconds apart. */
    @Volatile
    var position: Duration = Duration.ZERO
        private set

    @Volatile
    var isPaused: Boolean = false
        private set

    /** 100 is unchanged, 1000 is the most. */
    @Volatile
    var volume: Int = 100
        private set

    /** Anything of yours that belongs with this player, kept over a restart, such as a text channel's id. */
    @Volatile
    var note: String? = null

    /** Puts back what was playing before a restart. */
    internal suspend fun restore(
        tracks: List<LavalinkTrack>, from: Duration, volume: Int, paused: Boolean, loop: LoopMode,
    ) = changes.withLock {
        if (queue.current != null || tracks.isEmpty()) return@withLock
        this.volume = volume
        isPaused = paused
        tracks.forEach(queue::add)
        start(queue.advance(), from)
        queue.loop = loop
    }

    /** Starts [track] if nothing is playing, and queues it otherwise. */
    suspend fun play(track: LavalinkTrack) = changes.withLock {
        queue.add(track)
        if (queue.current == null) start(queue.advance())
    }

    suspend fun playAll(tracks: List<LavalinkTrack>) = changes.withLock {
        tracks.forEach(queue::add)
        if (queue.current == null) start(queue.advance())
    }

    suspend fun skip() = changes.withLock {
        val skipped = queue.current ?: return@withLock
        published.tryEmit(PlayerEvent.Ended(skipped))
        start(queue.advance(skipped = true))
    }

    /** Ends the current track and empties the queue. */
    suspend fun stop() = changes.withLock {
        queue.clear()
        start(null)
    }

    suspend fun pause() = setPaused(true)

    suspend fun resume() = setPaused(false)

    suspend fun seek(to: Duration) {
        update(buildJsonObject { put("position", to.inWholeMilliseconds.coerceAtLeast(0)) })
        position = to
    }

    suspend fun setVolume(value: Int) {
        require(value in 0..1000) { "Volume is 0 to 1000" }
        update(buildJsonObject { put("volume", value) })
        volume = value
    }

    fun shuffle() = queue.shuffle()

    fun remove(index: Int): LavalinkTrack? = queue.remove(index)

    fun move(from: Int, to: Int): Boolean = queue.move(from, to)

    private suspend fun setPaused(value: Boolean) {
        update(buildJsonObject { put("paused", value) })
        isPaused = value
    }

    private suspend fun start(track: LavalinkTrack?, from: Duration = Duration.ZERO) {
        position = from
        update(buildJsonObject {
            putJsonObject("track") {
                if (track == null) put("encoded", JsonNull) else put("encoded", track.encoded)
            }
            if (track != null) {
                put("volume", volume)
                put("paused", isPaused)
                if (from > Duration.ZERO) put("position", from.inWholeMilliseconds)
            }
        })
        if (track == null) published.tryEmit(PlayerEvent.QueueEnded)
        else published.tryEmit(PlayerEvent.Started(track))
    }

    internal fun report(state: JsonObject) {
        position = (state.raw("position")?.toLongOrNull() ?: 0).milliseconds
    }

    /** A track ended or broke on the server's side. */
    internal suspend fun finished(encoded: String, mayStartNext: Boolean, failure: String?) = changes.withLock {
        val track = queue.current
        // Already replaced, by a skip for example.
        if (track == null || track.encoded != encoded || !mayStartNext) return@withLock
        if (failure == null) published.tryEmit(PlayerEvent.Ended(track))
        else {
            published.tryEmit(PlayerEvent.Failed(track, failure))
            queue.discard()
        }
        start(queue.advance())
    }
}
