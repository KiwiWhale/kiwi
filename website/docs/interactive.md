# Asking and waiting

Sometimes a command has to ask something before it can go on: "are you sure?", "which one?", "next page". With
coroutines you ask in the middle of the function and the answer is the return value.

## Confirm and pages

```kotlin
@Command("reset", "Reset your data")
suspend fun reset(context: CommandContext) {
    if (!context.confirm("Really reset?")) return
    context.reply("Done.")
}

@Command("rules", "Server rules")
suspend fun rules(context: CommandContext) = context.paginate(listOf(
    embed { title = "1. Be kind" },
    embed { title = "2. No spam" },
))
```

`confirm` shows two buttons and returns `false` if the user cancels or doesn't answer in 30 seconds. `paginate` adds
previous and next buttons and removes them after two minutes. Only the person who ran the command can use them.

## Your own buttons

```kotlin
val click = context.awaitComponent("red", "blue") {
    context.reply {
        content = "Pick a color"
        row {
            button("red", "Red")
            button("blue", "Blue")
        }
    }
}
click?.update { content = "You picked ${click.customId}." }
```

The match is by id, user and channel, so use unique ids if a command can run twice at once.

## Events

```kotlin
val answer = bot.awaitEvent<MessageCreate> { it.message.channelId == channelId }
```

Inject `DiscordBot` for `bot`. Waiting adds no intents, so enable them yourself (`intents += Intent.GUILD_MESSAGES`).
Waits are lost when the bot restarts; use `@Button` for buttons that must keep working.

## Messages, reactions and streams

```kotlin
val answer = bot.awaitMessage(channelId, userId) ?: return "Too slow."
val reaction = bot.awaitReaction(messageId)

bot.events<MessageCreate>().filter { it.message.channelId == channelId }.take(3).collect { }
```

## Pages that open from a public message

`updateOrReply` answers a click on a public message privately, and then turns the pages in place.

```kotlin
@Button("help:{page}")
suspend fun help(context: ComponentContext, page: Int) =
    context.updateOrReply(helpPage(page))   // helpPage returns a message with ephemeral = true
```

## Asking in the chat

```kotlin
@Command("age", "Tell me your age")
suspend fun age(context: CommandContext) {
    val age = context.ask("How old are you?", retry = "A number, please.") { it.toIntOrNull() } ?: return
    context.reply("$age, noted.")
}
```

`ask` waits for this user's next message in the channel, and gives null after a minute. In a server it needs
`Intent.GUILD_MESSAGES` and `Intent.MESSAGE_CONTENT`. The second is privileged: switch it on in the Developer Portal.
