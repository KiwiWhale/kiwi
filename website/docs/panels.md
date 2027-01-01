# Panels and live messages

A message that stays in a channel and is **edited** as things change, instead of a new one being posted: a status
board, a leaderboard, a ticket desk, a music player.

- A **panel** is declared with `@Panel`, and kiwi redraws it on a timer.
- A **live message** is one you show yourself with `LiveMessages`, whenever something happens.

## Panels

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

## Live messages

Ask for `LiveMessages` and give each message a key of your choice.

```kotlin
@Component
class NowPlaying(private val live: LiveMessages) {
    suspend fun show(guildId: String, channelId: String, title: String) {
        live.show("player:$guildId", channelId, message { content = "▶ $title" }, repostAfter = 50.minutes)
    }

    suspend fun clear(guildId: String) = live.remove("player:$guildId")
}
```

- The first `show` posts the message; later ones edit it. If someone deleted it, it is posted again.
- Asking for another channel moves it there.
- `repostAfter` posts a new one when the old one is older than that. Discord slows down edits of messages over an
  hour old.
- Where each message is gets saved in the [store](store), so a restart doesn't leave a second one behind.
