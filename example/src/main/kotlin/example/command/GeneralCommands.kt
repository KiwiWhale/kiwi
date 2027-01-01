package example.command

import example.service.GameConfig
import example.service.Greeter
import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Autocomplete
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Cooldown
import io.github.kiwiwhale.kiwi.discord.annotation.Lock
import io.github.kiwiwhale.kiwi.discord.annotation.Option
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.message.Colors
import io.github.kiwiwhale.kiwi.discord.message.embed
import io.github.kiwiwhale.kiwi.discord.message.message
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.time.Duration.Companion.seconds

@Component
class GeneralCommands(private val greeter: Greeter, private val game: GameConfig) {
    private val fruits = listOf("apple", "banana", "kiwi", "mango", "orange")

    @Command("ping", "Check that the bot is alive")
    fun ping() = "pong"

    @Command("hello", "Greet someone")
    fun hello(context: CommandContext, @Option("Who to greet") target: User?) =
        greeter.greet((target ?: context.user).displayName)

    @Cooldown(3)
    @Command("dice", "Roll a dice")
    fun dice(@Option("Number of sides") sides: Int = 6): String {
        if (sides !in 2..game.maxSides) return "Pick between 2 and ${game.maxSides} sides."
        return "You rolled ${(1..sides).random()}."
    }

    @Command("fruit", "Pick a fruit")
    fun fruit(@Option("Fruit name") name: String) = embed {
        title = "Your fruit"
        description = name
        color = Colors.KIWI
    }

    @Command("guide", "How to use this bot")
    fun guide() = message {
        collapsible {
            item("Games", expanded = true) { text("`/dice` rolls a dice, `/fruit` picks a fruit.") }
            item("Greetings") {
                section("`/hello` greets someone.") {
                    overflow { link("https://kiwiwhale.github.io/kiwi/", "kiwi docs") }
                }
            }
        }
    }

    // Each value after the first edits the reply.
    @Lock
    @Command("countdown", "Count down from three")
    fun countdown(): Flow<String> = flow {
        for (left in 3 downTo 1) {
            emit("$left…")
            delay(1.seconds)
        }
        emit("Go!")
    }

    @Autocomplete("fruit", "name")
    fun suggestFruit(input: String) = fruits.filter { it.startsWith(input, ignoreCase = true) }
}
