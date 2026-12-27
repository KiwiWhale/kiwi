package forms

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.discord.annotation.*
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.entity.*
import io.github.kiwiwhale.kiwi.test.KiwiTestBot
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

enum class Level { LOW, VERY_HIGH }

data class Report(
    val title: String,
    @Field("What happened", long = true) val detail: String?,
    @Range(min = 1, max = 10) val count: Int,
    val level: Level = Level.LOW,
    val urgent: Boolean = false,
)

data class Profile(
    @Default("{name}") val nickname: String,
    @Default("AAA") @Placeholder("Say something") val bio: String?,
)

data class Punish(
    val target: User,
    val role: Role?,
    @ChannelTypes(ChannelType.TEXT) val channel: Channel?,
    val proof: Attachment?,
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

    @Command("profile", "Profile")
    suspend fun profile(context: CommandContext) {
        context.form<Profile>("Profile")
    }

    var punish: Punish? = null

    @Command("punish", "Punish")
    suspend fun punish(context: CommandContext) {
        punish = context.form<Punish>("Punish") ?: return
        context.reply("Punished ${punish!!.target.username}")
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
        withTimeout(5000.milliseconds) { while (discord.calls.none { ":modal" in it.body.orEmpty() }) delay(5.milliseconds) }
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
    fun writesAPlaceholderWhereThereIsNone() = bot {
        coroutineScope {
            val run = async { slash("report") }
            val shown = modal()
            assertTrue("Enter title\"" in shown, shown)
            assertTrue("Enter what happened (optional)" in shown, shown)
            submit(id(shown), "title" to "A", "count" to "1")
            run.await()
        }
    }

    @Test
    fun fillsTheInputFromDefault() = bot {
        coroutineScope {
            val run = async { slash("profile", user = TestUser(username = "mina")) }
            val shown = modal()
            listOf("\"value\":\"mina\"", "\"value\":\"AAA\"", "Say something").forEach {
                assertTrue(it in shown, shown)
            }
            submit(id(shown), "nickname" to "mina")
            run.await()
        }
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
    fun picksUsersRolesChannelsAndFiles() = bot {
        coroutineScope {
            val run = async { slash("punish") }
            val shown = modal()
            listOf("\"type\":5", "\"type\":6", "\"type\":8", "\"type\":19", "\"channel_types\":[0]").forEach {
                assertTrue(it in shown, it)
            }
            val answer = submit(
                id(shown),
                "target" to listOf(TestUser(id = "55", username = "bad")),
                "role" to listOf(Role("66", "Muted", 0)),
                "channel" to emptyList<Channel>(),
                "proof" to listOf("shot.png"),
            )
            run.await()
            assertEquals("Punished bad", answer.content)
        }
        val punish = component<Forms>().punish!!
        assertEquals("66", punish.role?.id)
        assertEquals(null, punish.channel)
        assertEquals("shot.png", punish.proof?.filename)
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
