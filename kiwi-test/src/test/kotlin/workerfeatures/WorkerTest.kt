package workerfeatures

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertFailsWith
import io.github.kiwiwhale.kiwi.check.assertNull
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.bot.Workers
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest

@KiwiApplication
class MusicBot

@Component
class MusicCommands(private val workers: Workers) {
    @Command("play")
    fun play(context: CommandContext): String {
        if (workers.channelOf(context) == null) return "Join a voice channel first."
        val worker = workers.claim(context) ?: return "Every bot is busy."
        return "Worker ${worker.number}"
    }
}

class WorkerTest {
    private val two = mapOf("discord.workers" to "one, two")
    private val a = TestUser(id = "1")
    private val b = TestUser(id = "2")
    private val c = TestUser(id = "3")

    @Test
    fun `each voice channel gets its own worker`() = kiwiTest<MusicBot>(two) {
        assertEquals("Join a voice channel first.", slash("play", user = a).content)
        joinVoice("500", a)
        joinVoice("501", b)
        joinVoice("502", c)
        assertEquals("Worker 1", slash("play", user = a).content)
        assertEquals("Worker 2", slash("play", user = b).content)
        assertEquals("Worker 1", slash("play", user = a).content)
        assertEquals("Every bot is busy.", slash("play", user = c).content)
        component<Workers>().all[0].release("200")
        assertEquals("Worker 1", slash("play", user = c).content)
    }

    @Test
    fun `a worker is busy in one server and free in another`() = kiwiTest<MusicBot>(two) {
        val workers = component<Workers>()
        val first = workers.claim("200", "500")
        assertEquals(1, first?.number)
        assertEquals(1, workers.claim("201", "900")?.number)
        assertEquals(2, workers.claim("200", "501")?.number)
        assertNull(workers.claim("200", "502"))
    }

    @Test
    fun `without workers the main bot is the only one`() = kiwiTest<MusicBot> {
        val workers = component<Workers>()
        assertEquals(1, workers.all.size)
        assertEquals(1, workers.claim("200", "500")?.number)
        assertNull(workers.claim("200", "501"))
    }

    @Test
    fun `the same token twice stops the start`() {
        assertFailsWith<Exception> { kiwiTest<MusicBot>(mapOf("discord.workers" to "one,one")) {} }
    }
}
