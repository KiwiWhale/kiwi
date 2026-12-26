package io.github.kiwiwhale.kiwi.voice

import io.github.kiwiwhale.kiwi.Log
import io.github.kiwiwhale.kiwi.discord.music.LoopMode
import io.github.kiwiwhale.kiwi.discord.music.PlayerEvent
import io.github.kiwiwhale.kiwi.discord.music.TrackQueue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Something to play. [open] is called again to seek or to change the volume. */
class Track(
    val title: String,
    val requestedBy: String? = null,
    val open: (start: Duration, volume: Double) -> AudioSource,
) {
    override fun toString() = title

    companion object {
        fun file(path: Path, title: String = path.fileName.toString(), requestedBy: String? = null) =
            Track(title, requestedBy) { start, volume -> AudioSource.file(path, start, volume) }

        /** The same care as with [AudioSource.url] applies. */
        fun url(address: String, title: String = address, requestedBy: String? = null) =
            Track(title, requestedBy) { start, volume -> AudioSource.url(address, start, volume) }
    }
}

/** Plays a queue of [Track]s in one voice channel. Reached through [VoiceConnection.player]. */
class MusicPlayer internal constructor(
    private val scope: CoroutineScope,
    private val output: (AudioSource) -> Deferred<Unit>,
    private val pauseOutput: () -> Unit,
    private val resumeOutput: () -> Unit,
    private val onIdle: suspend () -> Unit = {},
) {
    private val log = Log("kiwi.voice")
    private val queue = TrackQueue<Track>()
    private val published = MutableSharedFlow<PlayerEvent<Track>>(extraBufferCapacity = 64)
    private val played = AtomicLong()

    private var worker: Job? = null
    private var sound: Deferred<Unit>? = null
    private var restartAt: Duration? = null
    private var skipping = false
    private var idle: Job? = null

    /** Leave the channel after this long with nothing to play. null stays. */
    var idleTimeout: Duration? = null

    val events: Flow<PlayerEvent<Track>> get() = published.asSharedFlow()
    val current: Track? get() = queue.current
    val upcoming: List<Track> get() = queue.upcoming

    var loop: LoopMode
        get() = queue.loop
        set(value) {
            queue.loop = value
        }

    var isPaused: Boolean = false
        private set

    /** How far into the current track playback is. */
    val position: Duration get() = (played.get() / 48).milliseconds

    /** 0.0 to 2.0, where 1.0 is unchanged. A change restarts the track where it was. */
    var volume: Double = 1.0
        @Synchronized set(value) {
            require(value in 0.0..2.0) { "Volume is 0.0 to 2.0" }
            if (field == value) return
            field = value
            restart(position)
        }

    @Synchronized
    fun play(track: Track) {
        queue.add(track)
        start()
    }

    /** Puts [track] in front of the queue. */
    @Synchronized
    fun playNext(track: Track) {
        queue.addNext(track)
        start()
    }

    @Synchronized
    fun skip() {
        skipping = true
        sound?.cancel()
    }

    /** Ends the current track and empties the queue. */
    @Synchronized
    fun stop() {
        queue.clear()
        skip()
        resume()
    }

    @Synchronized
    fun seek(to: Duration) = restart(to.coerceAtLeast(Duration.ZERO))

    fun pause() {
        isPaused = true
        pauseOutput()
    }

    fun resume() {
        isPaused = false
        resumeOutput()
    }

    fun shuffle() = queue.shuffle()

    fun remove(index: Int): Track? = queue.remove(index)

    fun move(from: Int, to: Int): Boolean = queue.move(from, to)

    private fun restart(at: Duration) {
        val playing = sound ?: return
        restartAt = at
        playing.cancel()
    }

    private fun start() {
        idle?.cancel()
        if (worker == null) worker = scope.launch { run() }
    }

    private suspend fun run() {
        var track = synchronized(this) { queue.advance() }
        var at = Duration.ZERO
        var announce = true
        while (track != null) {
            if (announce) published.tryEmit(PlayerEvent.Started(track))
            val failure = playOnce(track, at)
            val again = synchronized(this) { restartAt.also { restartAt = null } }
            if (again != null && !skipping) {
                at = again
                announce = false
                continue
            }
            if (failure != null) {
                log.warn("Could not play ${track.title}: $failure")
                published.tryEmit(PlayerEvent.Failed(track, failure))
            } else {
                published.tryEmit(PlayerEvent.Ended(track))
            }
            at = Duration.ZERO
            announce = true
            track = synchronized(this) {
                val skipped = skipping
                skipping = false
                // A broken track must not be repeated for ever.
                if (failure != null) queue.discard()
                queue.advance(skipped).also { if (it == null) finish() }
            }
        }
    }

    // Returns why it failed, or null.
    private suspend fun playOnce(track: Track, start: Duration): String? = try {
        played.set(start.inWholeMilliseconds * 48)
        val source = counting(track.open(start, volume))
        val playing = synchronized(this) {
            output(source).also {
                sound = it
                // A skip that arrived while the track was opening.
                if (skipping) it.cancel()
            }
        }
        playing.join()
        @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
        if (playing.isCancelled) null else playing.getCompletionExceptionOrNull()?.message
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        e.message ?: e.javaClass.simpleName
    } finally {
        synchronized(this) { sound = null }
    }

    private fun finish() {
        worker = null
        published.tryEmit(PlayerEvent.QueueEnded)
        val after = idleTimeout ?: return
        idle = scope.launch {
            delay(after)
            onIdle()
        }
    }

    private fun counting(source: AudioSource) = object : AudioSource {
        override suspend fun next(): ByteArray? = source.next()?.also { played.addAndGet(opusSamples(it).toLong()) }

        override fun close() = source.close()
    }
}
