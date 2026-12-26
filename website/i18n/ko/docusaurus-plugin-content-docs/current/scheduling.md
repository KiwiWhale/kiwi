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
