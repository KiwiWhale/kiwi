# Emojis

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
