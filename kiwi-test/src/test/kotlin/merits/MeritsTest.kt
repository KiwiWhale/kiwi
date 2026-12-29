package merits

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Confirm
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

@KiwiApplication
class MeritsBot

@Component
class DangerousCommands {
    var wiped = 0

    @Command("wipe", "Delete everything")
    @Confirm("Really delete everything?", yes = "Delete")
    fun wipe(): String {
        wiped++
        return "gone"
    }
}

class MeritsTest {
    private fun bot(block: suspend io.github.kiwiwhale.kiwi.test.KiwiTestBot.() -> Unit) =
        kiwiTest<MeritsBot>(block = block)

    @Test
    fun runsOnceTheCallerAgrees() = bot {
        coroutineScope {
            val run = async { slash("wipe") }
            val [yes, _] = awaitComponents()
            assertEquals(0, component<DangerousCommands>().wiped)
            click(yes)
            run.await()
            assertEquals(1, component<DangerousCommands>().wiped)
            assertEquals(true, discord.calls.any { "gone" in it.body.orEmpty() })
        }
    }

    @Test
    fun doesNothingWhenTheCallerSaysNo() = bot {
        coroutineScope {
            val run = async { slash("wipe") }
            val [_, no] = awaitComponents()
            click(no)
            run.await()
            assertEquals(0, component<DangerousCommands>().wiped)
        }
    }

    @Test
    fun unchangedCommandsAreNotRegisteredAgain() = bot {
        fun registrations() = discord.calls.count { it.method == "PUT" && it.path.endsWith("/commands") }
        assertEquals(1, registrations())
        bot.start(emptyList())
        assertEquals(1, registrations())
    }
}
