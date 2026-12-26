# 음악

플레이어는 두 가지입니다. 한 서버에서는 하나만 쓰세요.

| | `kiwi-voice` | `kiwi-lavalink` |
|---|---|---|
| 오디오를 보내는 주체 | 봇 | [Lavalink](https://lavalink.dev) 서버 |
| 필요한 것 | Java 22+, libdave, ffmpeg | 실행 중인 Lavalink 4 서버 |
| 음원 | 파일과 직접 주소 | 서버와 플러그인이 지원하는 것 |

둘 다 대기열, 건너뛰기, 일시정지, 탐색, 음량, 반복(`OFF`, `TRACK`, `QUEUE`), 이벤트를 지원합니다.

## 내장 플레이어

```kotlin
val connection = voice.join(context) ?: return "먼저 음성 채널에 들어가 주세요."
val player = connection.player
player.idleTimeout = 5.minutes
player.play(Track.file(Path.of("sounds/song.mp3"), requestedBy = context.user.id))
player.volume = 0.5
player.loop = LoopMode.QUEUE
```

`playNext`는 맨 앞에 넣습니다. 음량을 바꾸면 듣던 위치부터 다시 시작합니다. 사용자가 입력한 글자를 `Track.url`에
그대로 넘기지 마세요. 봇이 도는 컴퓨터가 그 주소를 열게 됩니다.

## Lavalink

```kotlin
dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-lavalink:1.1.0")
}
```

```properties
kiwi.lavalink.url=http://localhost:2333
kiwi.lavalink.password=YOUR_PASSWORD
```

비밀번호를 설정하면 `Lavalink`를 주입받을 수 있습니다.

```kotlin
val player = lavalink.join(context) ?: return "먼저 음성 채널에 들어가 주세요."
val track = lavalink.load("ytsearch:lofi").first ?: return "찾지 못했습니다."
player.play(track)
```

유튜브는 서버에 소스 플러그인이 필요합니다.

## 이벤트

```kotlin
player.events.collect { event ->
    if (event is PlayerEvent.Started) client.send(channelId, "지금 재생: ${event.track}")
}
```

`collect`는 스스로 끝나지 않으므로 별도 코루틴에서 실행하세요.
