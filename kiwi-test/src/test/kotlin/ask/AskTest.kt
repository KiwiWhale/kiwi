package ask

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.entity.Intent
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest
import io.github.kiwiwhale.kiwi.test.kiwiTimeTest
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

@KiwiApplication
class AskBot

@Component
class AskCommands {
    val answers = mutableListOf<String>()

    @Command("age")
    suspend fun age(context: CommandContext) {
        val age = context.ask("How old?", retry = "A number, please.") { it.toIntOrNull() }
        answers += age.toString()
    }
}

private val intents: Set<Intent> = setOf(Intent.GUILD_MESSAGES, Intent.MESSAGE_CONTENT)

class AskTest {
    @Test
    fun asksUntilTheAnswerFits() = kiwiTest<AskBot>(setup = { this.intents.addAll(ask.intents) }) {
        val user = TestUser()
        coroutineScope {
            launch { slash("age", user = user) }
            delay(200.milliseconds)
            say("ten", user)
            delay(200.milliseconds)
            say("10", user)
        }
        assertEquals("10", component<AskCommands>().answers.single())
    }

    @Test
    fun givesUpAfterTheTimeout() = kiwiTimeTest<AskBot>(setup = { this.intents.addAll(ask.intents) }) {
        coroutineScope {
            launch { slash("age") }
            delay(200.milliseconds)
            advance(2.minutes)
        }
        assertEquals("null", component<AskCommands>().answers.single())
    }
}
