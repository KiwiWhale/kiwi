package io.github.kiwiwhale.kiwi.voice

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.discord.music.LoopMode
import io.github.kiwiwhale.kiwi.discord.music.PlayerEvent
import io.github.kiwiwhale.kiwi.voice.audio.AudioSource
import io.github.kiwiwhale.kiwi.voice.player.MusicPlayer
import io.github.kiwiwhale.kiwi.voice.player.Track
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.toList
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class MusicPlayerTest {
    /** One 20 ms packet each time it is asked. */
    private class Packets(private var left: Int) : AudioSource {
        override suspend fun next(): ByteArray? {
            if (left-- <= 0) return null
            delay(1.milliseconds)
            return byteArrayOf(0xF8.toByte(), 0xFF.toByte(), 0xFE.toByte())
        }
    }

    private val opened = CopyOnWriteArrayList<Triple<String, Duration, Double>>()

    private fun track(name: String, packets: Int = 5) = Track(name) { start, volume ->
        opened += Triple(name, start, volume)
        Packets(packets)
    }

    private fun player(block: suspend (MusicPlayer, Channel<String>) -> Unit) = runBlocking {
        // Stands in for the voice connection: reads the source to its end.
        val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
        val player = MusicPlayer(
            scope = scope,
            // Stands in for the voice connection: reads the source to its end.
            output = { source ->
                scope.async {
                    while (source.next() != null) {
                        // Only reading: the frames are not needed.
                    }
                }
            },
            pauseOutput = {},
            resumeOutput = {},
        )
        val log = Channel<String>(Channel.UNLIMITED)
        val listening = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            player.events.takeWhile { it != PlayerEvent.QueueEnded }.toList().let { }
        }
        val names = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            player.events.collect {
                log.send(
                    when (it) {
                        is PlayerEvent.Started -> "start ${it.track}"
                        is PlayerEvent.Ended -> "end ${it.track}"
                        is PlayerEvent.Failed -> "fail ${it.track}"
                        PlayerEvent.QueueEnded -> "done"
                    },
                )
            }
        }
        try {
            withTimeout(5_000.milliseconds) { block(player, log) }
        } finally {
            listening.cancel()
            names.cancel()
            scope.cancel()
        }
    }

    private suspend fun Channel<String>.take(count: Int) = List(count) { receive() }

    @Test
    fun playsTheQueueInOrder() = player { player, log ->
        player.play(track("a"))
        player.play(track("b"))
        assertEquals(listOf("start a", "end a", "start b", "end b", "done"), log.take(5))
    }

    @Test
    fun skipsEvenALoopingTrack() = player { player, log ->
        player.loop = LoopMode.TRACK
        player.play(track("a", 10_000))
        player.play(track("b"))
        assertEquals("start a", log.receive())
        player.skip()
        assertEquals(listOf("end a", "start b"), log.take(2))
    }

    @Test
    fun aBrokenTrackIsReportedAndNotRepeated() = player { player, log ->
        player.loop = LoopMode.TRACK
        player.play(Track("broken") { _, _ -> error("no such file") })
        assertEquals(listOf("start broken", "fail broken", "done"), log.take(3))
    }

    @Test
    fun seekAndVolumeReopenTheSameTrack() = player { player, log ->
        player.play(track("a", 10_000))
        assertEquals("start a", log.receive())
        while (opened.isEmpty()) delay(1.milliseconds)
        delay(50.milliseconds)
        player.seek(30.seconds)
        while (opened.size < 2) delay(1.milliseconds)
        assertEquals(30.seconds, opened[1].second)
        delay(50.milliseconds)
        player.volume = 0.5
        while (opened.size < 3) delay(1.milliseconds)
        assertEquals(0.5, opened[2].third)
        check(opened[2].second > 30.seconds) { "resumed at ${opened[2].second}" }
        player.stop()
        // No second "start a": it is still the same track.
        assertEquals(listOf("end a", "done"), log.take(2))
    }
}
