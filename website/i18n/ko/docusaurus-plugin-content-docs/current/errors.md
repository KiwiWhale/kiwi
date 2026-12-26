# 에러 처리

명령어마다 `try`로 감싸는 대신, 핸들러에서 던지고 한곳에서 답합니다.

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
