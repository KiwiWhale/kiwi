# Error handling

Throw from a handler and answer in one place, instead of wrapping every command in `try`.

```kotlin
class NotEnoughCoins(val price: Long) : RuntimeException()

@Component
class Shop(private val store: Store) {
    @Command("buy", "Buy a hat")
    fun buy(context: CommandContext): String {
        if (store.getLong("coins.${context.user.id}") < 30) throw NotEnoughCoins(30)
        store.increment("coins.${context.user.id}", -30)
        return "Enjoy your hat!"
    }
}

@Component
class Errors {
    @ExceptionHandler
    fun notEnough(error: NotEnoughCoins) = "You need ${error.price} coins."

    @ExceptionHandler
    fun anything(error: Exception, context: InteractionContext) = "Sorry ${context.user.username}, that failed."
}
```

- The parameters are one exception and, if you want it, the context.
- The most specific exception type wins, wherever the function is.
- A returned `String`, `Embed` or message is sent privately. You can also reply yourself and return nothing.
- If the function neither returns nor replies, the user sees the general error message.

It covers commands, components and modals. Failures in `@Subscribe`, `@Every` and `@Cron` are only logged.
`onError` still sees every failure, which is the place for reporting.
