# Configuration

Where the token and your own options come from. Nothing is hard coded: put values in a file or in environment
variables and ask for them as a data class.

Values are read from environment variables, then `./.env`, then `./kiwi.properties`, then `kiwi.properties` on the
classpath. Keep tokens in `.env` and everything else in `kiwi.properties`:

```bash title=".env"
DISCORD_TOKEN=YOUR_TOKEN
DISCORD_DEV_GUILD=YOUR_SERVER_ID
```

In `.env` a key is written like an environment variable: `discord.devGuild` is `DISCORD_DEV_GUILD`. Never commit it.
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
| `discord.workers` | Tokens of [worker bots](voice.md#workers), comma separated |
| `discord.leaveWhenAlone`, `discord.aloneAfter` | Leave a voice channel once only bots are left, and after how long |
| `discord.prefix` | What text commands start with, `!` by default |
| `discord.shards`, `discord.shardIds` | [Split shards](scaling) over processes |
| `kiwi.store` | Path of the store file, or `database` |
| `kiwi.metrics.port`, `kiwi.metrics.host` | Serve [`/health` and `/metrics`](scaling#health-and-metrics) |
| `kiwi.banner` | `false` hides the startup banner |

Everything else is set in the `kiwi<MyBot> { }` block: `intents`, `activity`, `shards`, `registerCommands`,
`autoDeferAfter`, `messages`, `activityType`, `status`, `owners`, `helpCommand`, `invitePermissions`.

## Profiles

Set `kiwi.profile=dev` (or `KIWI_PROFILE=dev`) and `kiwi-dev.properties` is read on top of `kiwi.properties`.
Keep these files out of git, because they usually hold a token.

```kotlin
@Component
@Profile("dev")
class DebugCommands

@Component
@Profile("!dev")
class Tracking
```

Several profiles are comma separated. `@Profile` also works on `@Bean` functions.
