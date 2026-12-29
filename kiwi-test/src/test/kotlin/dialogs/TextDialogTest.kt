package dialogs

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.shouldBe
import io.github.kiwiwhale.kiwi.discord.annotation.Confirm
import io.github.kiwiwhale.kiwi.discord.annotation.TextCommand
import io.github.kiwiwhale.kiwi.discord.context.TextContext
import io.github.kiwiwhale.kiwi.test.KiwiTestBot
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

var wiped = 0

@KiwiApplication
class DialogBot

@Component
class Chat {
    @TextCommand("pick")
    suspend fun pick(context: TextContext): String = "picked ${context.choose("Which?", "a", "b")}"

    @TextCommand("wipe")
    @Confirm("Really?")
    fun wipe(): String {
        wiped++
        return "wiped"
    }
}

class TextDialogTest {
    // Says [text], presses the button at [index] and waits for the command to end.
    private suspend fun KiwiTestBot.answer(text: String, index: Int) = coroutineScope {
        val run = async { say(text) }
        click(awaitComponents()[index])
        run.await()
    }

    private fun KiwiTestBot.lastMessage() =
        discord.calls.last { it.method == "POST" && it.path == "/channels/300/messages" }.body.orEmpty()

    @Test
    fun `a chat command can ask to choose`() = kiwiTest<DialogBot> {
        answer("!pick", 1)
        lastMessage().contains("picked b") shouldBe true
    }

    @Test
    fun `a chat command waits for Confirm`() = kiwiTest<DialogBot> {
        wiped = 0
        answer("!wipe", 1)
        wiped shouldBe 0
        answer("!wipe", 0)
        wiped shouldBe 1
    }
}
