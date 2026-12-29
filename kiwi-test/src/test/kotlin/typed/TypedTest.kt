package typed

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.annotation.*
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.context.settings
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.interaction.customId
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.test.KiwiTestBot
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

enum class Choice3 { YES, NOT_SURE }

@JvmInline
value class Coins(val amount: Int) {
    init {
        require(amount > 0) { "coins must be positive" }
    }
}

@JvmInline
value class Code(val text: String)

data class Vote(val poll: Int, val choice: Choice3, val note: String?, val price: Coins)

data object Refresh

data class Menu(val owner: String)

data class Shop(
    val greeting: String = "Hi",
    val cooldown: Duration = 30.seconds,
    val tags: List<String> = emptyList(),
    val levels: Set<Int> = emptySet(),
    val open: Boolean = false,
)

@KiwiApplication
class TypedBot

@Component
class Typed {
    @Command("remind", "Later")
    fun remind(after: Duration, again: Duration? = null) = "${after.inWholeSeconds} ${again?.inWholeSeconds}"

    @Command("pay", "Pay")
    fun pay(amount: Coins, tip: Coins = Coins(1)) = "${amount.amount}+${tip.amount}"

    @Command("redeem", "Redeem")
    suspend fun redeem(context: CommandContext, code: Code?) = "code ${code?.text}"

    @TextCommand("give")
    fun give(amount: Coins) = "gave ${amount.amount}"

    @Command("vote", "Vote")
    fun vote() = message {
        content = "Vote"
        row { button(Vote(12, Choice3.NOT_SURE, "a:b %0", Coins(5)), "Go") }
    }

    @Button
    fun voted(context: ComponentContext, vote: Vote) = "${vote.poll} ${vote.choice} ${vote.note} ${vote.price.amount}"

    @Button
    fun refresh(data: Refresh) = "fresh"

    @Select
    fun menu(menu: Menu, values: List<String>) = "${menu.owner} $values"

    @Command("color", "Pick")
    suspend fun color(context: CommandContext): String {
        val picked = context.choose<Choice3>("Which?")
        return "picked $picked"
    }

    @GuildOnly
    @RequirePermission(Permission.MANAGE_GUILD)
    @Command("setup", "Settings")
    suspend fun setup(context: CommandContext): String {
        val saved = context.editSettings<Shop>() ?: return "nothing"
        return "saved ${saved.greeting}"
    }

    @Command("show", "Show")
    fun show(context: CommandContext) = context.settings<Shop>().toString()
}

class TypedTest {
    private val admin = TestUser(permissions = setOf(Permission.MANAGE_GUILD))

    private fun bot(block: suspend KiwiTestBot.() -> Unit) = kiwiTest<TypedBot>(block = block)

    private suspend fun KiwiTestBot.modals(count: Int): String {
        withTimeout(5000.milliseconds) {
            while (discord.calls.count { ":modal" in it.body.orEmpty() } < count) delay(5.milliseconds)
        }
        return discord.calls.filter { ":modal" in it.body.orEmpty() }.last().body!!
    }

    private fun id(body: String) = Regex("kiwi:[^\"]*:modal").find(body)!!.value

    @Test
    fun readsDurations() = bot {
        assertEquals("600 null", slash("remind", "after" to "10m").content)
        assertEquals("5400 172800", slash("remind", "after" to "1h 30m", "again" to "2d").content)
        val bad = slash("remind", "after" to "soon")
        assertTrue("after" in bad.content.orEmpty(), bad.content)
        assertTrue(bad.ephemeral)
    }

    @Test
    fun wrapsValueClasses() = bot {
        assertEquals("5+1", slash("pay", "amount" to 5).content)
        assertEquals("5+2", slash("pay", "amount" to 5, "tip" to 2).content)
        assertEquals("code abc", slash("redeem", "code" to "abc").content)
        assertEquals("code null", slash("redeem").content)
        // The class's own check fails, so the bot answers with its usual error.
        val refused = slash("pay", "amount" to -1)
        assertTrue("amount" in refused.content.orEmpty(), refused.content)
        assertTrue(refused.ephemeral)
        assertEquals("gave 3", say("!give 3"))
    }

    @Test
    fun carriesDataInButtons() = bot {
        val data = Vote(12, Choice3.NOT_SURE, "a:b %0", Coins(5))
        assertEquals("kd:Vote:12:NOT_SURE:a%3Ab %250:5", customId(data))
        assertEquals("12 NOT_SURE a:b %0 5", click(customId(data)).content)
        assertEquals("1 YES null 1", click(customId(Vote(1, Choice3.YES, null, Coins(1)))).content)
        assertEquals("fresh", click(customId(Refresh)).content)
        assertEquals("kim [x]", select(customId(Menu("kim")), "x").content)
    }

    @Test
    fun choosesAnEnum() = bot {
        coroutineScope {
            val run = async { slash("color") }
            val [_, second] = awaitComponents()
            click(second)
            run.await()
            withTimeout(5000.milliseconds) {
                while (discord.calls.none { "picked NOT_SURE" in it.body.orEmpty() }) delay(5.milliseconds)
            }
            assertTrue(discord.calls.any { "Not sure" in it.body.orEmpty() })
        }
    }

    @Test
    fun editsSettings() = bot {
        coroutineScope {
            val first = async { slash("setup", user = admin) }
            val shown = modals(1)
            listOf("\"value\":\"Hi\"", "\"value\":\"30s\"", "a, b, c").forEach { assertTrue(it in shown, shown) }
            val answer = submit(
                id(shown), "greeting" to "Yo", "cooldown" to "2m", "tags" to "a, b", "levels" to "1,2", "open" to true,
                user = admin,
            )
            first.await()
            assertEquals("saved Yo", answer.content)
        }
        assertEquals("Shop(greeting=Yo, cooldown=2m, tags=[a, b], levels=[1, 2], open=true)", slash("show").content)
        coroutineScope {
            val again = async { slash("setup", user = admin) }
            val shown = modals(2)
            listOf("\"value\":\"2m\"", "\"value\":\"a, b\"", "\"value\":\"1, 2\"").forEach { assertTrue(it in shown, shown) }
            val answer = submit(id(shown), "greeting" to "Yo", "cooldown" to "x", "tags" to "", "levels" to "", user = admin)
            again.await()
            assertTrue("Cooldown" in answer.content.orEmpty(), answer.content)
        }
        assertEquals("Shop(greeting=Yo, cooldown=2m, tags=[a, b], levels=[1, 2], open=true)", slash("show").content)
    }
}
