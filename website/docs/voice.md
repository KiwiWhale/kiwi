# Voice

Join voice channels, play audio and record, with the bot sending the sound itself. To stream from YouTube and other
sites, [Lavalink](music) is usually easier. Discord voice is end-to-end encrypted, and kiwi uses Discord's own
[libdave](https://github.com/discord/libdave) for that.

To play in several channels of one server at once, see [worker bots](workers).

## Setup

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

## Playing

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

## Listening and recording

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

## When the bot is left alone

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
