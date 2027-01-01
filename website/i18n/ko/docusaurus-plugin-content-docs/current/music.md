# 음악 플레이어

대기열, 건너뛰기, 일시정지, 탐색, 볼륨, 반복이 갖춰진 플레이어입니다. 같은 일을 다른 방식으로 하는 두 가지가 있고, 한
서버에서는 하나만 씁니다.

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
    implementation("io.github.kiwiwhale.kiwi:kiwi-lavalink:3.3.0")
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

## 재시작한 뒤 이어서 재생

Lavalink를 쓰면 봇을 다시 켜거나 업데이트해도 대기열과 재생 위치가 남습니다.

```properties
kiwi.lavalink.restore=true
```

10초마다, 그리고 봇이 꺼질 때 재생 중인 것을 저장합니다. 다시 켜면 30분이 지나지 않았고 채널에 사람이 남아 있을 때
들어가서 이어 틉니다. 기다리는 곡은 100개까지 보관합니다.

```kotlin
// 음악이 다시 시작되기 전에 불립니다. 여기서 플레이어 이벤트를 받기 시작하세요.
@EventListener
fun restored(event: PlayerRestored) {
    watch(event.player, textChannel = event.player.note)
}
```

`player.note`는 대기열과 함께 저장되는 자유 글자입니다. 알림을 보낼 채널 id 같은 것을 담습니다. `lavalink.leave`로 나가면
대기열은 잊습니다.
