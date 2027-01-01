# 음성과 음악

[음성](#voice) · [음악 플레이어](#music) · [워커 봇](#workers)

## 음성 {#voice}

음성 채널에 들어가 소리를 재생하고 녹음합니다. 소리는 봇이 직접 보냅니다. 유튜브 같은 사이트에서 틀려면 보통
[Lavalink](voice.md#music)가 더 쉽습니다. 디스코드 음성은 종단 간 암호화되며, kiwi는 이를 위해 디스코드의
[libdave](https://github.com/discord/libdave)를 씁니다.

한 서버의 여러 채널에서 동시에 재생하려면 [워커 봇](voice.md#workers)을 보세요.

### 준비

1. **Java 22 이상.** `kotlin { jvmToolchain(25) }`로 설정하고 모듈을 추가합니다.

```kotlin
dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-voice:3.3.0")
}

application {
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}
```

2. **libdave 1.3.0.** [릴리스](https://github.com/discord/libdave/releases)에서 운영체제에 맞는 파일을 받아
`lib/`에 둡니다. 애플 실리콘 맥은 이렇게 합니다.

```bash
mkdir -p lib /tmp/libdave
curl -L -o /tmp/libdave/libdave.zip https://github.com/discord/libdave/releases/download/v1.3.0%2Fcpp/libdave-macOS-ARM64-boringssl.zip
unzip -o /tmp/libdave/libdave.zip -d /tmp/libdave
cp /tmp/libdave/lib/libdave.dylib lib/
```

다른 이름은 `macOS-X64`, `Linux-X64`, `Windows-X64`입니다. 다른 곳에 두려면 `kiwi.voice.libdave`에 파일 경로를
적습니다.

3. **ffmpeg.** Ogg Opus가 아닌 파일을 재생할 때 필요합니다: `brew install ffmpeg`

### 재생

컴포넌트에서 `Voice`를 주입받습니다.

```kotlin
@Component
class Music(private val voice: Voice) {
    @GuildOnly
    @Command("play", "인트로 재생")
    suspend fun play(context: CommandContext): String {
        val connection = voice.join(context) ?: return "먼저 음성 채널에 들어가 주세요."
        connection.enqueue(AudioSource.file(Path.of("sounds/intro.ogg")))
        return "재생합니다."
    }

    @GuildOnly
    @Command("leave", "채널 나가기")
    suspend fun leave(context: CommandContext): String {
        voice.leave(context.guildId!!)
        return "나갔어요."
    }
}
```

| 소스 | 재생하는 것 |
|---|---|
| `AudioSource.file(path)` | 파일. Ogg Opus는 그대로 보내고 나머지는 ffmpeg 사용 |
| `AudioSource.url(address)` | `http`, `https` 스트림. ffmpeg 사용 |
| `AudioSource.ogg(stream)` | Ogg Opus 스트림 |
| `AudioSource.tone(length = 1.seconds)` | 테스트용 신호음 |
| 직접 만든 `AudioSource` | `next()`가 주는 20ms Opus 패킷 |

사용자가 입력한 값으로 경로나 주소를 만들 때는 반드시 검사하세요. 경로는 아무 파일이나 가리킬 수 있고, 주소는
봇이 돌아가는 컴퓨터가 직접 열기 때문에 내부망까지 닿을 수 있습니다.

| 연결에서 | |
|---|---|
| `enqueue(source)` | 대기열에 넣고 바로 반환 |
| `play(source)` | 넣고 끝나거나 건너뛸 때까지 대기 |
| `skip()` `stop()` | 지금 것만, 또는 전부 중지 |
| `pause()` `resume()` | 일시정지, 재개 |
| `isPlaying` `isPaused` `queued` `isEncrypted` | 상태 |

### 듣기와 녹음

`deaf = false`로 참가합니다. `audio`는 말한 사람의 ID가 담긴 Opus 프레임 Flow이고, `record`는 한 사람의 목소리를
Ogg 파일로 저장합니다.

```kotlin
@Component
class Recorder(private val voice: Voice) {
    @GuildOnly
    @Ephemeral
    @Command("record", "내 목소리를 10초 녹음")
    suspend fun record(context: CommandContext) {
        val connection = voice.join(context, deaf = false) ?: return context.reply("먼저 음성 채널에 들어가 주세요.")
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

녹음하기 전에 상대에게 알리고 동의를 받으세요.

### 봇만 남았을 때

```properties
discord.leaveWhenAlone=true
discord.aloneAfter=30s
```

채널에 봇만 남은 채로 그 시간이 지나면 나갑니다. 다른 일을 하고 싶다면 이벤트를 받으세요.

```kotlin
@Subscribe
suspend fun alone(event: VoiceEmpty) {
    player(event.guildId).pause()
}
```

`recordAll(directory)`는 말하는 사람 모두를 `<사용자 ID>.ogg`로 따로 녹음하며, 모든 파일이 같은 시점에서 시작합니다.

## 음악 플레이어 {#music}

대기열, 건너뛰기, 일시정지, 탐색, 볼륨, 반복이 갖춰진 플레이어입니다. 같은 일을 다른 방식으로 하는 두 가지가 있고, 한
서버에서는 하나만 씁니다.

### 내장 플레이어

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

비밀번호를 설정하면 `Lavalink`를 주입받을 수 있습니다.

```kotlin
val player = lavalink.join(context) ?: return "먼저 음성 채널에 들어가 주세요."
val track = lavalink.load("ytsearch:lofi").first ?: return "찾지 못했습니다."
player.play(track)
```

유튜브는 서버에 소스 플러그인이 필요합니다.

### 이벤트

```kotlin
player.events.collect { event ->
    if (event is PlayerEvent.Started) client.send(channelId, "지금 재생: ${event.track}")
}
```

`collect`는 스스로 끝나지 않으므로 별도 코루틴에서 실행하세요.

### 재시작한 뒤 이어서 재생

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

## 워커 봇 {#workers}

봇 계정 하나는 한 서버에서 음성 채널 한 곳에만 들어갈 수 있습니다. 워커 봇은 이 제한을 풀어서 여러 채널에 동시에 음악을
틀 수 있게 합니다. jar 하나에 봇 계정 여러 개입니다. 명령어는 메인 봇이 받고, 워커마다 음성 채널 하나에 들어갑니다. 코드,
설정, DB는 함께 씁니다.

### 준비

1. [개발자 포털](https://discord.com/developers/applications)에서 워커마다 애플리케이션을 하나씩 만들고 토큰을
   복사합니다.
2. 토큰을 쉼표로 구분해 적습니다.

```properties
discord.token=메인_봇_토큰
discord.workers=워커1_토큰,워커2_토큰
```

환경 변수는 `DISCORD_WORKERS`입니다. 이 토큰들은 git에 올리지 마세요.

3. 봇을 켜면 봇마다 초대 링크가 출력됩니다. 하나씩 열어 서버에 추가합니다.

### 사용하기

`Voice`와 함께 `Workers`를 주입받습니다.

```kotlin
@Component
class Music(private val voice: Voice, private val workers: Workers) {
    @GuildOnly
    @Command("play", "인트로 재생")
    suspend fun play(context: CommandContext): String {
        if (workers.channelOf(context) == null) return "음성 채널에 먼저 들어가 주세요."
        val worker = workers.claim(context) ?: return "남는 노래 봇이 없습니다."
        val connection = voice.of(worker).join(context) ?: return "음성 채널에 먼저 들어가 주세요."
        connection.enqueue(AudioSource.file(Path.of("sounds/intro.ogg")))
        return "${worker.name}이(가) 재생합니다."
    }

    @GuildOnly
    @Command("leave", "내 채널의 봇 내보내기")
    suspend fun leave(context: CommandContext): String {
        val worker = workers.find(context) ?: return "이 채널에는 노래 봇이 없습니다."
        voice.of(worker).leave(context.guildId!!)
        return "나갔습니다."
    }
}
```

| 호출 | 하는 일 |
|---|---|
| `workers.claim(context)` | 내 채널에 이미 있는 워커, 없으면 빈 워커. 채널에 없거나 모두 사용 중이면 `null` |
| `workers.find(context)` | 내 채널에 있는 워커, 없으면 `null` |
| `workers.all` | 전체 워커. `name`, `number`, `channelIn(guildId)` 제공 |
| `voice.of(worker)` | 그 워커의 `join`, `leave`, `connection` |
| `worker.release(guildId)` | 배정만 받고 들어가지 않은 워커 반납. 나가거나 끊기면 `kiwi-voice`가 알아서 합니다 |

`discord.workers`가 없으면 메인 봇이 유일한 워커라서, 같은 코드가 봇 하나로도 동작합니다.

### 테스트

`joinVoice`로 테스트 사용자를 채널에 넣으면 명령어 안의 `workers.claim(context)`가 동작합니다. 테스트 도구에는
음성 게이트웨이가 없으므로 `join`은 호출하지 마세요.

```kotlin
@Test
fun `채널마다 다른 워커`() = kiwiTest<MyBot>(mapOf("discord.workers" to "one,two")) {
    joinVoice("500", TestUser(id = "1"))
    val workers = component<Workers>()

    assertEquals(1, workers.claim("200", "500")?.number)
    assertEquals(2, workers.claim("200", "501")?.number)
}
```

### 제한

- 워커에는 자체 명령어, 메시지, 이벤트가 없습니다.
- 배정 정보는 메모리에만 있어 재시작하면 사라집니다.
- 모든 워커는 메인 봇과 같은 프로세스에서 돕니다.
