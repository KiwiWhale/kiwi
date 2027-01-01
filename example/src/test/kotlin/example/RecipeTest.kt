package example

import example.recipe.WelcomeSettings
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertContains
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.settings.GuildSettings
import io.github.kiwiwhale.kiwi.test.KiwiTestBot
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest
import io.github.kiwiwhale.kiwi.test.kiwiTimeTest
import kotlin.time.Duration.Companion.minutes

class RecipeTest {
    private val recipes = mapOf("kiwi.profile" to "recipes")
    private val admin = TestUser(id = "1001", permissions = Permission.entries.toSet())

    private fun bot(block: suspend KiwiTestBot.() -> Unit) = kiwiTest<ExampleBot>(recipes, block = block)

    @Test
    fun `ranks people by what they write`() = bot {
        say("hello", TestUser(id = "5"))
        say("again", TestUser(id = "5"))
        assertContains(slash("rank", user = TestUser(id = "5")).content.orEmpty(), "10 XP")
        assertContains(slash("leaderboard").content.orEmpty(), "<@5>")
    }

    @Test
    fun `pays once a day`() = kiwiTimeTest<ExampleBot>(recipes) {
        assertContains(slash("daily").content.orEmpty(), "+100")
        assertTrue(!slash("daily").content.orEmpty().startsWith("+100"))
        advance(1440.minutes)
        assertContains(slash("daily").content.orEmpty(), "200")
    }

    @Test
    fun `opens a private ticket`() = bot {
        discord.stub("POST", "/threads", """{"id":"777","type":12,"name":"ticket-tester"}""")
        val reply = click("ticket:open")
        assertContains(reply.content.orEmpty(), "<#777>")
        assertTrue(reply.ephemeral)
        assertTrue(discord.calls.any { it.method == "PUT" && it.path.endsWith("/thread-members/100") })
    }

    @Test
    fun `draws a winner when the time is up`() = kiwiTimeTest<ExampleBot>(recipes) {
        slash("giveaway", "prize" to "a hat", "minutes" to 5, user = admin)
        val id = discord.calls.mapNotNull { it.body }.firstNotNullOf { Regex("giveaway:([0-9a-f]{8})").find(it) }
        click("giveaway:${id.groupValues[1]}", TestUser(id = "42"))
        advance(5.minutes)
        assertContains(discord.calls.last { it.path.endsWith("/messages") }.body!!, "<@42> wins")
    }

    @Test
    fun `only managers set up the welcome`() = bot {
        assertTrue(slash("welcome", "channel" to "300").ephemeral)
        assertEquals("", component<GuildSettings>().get<WelcomeSettings>("200").channelId)
    }

    @Test
    fun `toggles a role`() = bot {
        assertContains(click("role:9").content.orEmpty(), "You now have")
        assertTrue(discord.calls.any { it.method == "PUT" && it.path.endsWith("/roles/9") })
    }
}
