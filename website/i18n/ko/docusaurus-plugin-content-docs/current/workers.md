# 워커 봇

봇 계정 하나는 한 서버에서 음성 채널 한 곳에만 들어갈 수 있습니다. 워커 봇은 이 제한을 풀어서 여러 채널에 동시에 음악을
틀 수 있게 합니다. jar 하나에 봇 계정 여러 개입니다. 명령어는 메인 봇이 받고, 워커마다 음성 채널 하나에 들어갑니다. 코드,
설정, DB는 함께 씁니다.

## 준비

1. [개발자 포털](https://discord.com/developers/applications)에서 워커마다 애플리케이션을 하나씩 만들고 토큰을
   복사합니다.
2. 토큰을 쉼표로 구분해 적습니다.

```properties
discord.token=메인_봇_토큰
discord.workers=워커1_토큰,워커2_토큰
```

환경 변수는 `DISCORD_WORKERS`입니다. 이 토큰들은 git에 올리지 마세요.

3. 봇을 켜면 봇마다 초대 링크가 출력됩니다. 하나씩 열어 서버에 추가합니다.

## 사용하기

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

## 테스트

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

## 제한

- 워커에는 자체 명령어, 메시지, 이벤트가 없습니다.
- 배정 정보는 메모리에만 있어 재시작하면 사라집니다.
- 모든 워커는 메인 봇과 같은 프로세스에서 돕니다.
