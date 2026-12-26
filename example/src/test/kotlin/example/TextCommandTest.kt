package example

import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TextCommandTest {
    private val text = mapOf("kiwi.profile" to "text")

    @Test
    fun `answers text commands`() = kiwiTest<ExampleBot>(text, { features() }) {
        assertEquals("pong", say("!ping"))
        assertEquals("tester: hello there", say("!say hello there"))
        assertEquals("pong", say("!ping", user = TestUser(guildId = null))) // DM
        assertNull(say("ping"))
    }
}
