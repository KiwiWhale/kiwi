package forms

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertFailsWith
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.annotation.*
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.fill
import io.github.kiwiwhale.kiwi.discord.context.forgetForm
import io.github.kiwiwhale.kiwi.discord.entity.*
import io.github.kiwiwhale.kiwi.test.KiwiTestBot
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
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

@Remember
data class Order(
    @Options("fruits") val fruit: String,
    @Default("{coins}") val amount: Int,
    @Placeholder("For {name}") val note: String?,
    val gift: Boolean = false,
)

data class Give(@Placeholder("Who?") val target: User, @Placeholder("How big?") val size: Level)

data class Slow(@Default("{slow}") val name: String)

data class Signup(
    val first: String, val second: String, val third: String, val fourth: String, val fifth: String,
    val sixth: String, val seventh: Int,
)

data class Broken(@Default("{nope}") val name: String)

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

    var order: Order? = null
    var stock = listOf("kiwi", "mango")

    @Variable("coins")
    fun coins(user: User) = if (user.username == "rich") 99 else 5

    @Options("fruits")
    suspend fun fruits() = stock

    @Command("order", "Order")
    suspend fun order(context: CommandContext) {
        order = context.form<Order>("Order of {name}") ?: return
        context.reply(context.fill("{name} has {coins} {nothing}"))
    }

    @Command("give", "Give")
    suspend fun give(context: CommandContext) {
        context.form<Give>("Give")
    }

    @Command("forget", "Forget")
    fun forget(context: CommandContext): String {
        context.forgetForm<Order>()
        return "Forgotten"
    }

    var signup: Signup? = null

    @Command("signup", "Sign up")
    suspend fun signup(context: CommandContext) {
        signup = context.form<Signup>("Sign up") ?: return
        context.reply("Welcome ${signup!!.first}")
    }

    @Variable("slow")
    fun slow(): String {
        Thread.sleep(2500)
        return "late"
    }

    @Command("slow", "Slow")
    suspend fun slowForm(context: CommandContext) {
        context.form<Slow>("Slow")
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

    private suspend fun KiwiTestBot.order(vararg answers: Pair<String, Any>): String = coroutineScope {
        val before = discord.calls.count { ":modal" in it.body.orEmpty() }
        val run = async { slash("order", user = TestUser(username = "rich")) }
        withTimeout(5000.milliseconds) {
            while (discord.calls.count { ":modal" in it.body.orEmpty() } == before) delay(5.milliseconds)
        }
        val shown = discord.calls.last { ":modal" in it.body.orEmpty() }.body!!
        submit(id(shown), *answers)
        run.await()
        shown
    }

    @Test
    fun variablesOptionsAndMemory() = bot {
        val first = order("fruit" to "mango", "amount" to "7", "note" to "soon", "gift" to true)
        listOf("Order of rich", "For rich", "\"value\":\"99\"", "\"value\":\"mango\"").forEach {
            assertTrue(it in first, "$it in $first")
        }
        assertEquals(Order("mango", 7, "soon", true), component<Forms>().order)
        assertTrue(discord.calls.any { "rich has 99 {nothing}" in it.body.orEmpty() })

        val second = order("fruit" to "mango", "amount" to "7")
        listOf("\"value\":\"7\"", "\"value\":\"soon\"").forEach { assertTrue(it in second, "$it in $second") }

        assertEquals("Forgotten", slash("forget", user = TestUser(username = "rich")).content)
        assertTrue("\"value\":\"99\"" in order("fruit" to "kiwi", "amount" to "1"))
    }

    @Test
    fun menusTakeAPlaceholder() = bot {
        coroutineScope {
            val run = async { slash("give") }
            val shown = modal()
            assertTrue("Who?" in shown && "How big?" in shown, shown)
            run.cancel()
        }
    }

    @Test
    fun saysSoWhenThereIsNothingToChoose() = bot {
        component<Forms>().stock = emptyList()
        val answer = slash("order")
        assertTrue("nothing to choose" in answer.content.orEmpty(), answer.content)
    }

    @Test
    fun aLongFormTakesTwoModals() = bot {
        coroutineScope {
            val run = async { slash("signup") }
            val one = modal()
            assertTrue("Sign up (1/2)" in one, one)
            val next = async { awaitComponents() }
            submit(id(one), "first" to "a", "second" to "b", "third" to "c", "fourth" to "d", "fifth" to "e")
            val button = next.await().single()
            val two = click(button)
            val shown = two.calls.first { ":modal" in it.body.orEmpty() }.body!!
            assertTrue("Sign up (2/2)" in shown, shown)
            val answer = submit(Regex("kiwi:[^\"]*:modal").find(shown)!!.value, "sixth" to "f", "seventh" to "7")
            run.await()
            assertTrue("Welcome a" in discord.calls.joinToString { it.body.orEmpty() }, answer.content)
        }
        assertEquals(Signup("a", "b", "c", "d", "e", "f", 7), component<Forms>().signup)
    }

    @Test
    fun aClosedSecondModalCanBeOpenedAgain() = bot {
        coroutineScope {
            val run = async { slash("signup") }
            val one = modal()
            val next = async { awaitComponents() }
            submit(id(one), "first" to "a", "second" to "b", "third" to "c", "fourth" to "d", "fifth" to "e")
            val button = next.await().single()
            click(button)
            // Closed without sending: Discord says nothing. Pressing again gives a new modal.
            val again = click(button)
            val shown = again.calls.first { ":modal" in it.body.orEmpty() }.body!!
            submit(Regex("kiwi:[^\"]*:modal").find(shown)!!.value, "sixth" to "f", "seventh" to "7")
            run.await()
        }
        assertEquals("f", component<Forms>().signup?.sixth)
    }

    @Test
    fun checkFormFindsWhatWouldOnlyFailLater() = bot {
        bot.checkForm<Order>()
        val error = assertFailsWith<KiwiException> { bot.checkForm<Broken>() }
        assertTrue("nope" in error.message.orEmpty())
    }

    @Test
    fun aSlowVariableDoesNotStopTheFormFromOpening() = bot {
        coroutineScope {
            val started = System.currentTimeMillis()
            val run = async { slash("slow") }
            val shown = modal()
            assertTrue(System.currentTimeMillis() - started < 2400)
            assertTrue("late" !in shown, shown)
            run.cancel()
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
