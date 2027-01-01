# Music players

A queue with skip, pause, seek, volume and loop, ready to use. Two players do the same job in different ways; use
one of them in a server.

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

## Events

```kotlin
player.events.collect { event ->
    if (event is PlayerEvent.Started) client.send(channelId, "Now playing ${event.track}")
}
```

Collecting never ends by itself, so launch it in its own coroutine.

## Playing on after a restart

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
