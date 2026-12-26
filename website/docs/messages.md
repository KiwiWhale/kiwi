# Messages, embeds and Markdown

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
