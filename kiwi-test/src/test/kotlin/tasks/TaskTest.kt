package tasks

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.annotation.Task
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.scheduling.Scheduling
import io.github.kiwiwhale.kiwi.scheduling.Tasks
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

@KiwiApplication
class TaskBot

@Component
class Jobs {
    val ran = mutableListOf<String>()

    @Task("unmute")
    suspend fun unmute(userId: String, times: Int) {
        ran += "$userId x$times"
    }

    @Task
    fun broken() {
        ran += "broken"
        error("boom")
    }
}

class TaskTest {
    private suspend fun until(done: () -> Boolean) = withTimeout(5000.milliseconds) { while (!done()) delay(5.milliseconds) }

    @Test
    fun runsOnceAndIsForgotten() = kiwiTest<TaskBot> {
        val tasks = component<Tasks>()
        tasks.after(20.milliseconds, "unmute", "a|b c", 2)
        until { component<Jobs>().ran.isNotEmpty() }
        until { tasks.scheduled().isEmpty() }
        assertEquals(listOf("a|b c x2").toString(), component<Jobs>().ran.toString())
    }

    @Test
    fun takesAReferenceAndCanBeCancelled() = kiwiTest<TaskBot> {
        val tasks = component<Tasks>()
        val id = tasks.after(3.days, component<Jobs>()::unmute, "1", 1)
        assertEquals("unmute", tasks.scheduled().single().name)
        assertTrue(tasks.cancel(id))
        assertTrue(tasks.scheduled().isEmpty())
        assertTrue(!tasks.cancel(id))
    }

    @Test
    fun checksTheArguments() = kiwiTest<TaskBot> {
        val tasks = component<Tasks>()
        assertFailsWith<KiwiException> { tasks.after(1.days, "unmute", "1") }
        assertFailsWith<KiwiException> { tasks.after(1.days, "unmute", "1", "2") }
        assertFailsWith<KiwiException> { tasks.after(1.days, "nothing") }
    }

    @Test
    fun aFailingTaskIsNotRepeated() = kiwiTest<TaskBot> {
        val tasks = component<Tasks>()
        tasks.after(1.milliseconds, "broken")
        until { tasks.scheduled().isEmpty() }
        assertEquals(listOf("broken").toString(), component<Jobs>().ran.toString())
    }

    @Test
    fun survivesARestart() = runBlocking {
        val store = withContext(Dispatchers.IO) {
            Files.createTempDirectory("kiwi")
        }.resolve("store.properties")
        suspend fun start() = Application(TaskBot::class, Configuration(mapOf("kiwi.store" to store.toString()))).also {
            it.install(Scheduling)
            it.startSuspending()
        }
        val first = start()
        val tasks = first.container.get<Tasks>()
        tasks.at(Instant.now().plusMillis(200), "unmute", "later", 1)
        tasks.after(3.days, "unmute", "much later", 1)
        first.stopSuspending()
        delay(300.milliseconds)

        val second = start()
        until { second.container.get<Jobs>().ran.isNotEmpty() }
        assertEquals(listOf("later x1").toString(), second.container.get<Jobs>().ran.toString())
        assertEquals(1, second.container.get<Tasks>().scheduled().size)
        second.stopSuspending()
    }
}
