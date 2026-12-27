package example.command

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.Cron
import io.github.kiwiwhale.kiwi.annotation.EventListener
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.ExceptionHandler
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.InteractionContext
import io.github.kiwiwhale.kiwi.event.EventPublisher
import io.github.kiwiwhale.kiwi.store.Store

class NotEnoughCoins(val price: Long) : RuntimeException("not enough coins")

data class Purchase(val userId: String, val price: Long)

@Component
class ShopCommands(private val store: Store, private val events: EventPublisher) {
    @Command("buy", "Buy a hat for 30 coins")
    suspend fun buy(context: CommandContext): String {
        val key = "coins.${context.user.id}"
        if (store.getLong(key) < 30) throw NotEnoughCoins(30)
        store.increment(key, -30)
        events.publish(Purchase(context.user.id, 30))
        return context.t("shop.bought")
    }

    @ExceptionHandler
    fun notEnough(error: NotEnoughCoins, context: InteractionContext) =
        context.t("shop.short", "price" to error.price)
}

@Component
class Statistics(private val store: Store) {
    @EventListener
    fun purchased(purchase: Purchase) {
        store.increment("stats.spent", purchase.price)
    }

    @Cron("0 0 * * MON", zone = "Asia/Seoul")
    fun startNewWeek() = store.remove("stats.spent")
}
