package example

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertContains
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.store.Store
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class ExampleBotTest {
    private val admin = TestUser(id = "1001", permissions = setOf(Permission.KICK_MEMBERS, Permission.MANAGE_MESSAGES))
    private val target = TestUser(id = "2002", username = "target")

    private fun bot(block: suspend io.github.kiwiwhale.kiwi.test.KiwiTestBot.() -> Unit) =
        kiwiTest<ExampleBot>(setup = { features() }, block = block)

    @Test
    fun `replies to commands`() = bot {
        assertEquals("pong", slash("ping").content)
        assertEquals("Hello, tester!", slash("hello").content)
        assertEquals("Hello, target!", slash("hello", "target" to target).content)
        assertEquals("""\*hi\*""", slash("echo", "text" to "*hi*").content)
    }

    @Test
    fun `applies cooldown`() = bot {
        assertContains(slash("dice").content!!, "You rolled")
        assertContains(slash("dice").content!!, "Try again")
    }

    @Test
    fun `completes and selects`() = bot {
        assertEquals(listOf("kiwi"), autocomplete("fruit", "name", "ki").choices)
        assertEquals(listOf("color"), slash("color").componentIds)
        assertEquals("You chose green.", select("color", "green").content)
    }

    @Test
    fun `opens and receives a modal`() = bot {
        assertEquals("feedback", slash("feedback").modalId)
        val response = submit("feedback", "title" to "Bug", "body" to "")
        assertEquals("Thanks! Received \"Bug\".", response.content)
        assertTrue(response.ephemeral)
    }

    @Test
    fun `saves coins`() = bot {
        assertContains(slash("work").content!!, "now have 10")
        assertEquals("You have 10 coins.", slash("balance").content)
    }

    @Test
    fun `sells in the user's language`() = bot {
        val korean = TestUser(locale = "ko")
        assertEquals("코인이 30개 필요해.", slash("buy", user = korean).content)
        repeat(3) { application.container.get<Store>().increment("coins.100", 10) }
        assertEquals("Enjoy your new hat!", slash("buy").content)
        assertEquals("You have 0 coins.", slash("balance").content)
    }

    @Test
    fun `clears messages after confirming`() = bot {
        val recent = (System.currentTimeMillis() - 1_420_070_400_000) shl 22
        val history = listOf(recent, recent + 1).joinToString(",", "[", "]") { """{"id":"$it","channel_id":"300"}""" }
        discord.stub("GET", "/channels/300/messages", history)
        coroutineScope {
            val run = async { slash("admin clear", "count" to 5, user = admin) }
            click(awaitComponents().first(), user = admin)
            assertEquals("Deleted 2 messages.", run.await().content)
        }
        assertTrue(discord.calls.any { it.path.endsWith("/bulk-delete") })
    }

    @Test
    fun `sends files`() = bot {
        assertEquals(listOf("report.txt"), slash("report").files)
    }

    @Test
    fun `protects moderation`() = bot {
        assertContains(slash("admin kick", "member" to target).content!!, "permission")
        val question = slash("admin kick", "member" to target, user = admin)
        assertEquals(listOf("kick:2002"), question.componentIds)
        val otherAdmin = admin.copy(id = "3003")
        assertContains(click("kick:2002", user = otherAdmin, invoker = admin).content!!, "Only the person")
        assertContains(click("kick:2002", user = target).content!!, "permission")
        assertTrue(discord.calls.none { it.path.endsWith("/members/2002") })
        assertEquals("Done.", click("kick:2002", user = admin).content)
        assertTrue(discord.calls.any { it.method == "DELETE" && it.path.endsWith("/members/2002") })
    }

    @Test
    fun `invite link asks for what buttons need`() = bot {
        val permissions = bot.inviteUrl().substringAfter("permissions=").toLong()
        assertTrue(permissions and Permission.KICK_MEMBERS.bit != 0L)
    }

    @Test
    fun `answers a survey`() = bot {
        assertEquals("survey", slash("survey").modalId)
        val answer = submit("survey", "language" to listOf("kotlin"), "experience" to "new", "again" to true)
        assertEquals("Got it: kotlin, new (will ask again)", answer.content)
    }

    @Test
    fun `verifies with a code from direct messages`() = bot {
        val member = TestUser(id = "3003")
        val private = TestUser(id = "3003", guildId = null)
        coroutineScope {
            val command = async { slash("verify", user = member) }
            val code = Regex("\\d{6}").find(awaitDirectMessage("3003"))!!.value
            say("wrong", private)
            assertContains(awaitDirectMessage("3003", count = 2), "Tries left: 2")
            say(code, private)
            assertEquals("You are verified!", command.await().content)
        }
        assertEquals("true", component<Store>()["verified.200.3003"])
    }
}
