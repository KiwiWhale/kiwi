# Worker bots

A bot account can be in only one voice channel per server. Worker bots lift that limit, so several channels can
have music at once: one jar, several bot accounts. The main bot takes the commands, and each worker joins one voice
channel. Code, settings and the database are shared.

## Setup

1. In the [Developer Portal](https://discord.com/developers/applications), create one application per worker and copy
   its token.
2. List the tokens, separated by commas.

```properties
discord.token=MAIN_BOT_TOKEN
discord.workers=WORKER_1_TOKEN,WORKER_2_TOKEN
```

The environment variable is `DISCORD_WORKERS`. Keep these tokens out of git.

3. Start the bot. It prints one invite link per bot. Open each one and add the bot to your server.

## Using workers

Inject `Workers` next to `Voice`.

```kotlin
@Component
class Music(private val voice: Voice, private val workers: Workers) {
    @GuildOnly
    @Command("play", "Play the intro")
    suspend fun play(context: CommandContext): String {
        if (workers.channelOf(context) == null) return "Join a voice channel first."
        val worker = workers.claim(context) ?: return "Every music bot is busy."
        val connection = voice.of(worker).join(context) ?: return "Join a voice channel first."
        connection.enqueue(AudioSource.file(Path.of("sounds/intro.ogg")))
        return "${worker.name} is playing."
    }

    @GuildOnly
    @Command("leave", "Send the bot in your channel away")
    suspend fun leave(context: CommandContext): String {
        val worker = workers.find(context) ?: return "No music bot is in your channel."
        voice.of(worker).leave(context.guildId!!)
        return "Left."
    }
}
```

| Call | What it does |
|---|---|
| `workers.claim(context)` | The worker already in your channel, else a free one. `null` if you aren't in a channel or all are busy |
| `workers.find(context)` | The worker in your channel, or `null` |
| `workers.all` | Every worker, with `name`, `number` and `channelIn(guildId)` |
| `voice.of(worker)` | `join`, `leave` and `connection` for that worker |
| `worker.release(guildId)` | Frees a claimed worker that never joined. `kiwi-voice` does this when it leaves or is disconnected |

Without `discord.workers`, the main bot is the only worker, so the same code works with a single bot.

## Testing

`joinVoice` puts a test user in a channel, so `workers.claim(context)` works inside a command. There is no voice
gateway in the test kit, so don't call `join` there.

```kotlin
@Test
fun `each channel gets its own worker`() = kiwiTest<MyBot>(mapOf("discord.workers" to "one,two")) {
    joinVoice("500", TestUser(id = "1"))
    val workers = component<Workers>()

    assertEquals(1, workers.claim("200", "500")?.number)
    assertEquals(2, workers.claim("200", "501")?.number)
}
```

## Limits

- Workers do not have their own commands, messages or events.
- Claims live in memory and are forgotten on restart.
- All workers run in the same process as the main bot.
