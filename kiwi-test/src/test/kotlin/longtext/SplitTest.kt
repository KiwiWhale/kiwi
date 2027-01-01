package longtext

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.message.splitMessage
import io.github.kiwiwhale.kiwi.test.kiwiTest

@KiwiApplication
class LongBot

@Component
class LongCommands {
    @Command("essay")
    fun essay() = "word ".repeat(900)
}

class SplitTest {
    @Test
    fun cutsAtWordsAndKeepsCodeBlocks() {
        val text = "```kotlin\n" + "val x = 1\n".repeat(500) + "```"
        val pieces = splitMessage(text)
        assertTrue(pieces.size == 3)
        assertTrue(pieces.all { it.length <= 2000 })
        assertTrue(pieces.all { it.startsWith("```kotlin") && it.endsWith("```") })
        assertEquals(500, pieces.sumOf { piece -> piece.lines().count { it == "val x = 1" } })
        assertEquals(splitMessage(text)[0], splitMessage(text + " more")[0])
    }

    @Test
    fun aLongReplyBecomesSeveralMessages() = kiwiTest<LongBot> {
        val response = slash("essay")
        assertEquals(3, response.calls.size)
    }
}
