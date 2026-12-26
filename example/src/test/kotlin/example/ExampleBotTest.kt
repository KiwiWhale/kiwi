package example

import io.github.kiwiwhale.kiwi.discord.Permission
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExampleBotTest {
    private val admin = TestUser(id = "1001", permissions = setOf(Permission.KICK_MEMBERS))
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
}
