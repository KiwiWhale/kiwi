package example.recipe

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.Profile
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Cooldown
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.store.Store

@Profile("recipes")
@Component
class Daily(private val store: Store) {
    @Command("daily", "Collect your daily coins")
    @Cooldown(86_400)
    fun daily(context: CommandContext): String {
        val coins = store.increment("daily:${context.user.id}", 100)
        return "+100 coins. You have $coins."
    }
}
