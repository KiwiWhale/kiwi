# 음성

음성 채널에 들어가 소리를 재생하고 녹음합니다. 소리는 봇이 직접 보냅니다. 유튜브 같은 사이트에서 틀려면 보통
[Lavalink](music)가 더 쉽습니다. 디스코드 음성은 종단 간 암호화되며, kiwi는 이를 위해 디스코드의
[libdave](https://github.com/discord/libdave)를 씁니다.

한 서버의 여러 채널에서 동시에 재생하려면 [워커 봇](workers)을 보세요.

## 준비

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

## 재생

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

## 듣기와 녹음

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

## 봇만 남았을 때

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
