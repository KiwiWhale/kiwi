# 스케줄링

```kotlin
fun main() = kiwi<MyBot>()

@Component
class Cleanup {
    @Every("10m", initialDelay = "30s")
    suspend fun sweep() {
    }
}
```

간격은 한 번의 실행이 끝난 시점부터 다음 실행까지이므로 겹쳐 실행되지 않습니다. 실패한 실행은 로그에 남고 일정은
계속됩니다. 스케줄링은 항상 사용할 수 있습니다.

## Cron

`@Cron`은 간격을 세는 대신 달력을 따라 실행합니다.

```kotlin
@Component
class Announcer(private val client: DiscordClient) {
    @Cron("0 9 * * MON-FRI", zone = "Asia/Seoul")
    suspend fun goodMorning() {
        client.send("123456789012345678", "좋은 아침!")
    }
}
```

필드는 `분 시 일 월 요일` 순서입니다. 맨 앞에 여섯 번째 필드를 더하면 초가 됩니다. `*`, 목록(`1,15`), 범위(`9-18`),
간격(`*/10`), 이름(`MON`, `JAN`)을 쓸 수 있습니다. 일과 요일을 둘 다 지정하면 둘 중 하나만 맞아도 실행됩니다.
`zone`이 없으면 컴퓨터의 시간대를 쓰므로, 다른 곳에서 호스팅한다면 지정하세요.
