package musictest

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertNull
import io.github.kiwiwhale.kiwi.discord.music.LoopMode
import io.github.kiwiwhale.kiwi.discord.music.TrackQueue

class TrackQueueTest {
    private fun queue(vararg tracks: String) = TrackQueue<String>().also { tracks.forEach(it::add) }

    @Test
    fun playsInOrderAndEnds() {
        val queue = queue("a", "b")
        assertEquals("a", queue.advance())
        assertEquals(listOf("b"), queue.upcoming)
        assertEquals("b", queue.advance())
        assertNull(queue.advance())
        assertNull(queue.current)
    }

    @Test
    fun loopsATrackUntilItIsSkipped() {
        val queue = queue("a", "b")
        queue.loop = LoopMode.TRACK
        queue.advance()
        assertEquals("a", queue.advance())
        assertEquals("b", queue.advance(skipped = true))
    }

    @Test
    fun loopsTheWholeQueue() {
        val queue = queue("a", "b")
        queue.loop = LoopMode.QUEUE
        assertEquals(listOf("a", "b", "a", "b"), List(4) { queue.advance() })
    }

    @Test
    fun movesAndRemoves() {
        val queue = queue("a", "b", "c")
        assertEquals(true, queue.move(2, 0))
        assertEquals(false, queue.move(0, 3))
        assertEquals("a", queue.remove(1))
        assertNull(queue.remove(5))
        queue.addNext("d")
        assertEquals(listOf("d", "c", "b"), queue.upcoming)
    }
}
