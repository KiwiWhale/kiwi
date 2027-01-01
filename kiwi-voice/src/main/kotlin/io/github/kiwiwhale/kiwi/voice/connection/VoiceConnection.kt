package io.github.kiwiwhale.kiwi.voice.connection

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.voice.Voice
import io.github.kiwiwhale.kiwi.voice.audio.AudioSource
import io.github.kiwiwhale.kiwi.voice.audio.OggOpusWriter
import io.github.kiwiwhale.kiwi.voice.audio.SILENCE
import io.github.kiwiwhale.kiwi.voice.audio.opusSamples
import io.github.kiwiwhale.kiwi.voice.dave.LibDave
import io.github.kiwiwhale.kiwi.voice.player.MusicPlayer
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds

/** The bot's presence in one server's voice channel. */
class VoiceConnection internal constructor(
    val guildId: String,
    channelId: String,
    private val owner: Voice,
    parent: CoroutineScope,
    private val selfId: String,
    private val lib: LibDave,
    val deaf: Boolean,
) {
    private val log = Log("kiwi.voice")
    private val job = SupervisorJob(parent.coroutineContext[Job])
    private val scope = CoroutineScope(parent.coroutineContext + job)
    private val server = MutableStateFlow<VoiceServer?>(null)
    private val link = MutableStateFlow<Link?>(null)
    private val frames = MutableSharedFlow<VoiceFrame>(
        extraBufferCapacity = 1024, onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
    )
    private val turn = Mutex()
    private val waiting = AtomicInteger()
    private val paused = MutableStateFlow(false)
    private val playing = java.util.concurrent.ConcurrentLinkedQueue<Job>()

    /** A queue with loop, shuffle, seek and volume, on top of [enqueue]. */
    val player: MusicPlayer by lazy {
        MusicPlayer(scope, ::enqueue, ::pause, ::resume, onIdle = ::leave)
    }

    internal val connected = CompletableDeferred<Unit>()

    @Volatile
    var channelId: String = channelId
        internal set

    @Volatile
    var isClosed = false
        private set

    /** Set while leaving and joining again, so the "left the channel" notice is ignored. */
    @Volatile
    internal var restarting = false
        private set

    @Volatile
    var isPlaying = false
        private set

    val isPaused: Boolean get() = paused.value

    /** Whether the audio is end-to-end encrypted. It is in every channel except stages. */
    val isEncrypted: Boolean get() = link.value?.encrypted == true

    /** Sources waiting behind the one playing. */
    val queued: Int get() = (waiting.get() - if (isPlaying) 1 else 0).coerceAtLeast(0)

    /** What others say. Empty while joined deaf. */
    val audio: Flow<VoiceFrame> get() = frames.asSharedFlow()

    init {
        scope.launch {
            // A new voice server replaces whatever connection is running.
            server.filterNotNull().collectLatest { connect(it) }
        }
    }

    internal fun serverChanged(next: VoiceServer) {
        server.value = next
    }

    private suspend fun connect(info: VoiceServer) {
        val channel = owner.channelOf(guildId, selfId) ?: channelId
        channelId = channel
        val next = Link(guildId, channel, selfId, info, lib, deaf, { frames.tryEmit(it) }) {
            link.value = it
            restarting = false
            connected.complete(Unit)
        }
        val outcome = try {
            next.run()
        } finally {
            link.compareAndSet(next, null)
        }
        when (outcome) {
            // Cancelled by the next server if this was only a move.
            Outcome.DISCONNECTED -> {
                delay(5000.milliseconds)
                log.info("Disconnected from voice in server $guildId")
                owner.forget(this)
            }
            Outcome.RESTART -> {
                restarting = true
                server.value = null
                owner.rejoin(this)
            }
            Outcome.ENDED, Outcome.FAILED -> {
                connected.completeExceptionally(KiwiException("The voice server ended the connection"))
                owner.leave(guildId)
            }
        }
    }

    /**
     * Plays [source] after whatever was queued before it, and returns at once.
     * The source is closed when it finishes, is skipped or the bot leaves. A failure is logged,
     * and thrown by awaiting the result.
     */
    fun enqueue(source: AudioSource): Deferred<Unit> {
        if (isClosed) {
            source.close()
            throw KiwiException("Not connected to voice")
        }
        waiting.incrementAndGet()
        // Started right away, so sources take their turns in the order they were added.
        val task = scope.async(start = CoroutineStart.UNDISPATCHED) {
            try {
                turn.withLock {
                    isPlaying = true
                    try {
                        transmit(source)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        log.error("Could not play audio", e)
                        throw e
                    } finally {
                        isPlaying = false
                    }
                }
            } finally {
                waiting.decrementAndGet()
                source.close()
            }
        }
        playing.add(task)
        task.invokeOnCompletion { playing.remove(task) }
        return task
    }

    /** Like [enqueue], but returns when the source has finished or was skipped, and throws if it failed. */
    suspend fun play(source: AudioSource) {
        try {
            enqueue(source).await()
        } catch (_: CancellationException) {
            // Skipping is not a failure of the caller.
            currentCoroutineContext().ensureActive()
        }
    }

    /** Ends what is playing and goes on to the next. */
    fun skip() {
        playing.firstOrNull { it.isActive }?.cancel()
    }

    /** Ends what is playing and empties the queue. */
    fun stop() {
        playing.toList().asReversed().forEach { it.cancel() }
        paused.value = false
    }

    fun pause() {
        paused.value = true
    }

    fun resume() {
        paused.value = false
    }

    private suspend fun transmit(source: AudioSource) {
        var due = System.nanoTime()
        var held = 0
        var sent: Link? = null
        try {
            while (true) {
                currentCoroutineContext().ensureActive()
                if (paused.value) {
                    sent?.let { silence(it) }
                    paused.first { !it }
                    due = System.nanoTime()
                }
                val current = link.value ?: link.filterNotNull().first().also { due = System.nanoTime() }
                // Wait for the encryption keys if anyone is there to hear, but not for ever.
                if (!current.ready && current.others && held < 500) {
                    held++
                    delay(20.milliseconds)
                    due = System.nanoTime()
                    continue
                }
                val packet = source.next() ?: break
                current.send(packet)
                sent = current
                due += opusSamples(packet) * 1_000_000_000L / 48_000
                val behind = System.nanoTime() - due
                if (behind > 200_000_000) due += behind else if (behind < 0) delay((-behind / 1_000_000).milliseconds)
            }
        } finally {
            // Tells the listeners the audio ended, so their players don't stretch the last sound.
            sent?.let { withContext(NonCancellable) { silence(it) } }
        }
    }

    private suspend fun silence(target: Link) {
        repeat(5) {
            runCatching { target.send(SILENCE) }.onFailure {
                if (it is CancellationException) {
                    currentCoroutineContext().ensureActive()
                }
            }
            delay(20.milliseconds)
        }
    }

    /**
     * Writes one member's voice into an Ogg Opus file until stopped, keeping pauses. Join with
     * `deaf = false` first, and tell the people in the channel that they are recorded.
     */
    fun record(userId: String, path: Path): Recording {
        if (deaf) throw KiwiException("Join with deaf = false to record")
        path.toAbsolutePath().parent?.let(Files::createDirectories)
        val track = Track(path)
        val task = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                frames.asSharedFlow().filter { it.userId == userId }.collect(track::write)
            } finally {
                track.close()
            }
        }
        return Recording(task)
    }

    /**
     * Records everyone who speaks, each into `<user id>.ogg` in [directory], until stopped. Every file
     * starts at the moment this was called, so they line up when mixed. The same rules as [record] apply.
     */
    fun recordAll(directory: Path): Recording {
        if (deaf) throw KiwiException("Join with deaf = false to record")
        Files.createDirectories(directory)
        val began = System.nanoTime()
        val tracks = HashMap<String, Track>()
        val task = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                frames.asSharedFlow().collect { frame ->
                    tracks.getOrPut(frame.userId) {
                        Track(directory.resolve("${frame.userId}.ogg")).also {
                            // One frame of silence for every 20 ms before their first word.
                            it.pad((System.nanoTime() - began) / 20_000_000)
                        }
                    }.write(frame)
                }
            } finally {
                tracks.values.forEach { it.close() }
            }
        }
        return Recording(task)
    }

    private class Track(path: Path) : AutoCloseable {
        private val writer = OggOpusWriter(BufferedOutputStream(Files.newOutputStream(path)))
        private var expected: Int? = null

        fun pad(frames: Long) = repeat(frames.toInt()) { writer.write(SILENCE) }

        fun write(frame: VoiceFrame) {
            var gap = expected?.let { frame.timestamp - it } ?: 0
            // Longer than an hour means the clock restarted, not that someone was quiet.
            while (gap >= 960 && gap < 48_000 * 3600) {
                writer.write(SILENCE)
                gap -= 960
            }
            writer.write(frame.opus)
            expected = frame.timestamp + opusSamples(frame.opus)
        }

        override fun close() = writer.close()
    }

    suspend fun leave() = owner.leave(guildId)

    internal fun markClosed() {
        isClosed = true
    }

    internal suspend fun shutdown() {
        isClosed = true
        connected.completeExceptionally(KiwiException("Left the voice channel"))
        job.cancelAndJoin()
    }
}
