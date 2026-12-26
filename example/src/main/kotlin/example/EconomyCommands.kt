package example

import io.github.kiwiwhale.kiwi.Component
import io.github.kiwiwhale.kiwi.Store
import io.github.kiwiwhale.kiwi.discord.Command
import io.github.kiwiwhale.kiwi.discord.CommandContext
import io.github.kiwiwhale.kiwi.discord.Cooldown
import io.github.kiwiwhale.kiwi.discord.embed

@Component
class EconomyCommands(private val store: Store) {
    @Cooldown(10)
    @Command("work", "Earn some coins")
    fun work(context: CommandContext): String {
        val total = store.increment("coins.${context.user.id}", 10)
        return "You earned 10 coins and now have $total."
    }

    @Command("balance", "Show your coins")
    fun balance(context: CommandContext) = "You have ${store.getLong("coins.${context.user.id}")} coins."

    @Command("ranking", "The richest users")
    suspend fun ranking(context: CommandContext) {
        val lines = store.keys("coins.")
            .map { it.removePrefix("coins.") to store.getLong(it) }
            .sortedByDescending { it.second }
            .mapIndexed { index, (user, coins) -> "${index + 1}. <@$user> $coins" }
        if (lines.isEmpty()) return context.reply("Nobody has coins yet.")
        context.paginate(lines.chunked(10).map { page ->
            embed {
                title = "Ranking"
                description = page.joinToString("\n")
            }
        })
    }
}
