# Replies and message style

[Messages and embeds](#messages) · [Emojis](#emojis) · [Translations](#translations) · [Variables in texts](#variables)

## Messages and embeds {#messages}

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

### Files

```kotlin
val report = message {
    file("chart.png", png)
    embed { image = "attachment://chart.png" }
}
```

`file` takes bytes, a string or a `Path`. It works in replies, updates and `DiscordClient`. A message can carry
up to 10 files, 25 MiB in total. Editing a message with new files replaces the ones it had. Use `defer()` first
if producing the file is slow.

### Direct messages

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

### Colors

```kotlin
embed {
    color = Colors.hex("#12343B")   // or 0x12343B, Colors.rgb(18, 52, 59), Colors.KIWI
}
```

### Temporary messages

`deleteAfter` deletes a message later without holding up the handler.

```kotlin
client.send(channelId, message { content = "Added to the queue" }).deleteAfter(6.seconds)
```

Inside a handler nothing else is needed. In your own coroutine, pass the client: `deleteAfter(6.seconds, client)`.
A message that is still waiting when the bot stops stays.

### Voice messages

```kotlin
@Command("hello", "Say hello out loud")
fun hello() = message { voiceMessage(Path.of("sounds/hello.ogg")) }
```

The file has to be Ogg Opus. The waveform is estimated from it, or pass your own. A voice message can't carry
anything else and can't be edited.

### Long texts

A returned text or `Flow` longer than 2000 characters goes on in further messages, cut at a line or word. A code
block that is cut is closed and opened again. `splitMessage(text)` does the same for messages you send yourself.

## Emojis {#emojis}

Put pictures in `src/main/resources/emojis/` and the bot has them as its own emojis, usable in every server
without an emoji slot there. No uploading by hand in the Developer Portal.

```text
src/main/resources/emojis/
  play.png
  pause.png
```

Each file is uploaded at startup under its name (`play`, `pause`), once. Then ask for `Emojis`:

```kotlin
@Component
class Player(private val emojis: Emojis) {
    @Command("player", "Show the player")
    fun player() = message {
        content = "${emojis.of("play")} Ready"
        row {
            button("play", "", emoji = emojis.of("play"))
            button("pause", "Pause", emoji = emojis.of("pause"))
        }
    }
}
```

| Call | Returns |
|---|---|
| `emojis.of("play")` | The text `<:play:id>` for messages, buttons and menus, or null |
| `emojis["play"]` | The `Emoji` with its id, or null |

- Names are 2 to 32 letters, digits or `_`. Files are png, jpg, gif or webp, up to 256 KiB.
- An emoji that already exists is not uploaded again. To change a picture, give the file a new name.
- Emojis the application already had are found too.

## Translations {#translations}

One bot, every language: Korean users see Korean, English users see English, decided by the language of their
Discord app. You write the texts in files and ask for them by key.

```properties title="lang/en.properties"
greet=Hello, {name}!
```

```properties title="lang/ko.properties"
greet={name}님, 안녕하세요!
```

```kotlin
@Command("greet", "Say hello")
fun greet(context: CommandContext) = context.t("greet", "name" to context.user.username)
```

`en-GB` falls back to `en`, then to the default language (`kiwi.language`, `en` if unset). A missing key shows the key
itself and is logged once. Files in `./lang` next to the bot override the packaged ones, so texts can change without
a rebuild. Outside a handler, inject `Translations`.

### Built-in messages

These keys replace what kiwi itself says, per language: `kiwi.error`, `kiwi.cooldown` (`{seconds}`),
`kiwi.missingPermission`, `kiwi.missingBotPermission` (`{permissions}`), `kiwi.guildOnly`, `kiwi.notOwner`,
`kiwi.notInvoker` and `kiwi.unknown`.

Command names and descriptions are translated with `@Localized`, see [Commands](commands.md).

## Variables in texts {#variables}

Write `{coins}` in a text and have the number of the person reading it filled in. Handy for texts that are not
built in code: form hints, lang files, and messages an admin wrote.

```kotlin
@Component
class Economy(private val store: Store) {
    @Variable("coins")
    fun coins(user: User) = store.getInt("coins.${user.id}")
}
```

```kotlin
data class Bet(
    @Default("{coins}") val amount: Int,
    @Placeholder("{name}, {coins}") val memo: String?,
)
```

| Built in | Value |
|---|---|
| `{name}` | the user's name in this server |
| `{username}` | the account name |
| `{id}` | the user's id |
| `{server}` | the server's name |

A `@Variable` function may take a `User` and a `Member?`, and may be `suspend`.

### Where they are filled in

- `@Placeholder`, `@Default` and the title of a form
- texts you fill yourself, and lang files read with `translate`

```kotlin
context.reply(context.fill("{name}: {coins}"))
context.reply(context.translate("wallet"))
```

In a panel there is no user: inject `Variables` and call `variables.fill(text, guildId = guildId)`.

:::caution

Fill only texts that you wrote. A value is inserted once and never filled again, but filling a message that a user typed would let them read your variables.

:::

A form has to open within 3 seconds, so keep these functions quick.

### Speed

Discord gives a form three seconds to open. A `@Variable` or `@Options` function still running after about 1.5 seconds
is left behind: its text stays empty, or its menu counts as having no choices, and a warning names the function. Cache
what takes long to read. Elsewhere, such as in `context.fill`, kiwi waits.
