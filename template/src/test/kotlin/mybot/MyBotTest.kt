package mybot

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest

class MyBotTest {
    @Test
    fun `answers ping`() = kiwiTest<MyBot> {
        assertEquals("pong", slash("ping").content)
    }

    @Test
    fun `greets with the server's greeting`() = kiwiTest<MyBot> {
        val admin = TestUser(username = "admin", permissions = setOf(Permission.MANAGE_GUILD))
        slash("greeting", "text" to "Howdy", user = admin)
        assertEquals("Howdy, tester!", slash("hello").content)
    }
}
