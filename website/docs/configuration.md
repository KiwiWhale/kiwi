# Configuration

Values are read from environment variables, then `./kiwi.properties`, then `kiwi.properties` on the classpath.
`game.maxSides` becomes `GAME_MAX_SIDES`.

```kotlin
@Config("game")
data class GameConfig(val maxSides: Int = 100, val admins: List<String> = emptyList())

@Component
class Dice(private val config: GameConfig)
```

Supported types are `String`, `Int`, `Long`, `Double`, `Boolean`, `Duration`, enums, and `List` or `Set` of these.
Lists are comma separated. A missing required value stops startup.

| Discord key | Meaning |
|---|---|
| `discord.token` | Bot token |
| `discord.devGuild` | Register commands to this server only |
| `discord.owners` | Owner ids, comma separated |
| `kiwi.store` | Path of the store file |
| `kiwi.banner` | `false` hides the startup banner |

Everything else is set in the `kiwi<MyBot> { }` block: `intents`, `activity`, `shards`, `registerCommands`,
`autoDeferAfter`, `messages`, `activityType`, `status`, `owners`, `helpCommand`, `invitePermissions`.
