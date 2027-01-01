package time

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.Every
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.annotation.Task
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertContains
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Cooldown
import io.github.kiwiwhale.kiwi.discord.annotation.Timeout
import io.github.kiwiwhale.kiwi.scheduling.Tasks
import io.github.kiwiwhale.kiwi.store.Store
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTimeTest
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@KiwiApplication
class TimeBot

@Component
class TimeCommands(private val tasks: Tasks, private val store: Store) {
    @Command("daily")
    @Cooldown(3600)
    fun daily() = "paid"

    @Command("slow")
    @Timeout("30s")
    suspend fun slow(): String = awaitCancellation()

    @Command("remind")
    fun remind(): String {
        tasks.after(3.hours, ::ring)
        return "ok"
    }

    @Task
    fun ring() {
        store.increment("rung")
    }

    @Every("10m")
    fun tick() {
        store.increment("ticks")
    }
}

class TimeTest {
    @Test
    fun timeoutsAndQuestionsFollowTheClock() = kiwiTimeTest<TimeBot> {
        coroutineScope {
            val slow = async { slash("slow") }
            delay(100.milliseconds)
            assertTrue(!slow.isCompleted)
            advance(31.seconds)
            slow.await()
        }
    }

    @Test
    fun timeMovesOnlyWhenAsked() = kiwiTimeTest<TimeBot> {
        val store = component<Store>()
        val user = TestUser()
        assertEquals("paid", slash("daily", user = user).content)
        assertContains(slash("daily", user = user).content.orEmpty(), "3600")
        advance(59.minutes)
        assertContains(slash("daily", user = user).content.orEmpty(), "60")
        advance(1.minutes)
        assertEquals("paid", slash("daily", user = user).content)

        slash("remind")
        advance(2.hours)
        assertEquals(0, store.getInt("rung"))
        advance(1.hours)
        assertEquals(1, store.getInt("rung"))
        assertTrue(store.getInt("ticks") >= 18)
    }
}
