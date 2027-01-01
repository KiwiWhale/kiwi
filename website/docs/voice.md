# Voice and music

[Voice](#voice) · [Music players](#music) · [Worker bots](#workers)

## Voice {#voice}

Join voice channels, play audio and record, with the bot sending the sound itself. To stream from YouTube and other
sites, [Lavalink](voice.md#music) is usually easier. Discord voice is end-to-end encrypted, and kiwi uses Discord's own
[libdave](https://github.com/discord/libdave) for that.

To play in several channels of one server at once, see [worker bots](voice.md#workers).

### Setup

1. **Java 22 or newer.** Set `kotlin { jvmToolchain(25) }` and add the module.

```kotlin
dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-voice:3.3.0")
}

application {
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}
```

2. **libdave 1.3.0.** Download the file for your system from the
[releases](https://github.com/discord/libdave/releases) and put it in `lib/`. For a Mac with Apple silicon:

```bash
mkdir -p lib /tmp/libdave
curl -L -o /tmp/libdave/libdave.zip https://github.com/discord/libdave/releases/download/v1.3.0%2Fcpp/libdave-macOS-ARM64-boringssl.zip
unzip -o /tmp/libdave/libdave.zip -d /tmp/libdave
cp /tmp/libdave/lib/libdave.dylib lib/
```

Other names are `macOS-X64`, `Linux-X64` and `Windows-X64`. To keep it elsewhere, set `kiwi.voice.libdave` to the
file.

3. **ffmpeg**, for anything that isn't already Ogg Opus: `brew install ffmpeg`.

### Playing

Inject `Voice` into a component.

```kotlin
@Component
class Music(private val voice: Voice) {
    @GuildOnly
    @Command("play", "Play the intro")
    suspend fun play(context: CommandContext): String {
        val connection = voice.join(context) ?: return "Join a voice channel first."
        connection.enqueue(AudioSource.file(Path.of("sounds/intro.ogg")))
        return "Playing."
    }

    @GuildOnly
    @Command("leave", "Leave the channel")
    suspend fun leave(context: CommandContext): String {
        voice.leave(context.guildId!!)
        return "Left."
    }
}
```

| Source | What it plays |
|---|---|
| `AudioSource.file(path)` | a file; Ogg Opus is sent as it is, the rest goes through ffmpeg |
| `AudioSource.url(address)` | an `http` or `https` stream, through ffmpeg |
| `AudioSource.ogg(stream)` | an Ogg Opus stream |
| `AudioSource.tone(length = 1.seconds)` | a test tone |
| your own `AudioSource` | 20 ms Opus packets from `next()` |

Don't build a path or an address from what a user typed without checking it. A path could reach any file, and an
address is opened by your machine, including things only it can reach.

| On the connection | |
|---|---|
| `enqueue(source)` | add to the queue and return |
| `play(source)` | add and wait until it finished or was skipped |
| `skip()` `stop()` | end this one, or everything |
| `pause()` `resume()` | hold and go on |
| `isPlaying` `isPaused` `queued` `isEncrypted` | state |

### Listening and recording

Join with `deaf = false`. Then `audio` is a flow of Opus frames with the speaker's id, and `record` writes one
member into an Ogg file.

```kotlin
@Component
class Recorder(private val voice: Voice) {
    @GuildOnly
    @Ephemeral
    @Command("record", "Record your own voice for 10 seconds")
    suspend fun record(context: CommandContext) {
        val connection = voice.join(context, deaf = false) ?: return context.reply("Join a voice channel first.")
        context.defer()
        val file = Files.createTempFile("record", ".ogg")
        val recording = connection.record(context.user.id, file)
        delay(10.seconds)
        recording.stop()
        context.reply(message { file("recording.ogg", Files.readAllBytes(file)) })
        Files.delete(file)
    }
}
```

Tell people before you record them and get their agreement.

### When the bot is left alone

```properties
discord.leaveWhenAlone=true
discord.aloneAfter=30s
```

Once only bots are in the channel for that long, the bot leaves. To do something else instead, subscribe:

```kotlin
@Subscribe
suspend fun alone(event: VoiceEmpty) {
    player(event.guildId).pause()
}
```

`recordAll(directory)` records everyone who speaks, one `<user id>.ogg` each, all starting at the same moment.

## Music players {#music}

A queue with skip, pause, seek, volume and loop, ready to use. Two players do the same job in different ways; use
one of them in a server.

### Built-in player

```kotlin
val connection = voice.join(context) ?: return "Join a voice channel first."
val player = connection.player
player.idleTimeout = 5.minutes
player.play(Track.file(Path.of("sounds/song.mp3"), requestedBy = context.user.id))
player.volume = 0.5
player.loop = LoopMode.QUEUE
```

`playNext` puts a track at the front. A new volume restarts the track where it was. Don't pass a user's text to
`Track.url`: the bot's machine would open whatever it names.

### Lavalink

```kotlin
dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-lavalink:3.3.0")
}
```

```properties
kiwi.lavalink.url=http://localhost:2333
kiwi.lavalink.password=YOUR_PASSWORD
```

`Lavalink` can be injected once a password is set.

```kotlin
val player = lavalink.join(context) ?: return "Join a voice channel first."
val track = lavalink.load("ytsearch:lofi").first ?: return "Nothing found."
player.play(track)
```

YouTube needs the source plugin on the server.

### Events

```kotlin
player.events.collect { event ->
    if (event is PlayerEvent.Started) client.send(channelId, "Now playing ${event.track}")
}
```

Collecting never ends by itself, so launch it in its own coroutine.

### Playing on after a restart

With Lavalink, the queue and the position can survive a restart or an update of the bot.

```properties
kiwi.lavalink.restore=true
```

kiwi saves what is playing every ten seconds and when the bot stops. After the start it joins again and goes on,
if that was less than 30 minutes ago and people are still in the channel. At most 100 waiting tracks are kept.

```kotlin
// Before the music starts again: listen to the player here.
@EventListener
fun restored(event: PlayerRestored) {
    watch(event.player, textChannel = event.player.note)
}
```

`player.note` is a text of your own that is saved with the queue, such as the id of the channel to report to.
Leaving with `lavalink.leave` forgets the queue.

## Worker bots {#workers}

A bot account can be in only one voice channel per server. Worker bots lift that limit, so several channels can
have music at once: one jar, several bot accounts. The main bot takes the commands, and each worker joins one voice
channel. Code, settings and the database are shared.

### Setup

1. In the [Developer Portal](https://discord.com/developers/applications), create one application per worker and copy
   its token.
2. List the tokens, separated by commas.

```properties
discord.token=MAIN_BOT_TOKEN
discord.workers=WORKER_1_TOKEN,WORKER_2_TOKEN
```

The environment variable is `DISCORD_WORKERS`. Keep these tokens out of git.

3. Start the bot. It prints one invite link per bot. Open each one and add the bot to your server.

### Using workers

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

### Testing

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

### Limits

- Workers do not have their own commands, messages or events.
- Claims live in memory and are forgotten on restart.
- All workers run in the same process as the main bot.
