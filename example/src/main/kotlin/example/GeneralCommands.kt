package example

import io.github.kiwiwhale.kiwi.Component
import io.github.kiwiwhale.kiwi.discord.Autocomplete
import io.github.kiwiwhale.kiwi.discord.Colors
import io.github.kiwiwhale.kiwi.discord.Command
import io.github.kiwiwhale.kiwi.discord.CommandContext
import io.github.kiwiwhale.kiwi.discord.Cooldown
import io.github.kiwiwhale.kiwi.discord.Option
import io.github.kiwiwhale.kiwi.discord.User
import io.github.kiwiwhale.kiwi.discord.embed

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

    @Autocomplete("fruit", "name")
    fun suggestFruit(input: String) = fruits.filter { it.startsWith(input, ignoreCase = true) }
}
