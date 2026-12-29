package example

import example.command.Vote
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertContains
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.discord.interaction.customId
import io.github.kiwiwhale.kiwi.test.kiwiTest

class TypedCommandTest {
    @Test
    fun `reads typed values`() = kiwiTest<ExampleBot>(setup = { features() }) {
        assertContains(slash("timer", "after" to "10m").content!!, "10m")
        assertEquals("5코인을 걸었어요.", slash("bet", "amount" to 5).content)
        assertEquals("반가워요!", slash("greeting").content)
    }

    @Test
    fun `hears a button made from a class`() = kiwiTest<ExampleBot>(setup = { features() }) {
        assertEquals("점심: 찬성", click(customId(Vote("점심", agree = true))).content)
    }
}
