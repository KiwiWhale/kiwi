# Messages and embeds

How to build what the bot says: text, embeds, files, colors and private messages. A handler can simply return a
`String`; use `message { }` when you want more than text.

```kotlin
val card = message {
    content = Markdown.bold("Status")
    embed {
        title = "kiwi"
        description = Markdown.timestamp(Instant.now(), TimestampStyle.RELATIVE)
        color = Colors.KIWI
        field("Servers", "3", inline = true)
    }
    row {
        link("https://github.com/KiwiWhale/kiwi", "Source")
    }
}
```

`Markdown` has `bold`, `italic`, `underline`, `strikethrough`, `spoiler`, `code`, `codeBlock`, `quote`, `heading`,
`list`, `link`, `user`, `role`, `channel`, `timestamp` and `escape`.

**Mentions are off by default.** `@everyone` in user input pings nobody. Use `mentionUsers(id)` or
`mentionRoles(id)` to allow specific pings. Discord's length limits are checked when the message is built.

Outside an interaction, inject `DiscordClient`: `send`, `edit`, `delete`, `react`, `directMessage`, `addRole`,
`removeRole`, `kick`, `ban` and `request`.

## Files

```kotlin
val report = message {
    file("chart.png", png)
    embed { image = "attachment://chart.png" }
}
```

`file` takes bytes, a string or a `Path`. It works in replies, updates and `DiscordClient`. A message can carry
up to 10 files, 25 MiB in total. Editing a message with new files replaces the ones it had. Use `defer()` first
if producing the file is slow.

## Direct messages

```kotlin
@Component
class Private {
    @Ephemeral
    @Command("secret", "Get a secret by direct message")
    suspend fun secret(context: CommandContext): String =
        if (context.dm("The password is kiwi.")) "Check your messages." else "Your direct messages are closed."

    @Ephemeral
    @Command("survey", "Answer a question by direct message")
    suspend fun survey(context: CommandContext): String {
        val answer = context.askDm("What is your favourite fruit?", timeout = 2.minutes)
        return if (answer == null) "No answer." else "You said $answer."
    }

    @Subscribe
    fun read(event: MessageCreate) {
        if (event.message.guildId == null) println(event.message.content)
    }
}
```

| Call | What it does |
|---|---|
| `context.dm(text)` | Sends to the caller, or to `to = user`. `false` when they don't accept it |
| `context.askDm(question)` | Sends and waits for the reply. `null` when closed or out of time |
| `client.awaitDirectMessage(userId)` | Waits for the next message from a user |
| `client.directHistory(userId)` | Reads the newest messages of that conversation |

Reading direct messages needs no privileged intent. `/verify` in the example bot checks a code this way.

## Colors

```kotlin
embed {
    color = Colors.hex("#12343B")   // or 0x12343B, Colors.rgb(18, 52, 59), Colors.KIWI
}
```

## Temporary messages

`deleteAfter` deletes a message later without holding up the handler.

```kotlin
client.send(channelId, message { content = "Added to the queue" }).deleteAfter(6.seconds)
```

Inside a handler nothing else is needed. In your own coroutine, pass the client: `deleteAfter(6.seconds, client)`.
A message that is still waiting when the bot stops stays.

## Voice messages

```kotlin
@Command("hello", "Say hello out loud")
fun hello() = message { voiceMessage(Path.of("sounds/hello.ogg")) }
```

The file has to be Ogg Opus. The waveform is estimated from it, or pass your own. A voice message can't carry
anything else and can't be edited.

## Long texts

A returned text or `Flow` longer than 2000 characters goes on in further messages, cut at a line or word. A code
block that is cut is closed and opened again. `splitMessage(text)` does the same for messages you send yourself.
