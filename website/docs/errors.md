# Error handling

What the user sees when something fails, and how you find out about it. Throw from any handler and answer in one
place, instead of wrapping every command in `try`.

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

## An error channel

Set a channel and every logged error is copied there: failed commands, events, tasks, schedules and panels.

```properties
discord.errorChannel=123456789012345678
```

- The same error is sent once in ten minutes, five messages a minute at most. The log still has all of them.
- A message carries the error text and the top of the stack trace, which may include what users typed. Use a private channel.
- The bot token is replaced, but other secrets in an exception message are not.
- For your own errors, log them with `Log("name").error(message, cause)`.
