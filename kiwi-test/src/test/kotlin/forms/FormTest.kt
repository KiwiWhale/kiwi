package forms

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Ephemeral
import io.github.kiwiwhale.kiwi.discord.annotation.Field
import io.github.kiwiwhale.kiwi.discord.annotation.Range
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.test.KiwiTestBot
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

enum class Level { LOW, VERY_HIGH }

data class Report(
    val title: String,
    @Field("What happened", long = true) val detail: String?,
    @Range(min = 1, max = 10) val count: Int,
    val level: Level = Level.LOW,
    val urgent: Boolean = false,
)

@KiwiApplication
class FormBot

@Component
class Forms {
    var last: Report? = null
    var finished = false

    @Command("report", "Report")
    suspend fun report(context: CommandContext) {
        last = context.form<Report>("Report")
        finished = true
        last?.let { context.reply("Got ${it.title}") }
    }

    @Ephemeral
    @Command("edit", "Edit")
    suspend fun edit(context: CommandContext): String {
        val report = context.form("Edit", Report("Old", "why", 3, Level.VERY_HIGH, true))
        return "Saved ${report?.title}"
    }
}

class FormTest {
    private fun bot(block: suspend KiwiTestBot.() -> Unit) = kiwiTest<FormBot>(block = block)

    private suspend fun KiwiTestBot.modal(): String {
        withTimeout(5000) { while (discord.calls.none { ":modal" in it.body.orEmpty() }) delay(5) }
        return discord.calls.first { ":modal" in it.body.orEmpty() }.body!!
    }

    private fun id(body: String) = Regex("kiwi:[^\"]*:modal").find(body)!!.value

    @Test
    fun buildsTheObject() = bot {
        coroutineScope {
            val run = async { slash("report") }
            val shown = modal()
            listOf("Title", "What happened", "Count", "Level", "Very high", "Urgent").forEach {
                assertTrue("\"$it\"" in shown, it)
            }
            val answer = submit(id(shown), "title" to "Spam", "detail" to "", "count" to "4", "level" to "VERY_HIGH", "urgent" to true)
            run.await()
            assertEquals("Got Spam", answer.content)
        }
        assertEquals(Report("Spam", null, 4, Level.VERY_HIGH, true), component<Forms>().last)
    }

    @Test
    fun defaultsFillWhatWasLeftOut() = bot {
        coroutineScope {
            val run = async { slash("report") }
            submit(id(modal()), "title" to "A", "count" to "1")
            run.await()
        }
        assertEquals(Report("A", null, 1), component<Forms>().last)
    }

    @Test
    fun saysWhichFieldIsWrong() = bot {
        coroutineScope {
            val run = async { slash("report") }
            val answer = submit(id(modal()), "title" to "A", "count" to "11")
            run.await()
            assertTrue("Count" in answer.content!!)
            assertTrue(answer.ephemeral)
        }
        assertEquals(null, component<Forms>().last)
        assertTrue(component<Forms>().finished)
    }

    @Test
    fun prefillsAndKeepsTheCommandEphemeral() = bot {
        coroutineScope {
            val run = async { slash("edit") }
            val shown = modal()
            assertTrue("\"value\":\"Old\"" in shown)
            val answer = submit(id(shown), "title" to "New", "count" to "2")
            run.await()
            assertEquals("Saved New", answer.content)
            assertTrue(answer.ephemeral)
        }
    }
}
