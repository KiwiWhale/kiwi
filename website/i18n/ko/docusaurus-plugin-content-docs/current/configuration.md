# 설정

토큰과 봇의 옵션을 어디서 읽는지 설명합니다. 코드에 적지 않고 파일이나 환경 변수에 두고, data class로 받아 씁니다.

값은 환경 변수, `./.env`, `./kiwi.properties`, 클래스패스의 `kiwi.properties` 순서로 읽습니다. 토큰은 `.env`에, 나머지는
`kiwi.properties`에 두세요.

```bash title=".env"
DISCORD_TOKEN=YOUR_TOKEN
DISCORD_DEV_GUILD=YOUR_SERVER_ID
```

`.env`에서는 환경 변수처럼 씁니다. `discord.devGuild`는 `DISCORD_DEV_GUILD`입니다. git에 올리지 마세요.

```kotlin
@Config("game")
data class GameConfig(val maxSides: Int = 100, val admins: List<String> = emptyList())

@Component
class Dice(private val config: GameConfig)
```

지원 타입은 `String`, `Int`, `Long`, `Double`, `Boolean`, `Duration`, enum과 이들의 `List`, `Set`입니다. 목록은 쉼표로
구분합니다. 필수 값이 없으면 시작이 중단됩니다.

| 디스코드 키 | 의미 |
|---|---|
| `discord.token` | 봇 토큰 |
| `discord.devGuild` | 이 서버에만 명령어 등록 |
| `discord.owners` | 쉼표로 구분한 소유자 id |
| `discord.workers` | [워커 봇](voice.md#workers) 토큰, 쉼표로 구분 |
| `discord.leaveWhenAlone`, `discord.aloneAfter` | 음성 채널에 봇만 남으면 나가기, 그때까지의 시간 |
| `discord.prefix` | 텍스트 명령어의 접두사, 기본값 `!` |
| `discord.shards`, `discord.shardIds` | 샤드를 여러 프로세스에 [나누기](scaling) |
| `kiwi.store` | 저장 파일 경로, 또는 `database` |
| `kiwi.metrics.port`, `kiwi.metrics.host` | [`/health`와 `/metrics`](scaling) 열기 |
| `kiwi.banner` | `false`면 시작 배너 숨김 |

나머지는 `kiwi<MyBot> { }` 블록에서 설정합니다: `intents`, `activity`, `shards`, `registerCommands`, `autoDeferAfter`,
`messages`.

## 프로필

`kiwi.profile=dev`(또는 `KIWI_PROFILE=dev`)를 설정하면 `kiwi.properties` 위에 `kiwi-dev.properties`를 덮어 읽습니다.
이 파일에는 보통 토큰이 들어가므로 git에 올리지 마세요.

```kotlin
@Component
@Profile("dev")
class DebugCommands

@Component
@Profile("!dev")
class Tracking
```

여러 프로필은 쉼표로 구분합니다. `@Profile`은 `@Bean` 함수에도 붙일 수 있습니다.
