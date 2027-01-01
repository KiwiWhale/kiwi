# 큰 봇 운영과 모니터링

봇이 커지면 필요한 두 가지입니다. 여러 프로세스로 나눠 실행하기, 그리고 밖에서 정상인지 확인하기. 작은 봇은 첫 부분을
건너뛰어도 됩니다.

## 샤드를 여러 프로세스에 나누기

kiwi는 Discord가 권장하는 수의 샤드를 한 프로세스에서 모두 실행합니다. 봇이 커지면 각 프로세스에 전체 수와
그 프로세스가 맡을 샤드를 알려 주세요.

```properties title="kiwi.properties"
discord.shards=8
discord.shardIds=0-3
```

두 번째 프로세스에는 `discord.shardIds=4-7`을 줍니다(예: `DISCORD_SHARD_IDS=4-7`). `kiwi<MyBot> { }` 블록에서는
`shards`와 `shardIds`입니다.

| 무엇 | 담당하는 프로세스 |
|---|---|
| 서버의 이벤트, 명령어, 버튼 | 그 서버의 샤드를 실행하는 곳 |
| DM과 명령어 등록 | 0번 샤드를 가진 곳 |
| 패널 | 패널이 있는 서버를 맡은 곳 |
| `@Task` | 예약한 프로세스 |
| `@Every`, `@Cron` | 모든 프로세스 |

한 번만 해야 하는 일은 `isPrimary`를 확인하세요.

```kotlin
@Every("1h")
suspend fun cleanUp() {
    if (!bot.isPrimary) return
    // ...
}
```

- `bot.cache`와 `bot.guildCount`는 이 프로세스의 서버만 셉니다.
- 쿨다운은 프로세스마다 따로 관리합니다.
- [데이터베이스 저장소](store)는 함께 써도 됩니다. 저장 파일은 함께 쓰면 안 됩니다.
- 0번 샤드가 없는 프로세스는 가장 작은 샤드 번호로 예약 작업을 보관합니다. 샤드 나누는 방식은 대기 중인 작업이 없을 때
  바꾸세요.
- 프로세스들을 동시에 켜면 처음에 일부 샤드가 거절될 수 있습니다. 다시 시도합니다.

## 상태 확인과 메트릭

포트를 정하면 주소 두 개가 열립니다.

```properties title="kiwi.properties"
kiwi.metrics.port=9100
```

| 주소 | 응답 |
|---|---|
| `/health` | 시작이 끝나고 모든 샤드가 연결돼 있으면 200, 아니면 503. 검사마다 한 줄씩 |
| `/metrics` | Prometheus 텍스트 형식의 수치 |

`127.0.0.1`에서만 받습니다. 두 주소 모두 누가 읽는지 확인하지 않으므로, 내부망 안에서만 `kiwi.metrics.host`를
바꾸세요.

kiwi는 종류, 이름, 결과(`ok`, `refused`, `error`)별로 `kiwi_interactions_total`을 세고, 걸린 시간을
`kiwi_interaction_seconds`에 기록하며, `kiwi_guilds`와 `kiwi_gateway_latency_seconds`를 알려 줍니다. 직접 추가할
수도 있습니다.

```kotlin
@Component
class Shop(private val metrics: Metrics) {
    @Command("buy", "물건 사기")
    fun buy(): String {
        metrics.count("shop_sales_total", "item" to "apple")
        return "판매 완료"
    }

    @OnStart
    fun watch() = metrics.check("stock") { true }
}
```

## ETF

`discord.etf=true`로 두면 게이트웨이와 JSON 대신 Erlang 바이너리 형식으로 통신합니다. 크기가 더 작고, 그 밖에는 달라지는 것이 없습니다.
