# Panels

A panel is a message kiwi posts once and keeps up to date: a status board, a leaderboard, a ticket desk.

```kotlin
@Component
class Board(private val bot: DiscordBot) {
    @Panel("status", every = "1m")
    fun status() = embed {
        title = "Status"
        field("Servers", "${bot.guildCount}", inline = true)
    }
}

@Component
class BoardCommands(private val panels: Panels) {
    @Ephemeral
    @Command("board", "Put the status panel here")
    suspend fun board(context: CommandContext): String {
        panels.show("status", context.channelId!!)
        return "Done"
    }
}
```

The function returns a String, an Embed or a message, with buttons if you like. It may take a `PanelContext` for the channel and server.

| Call | What it does |
|---|---|
| `panels.show(name, channelId)` | Posts it. One already there is replaced |
| `panels.refresh(name)` | Draws it again now, for example from a button |
| `panels.remove(name, channelId)` | Stops and deletes it |

- Where each panel is gets saved in the [store](store), so it carries on after a restart.
- Discord is only called when the content changed. A timestamp in the embed counts as a change every time.
- `every` is at least `5s`. Leave it out to update only with `refresh`.
- A panel whose message was deleted is forgotten.
