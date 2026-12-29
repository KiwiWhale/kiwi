package errors

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.test.KiwiTestBot
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.milliseconds

@KiwiApplication
class ErrorBot

@Component
class Broken {
    @Command("fail", "Fail")
    fun fail(): String = error("boom test-token ```")

    @Command("many", "Fail differently")
    fun many(number: Int): String = error("boom $number")
}

class ErrorChannelTest {
    private fun KiwiTestBot.reports() =
        discord.calls.filter { it.method == "POST" && it.path == "/channels/77/messages" }.map { it.body!! }

    private suspend fun until(done: () -> Boolean) = withTimeout(5000.milliseconds) { while (!done()) delay(5.milliseconds) }

    @Test
    fun sendsAnErrorOnceAndHidesTheToken() = kiwiTest<ErrorBot>(mapOf("discord.errorChannel" to "77")) {
        slash("fail")
        slash("fail")
        until { reports().isNotEmpty() }
        delay(100.milliseconds)
        val report = reports().single()
        assertTrue("boom" in report && "IllegalStateException" in report)
        assertTrue("test-token" !in report)
    }

    @Test
    fun stopsAtFiveAMinute() = kiwiTest<ErrorBot>(mapOf("discord.errorChannel" to "77")) {
        repeat(8) { slash("many", "number" to it) }
        until { reports().size == 5 }
        delay(100.milliseconds)
        assertEquals(5, reports().size)
    }

    @Test
    fun saysNothingWithoutAChannel() = kiwiTest<ErrorBot> {
        slash("fail")
        delay(100.milliseconds)
        assertTrue(discord.calls.none { it.path.startsWith("/channels/") })
    }
}
