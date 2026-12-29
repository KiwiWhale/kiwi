package newfeatures

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Cooldown
import io.github.kiwiwhale.kiwi.discord.annotation.ExceptionHandler
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.InteractionContext
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest

@KiwiApplication
class ShopBot

class NotEnoughCoins(val price: Int) : RuntimeException("not enough coins")
class SoldOut : RuntimeException("sold out")

@Component
class ShopCommands {
    @Command("buy", "Buy something")
    fun buy(item: String): String = when (item) {
        "crown" -> throw NotEnoughCoins(500)
        "egg" -> throw SoldOut()
        "number" -> "${item.toInt()}"
        "silent" -> throw IllegalStateException("boom")
        "other" -> throw UnsupportedOperationException("boom")
        else -> "Bought $item"
    }

    @Command("slow", "Fails after deferring")
    suspend fun slow(context: CommandContext) {
        context.defer()
        throw NotEnoughCoins(5)
    }

    @Command("greet", "Say hello")
    fun greet(context: CommandContext) = context.t("greet", "name" to context.user.username)

    @Cooldown(60)
    @Command("daily", "Once a minute")
    fun daily() = "ok"
}

@Component
class ShopErrors {
    @ExceptionHandler
    fun coins(error: NotEnoughCoins, context: InteractionContext) = context.t("coins.short", "price" to error.price)

    @ExceptionHandler
    suspend fun soldOut(error: SoldOut, context: CommandContext) {
        context.reply("Sold out!", ephemeral = true)
    }

    @ExceptionHandler
    fun badInput(error: IllegalArgumentException) = "That is not a number."

    @ExceptionHandler
    fun quiet(error: IllegalStateException) {
    }
}

class ShopTest {
    private val korean = TestUser(id = "7", username = "kim", locale = "ko")

    @Test
    fun `exception handlers answer privately`() = kiwiTest<ShopBot> {
        val poor = slash("buy", "item" to "crown")
        assertEquals("You need 500 coins.", poor.content)
        assertTrue(poor.ephemeral)
        assertEquals("코인이 500개 필요해요.", slash("buy", "item" to "crown", user = korean).content)
        assertEquals("Sold out!", slash("buy", "item" to "egg").content)
        assertEquals("That is not a number.", slash("buy", "item" to "number").content)
        assertEquals("Bought hat", slash("buy", "item" to "hat").content)
    }

    @Test
    fun `falls back to the usual error`() = kiwiTest<ShopBot> {
        assertEquals("Something went wrong.", slash("buy", "item" to "silent").content)
        assertEquals("Something went wrong.", slash("buy", "item" to "other").content)
        assertEquals("문제가 생겼어요.", slash("buy", "item" to "other", user = korean).content)
    }

    @Test
    fun `answers a deferred command`() = kiwiTest<ShopBot> {
        assertEquals("You need 5 coins.", slash("slow").content)
    }

    @Test
    fun `speaks the user's language`() = kiwiTest<ShopBot> {
        assertEquals("Hello, tester!", slash("greet").content)
        assertEquals("kim님, 안녕하세요!", slash("greet", user = korean).content)
        slash("daily", user = korean)
        assertEquals("60초 뒤에 다시 해 주세요.", slash("daily", user = korean).content)
        slash("daily")
        assertEquals("Try again in 60s.", slash("daily").content)
    }
}
