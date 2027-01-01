# 정해진 때에 실행하기

누가 명령어를 치지 않아도 코드를 실행합니다. 세 가지가 있습니다.

| 하고 싶은 것 | 쓰는 것 |
|---|---|
| "10분마다" | `@Every` |
| "평일 9시에" | `@Cron` |
| "3시간 뒤에 한 번, 봇이 꺼졌다 켜져도" | `@Task` |

## 간격 반복

컴포넌트의 함수에 `@Every`를 붙이면 됩니다. 따로 켜는 설정은 없습니다.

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

## 나중에 한 번

`@Task`는 리마인더나 뮤트 해제처럼 필요할 때 예약하는 작업입니다.

```kotlin
@Component
class Reminders(private val client: DiscordClient, private val tasks: Tasks) {
    @Command("remind", "Remind me later")
    fun remind(context: CommandContext, hours: Int, text: String): String {
        tasks.after(hours.hours, ::deliver, context.user.id, text)
        return "I'll remind you in $hours hour(s)."
    }

    @Task
    suspend fun deliver(userId: String, text: String) {
        client.directMessage(userId, text)
    }
}
```

- `tasks.after(3.days, ...)`와 `tasks.at(instant, ...)`은 `tasks.cancel(id)`에 쓰는 id를 돌려줍니다. `tasks.scheduled()`로 대기 목록을 봅니다.
- 대기 중인 작업은 [저장소](store)에 남습니다. 시간이 지난 작업은 봇이 다시 켜지면 바로 실행합니다.
- 봇이 멈출 때 실행 중이던 작업은 다시 실행되므로, 반복해도 안전하게 만드세요. 예외가 난 작업은 로그를 남기고 버립니다.
- 매개변수는 String, Int, Long, Double, Boolean만 됩니다.
- 예약은 애플리케이션이 시작된 뒤에 할 수 있습니다.
