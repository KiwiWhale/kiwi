# 코루틴

kiwi는 게이트웨이부터 코루틴으로 작성되어 있어서, 기다리는 일이 평범한 코드가 됩니다. 콜백도, `queue()`도,
`join`할 future도 없습니다. 그래서 할 수 있는 일을 모았습니다.

## 핸들러 중간에서 기다리기

아래 호출은 이 핸들러만 잠시 멈춥니다. 다른 명령어는 계속 동작합니다.

```kotlin
@Command("setup", "채널 만들기")
suspend fun setup(context: CommandContext) {
    val name = context.choose("어떤 걸로 할까요?", "news", "chat") ?: return
    if (!context.confirm("#$name 채널을 만들까요?")) return
    context.followUp { content = "만드는 중입니다" }
}
```

## Flow로 답하기

`Flow`를 돌려주면 첫 값이 답장이 되고, 그다음 값부터는 같은 메시지를 고칩니다. 카운트다운, 진행 상황, 조금씩
도착하는 글에 씁니다.

```kotlin
@Command("build", "빌드 실행")
fun build(): Flow<String> = flow {
    emit("컴파일 중…")
    compile()
    emit("테스트 중…")
    test()
    emit("완료 ✅")
}
```

수정 사이에는 최소 `streamInterval`(1초)을 둡니다. 그보다 빨리 온 값은 건너뛰고, 마지막 값은 반드시 보여 줍니다.
디스코드는 답장을 15분 동안만 고칠 수 있습니다.

## 너무 오래 걸리면 멈추기

`@Timeout`은 핸들러의 코루틴을 취소하고 사용자에게 알립니다. 코루틴을 지원하는 HTTP 요청처럼, 핸들러가 기다리던
일까지 함께 취소됩니다.

```kotlin
@Command("search", "위키 검색")
@Timeout("10s")
suspend fun search(query: String) = wiki.search(query)
```

## 한 번에 하나만

`@Lock`은 같은 사용자의 첫 실행이 끝나기 전에 온 두 번째 실행을 거절합니다. 버튼을 연타해도 두 번 지급되지
않습니다.

```kotlin
@Button("daily")
@Lock("wallet")
suspend fun daily(context: ComponentContext) = bank.giveDaily(context.user.id)
```

이름이 같은 락을 쓰는 핸들러끼리는 서로 막습니다. 이름이 없으면 그 핸들러만의 락입니다. 메모리에 보관하므로 다른
프로세스까지는 막지 않습니다.

## 뒤에서 도는 작업

`CoroutineScope`를 생성자로 받아 `launch`하세요. 봇이 꺼질 때, 플러그인과 DB가 닫히기 전에 취소됩니다. 작업
하나가 실패해도 기록만 남고 나머지는 계속 돕니다.

```kotlin
@Component
class Watcher(private val scope: CoroutineScope, private val client: DiscordClient) {
    @OnStart
    fun start() {
        scope.launch {
            while (isActive) {
                check()
                delay(1.minutes)
            }
        }
    }
}
```

정해진 간격으로 반복하는 일은 [`@Every`](scheduling)가 더 짧습니다.

## 이벤트를 Flow로 받기

```kotlin
bot.events<MessageCreate>()
    .filter { it.message.channelId == channelId }
    .take(3)
    .collect { println(it.message.content) }
```

## 블로킹 코드

`suspend`가 아닌 함수는 `Dispatchers.IO`에서 실행되므로, 블로킹 라이브러리를 써도 나머지가 멈추지 않습니다.
`suspend` 함수 안의 블로킹 호출은 직접 `withContext(Dispatchers.IO)`로 감싸세요. 블로킹 코드는 취소할 수 없어서
`@Timeout`도 끝날 때까지 기다립니다.

## 실패해도 괜찮은 일

`quietly`는 블록을 실행하고, 실패하면 경고만 남긴 뒤 null을 돌려줍니다. 코루틴 취소는 그대로 전달됩니다.

```kotlin
quietly("이전 메시지 지우기") { client.delete(channelId, messageId) }
```
