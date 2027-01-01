# 에러 처리

실패했을 때 사용자에게 무엇이 보이고, 내가 어떻게 알게 되는지 설명합니다. 명령어마다 `try`로 감싸는 대신, 핸들러에서
던지고 한곳에서 답합니다.

```kotlin
class NotEnoughCoins(val price: Long) : RuntimeException()

@Component
class Shop(private val store: Store) {
    @Command("buy", "Buy a hat")
    fun buy(context: CommandContext): String {
        if (store.getLong("coins.${context.user.id}") < 30) throw NotEnoughCoins(30)
        store.increment("coins.${context.user.id}", -30)
        return "모자를 샀어요!"
    }
}

@Component
class Errors {
    @ExceptionHandler
    fun notEnough(error: NotEnoughCoins) = "코인이 ${error.price}개 필요해요."

    @ExceptionHandler
    fun anything(error: Exception, context: InteractionContext) = "${context.user.username}님, 실패했어요."
}
```

- 매개변수는 예외 하나와, 원하면 context입니다.
- 함수가 어디에 있든 가장 구체적인 예외 타입이 선택됩니다.
- 반환한 `String`, `Embed`, 메시지는 본인에게만 보입니다. 직접 답하고 아무것도 반환하지 않아도 됩니다.
- 반환도 답장도 하지 않으면 사용자에게 기본 에러 메시지가 보입니다.

명령어, 컴포넌트, 모달에 적용됩니다. `@Subscribe`, `@Every`, `@Cron`의 실패는 로그에만 남습니다.
`onError`는 여전히 모든 실패를 받으므로 신고용으로 쓰면 됩니다.

## 에러 알림 채널

채널을 지정하면 기록되는 모든 에러가 그곳에도 올라옵니다. 실패한 명령어, 이벤트, 예약 작업, 패널이 포함됩니다.

```properties
discord.errorChannel=123456789012345678
```

- 같은 에러는 10분에 한 번, 전체는 1분에 5개까지만 보냅니다. 로그에는 모두 남습니다.
- 에러 내용과 스택 트레이스 앞부분이 담기며, 사용자가 입력한 값이 섞일 수 있으니 비공개 채널을 쓰세요.
- 봇 토큰은 가리지만, 예외 메시지에 담긴 다른 비밀값은 가리지 않습니다.
- 직접 만든 에러도 `Log("name").error(message, cause)`로 남기면 올라옵니다.
