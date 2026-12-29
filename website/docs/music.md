# Music

There are two players. Use one of them in a server.

| | `kiwi-voice` | `kiwi-lavalink` |
|---|---|---|
| Who sends the audio | the bot | a [Lavalink](https://lavalink.dev) server |
| Needs | Java 22+, libdave, ffmpeg | a running Lavalink 4 server |
| Sources | files and direct addresses | whatever the server and its plugins support |

Both have a queue, skip, pause, seek, volume, a loop mode (`OFF`, `TRACK`, `QUEUE`) and events.

## Built-in player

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

## Lavalink

```kotlin
dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-lavalink:3.0.0")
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

## Events

```kotlin
player.events.collect { event ->
    if (event is PlayerEvent.Started) client.send(channelId, "Now playing ${event.track}")
}
```

Collecting never ends by itself, so launch it in its own coroutine.
