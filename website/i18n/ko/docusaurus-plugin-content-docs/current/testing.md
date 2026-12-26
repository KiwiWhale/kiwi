# 테스트

`kiwiTest`는 가짜 디스코드로 애플리케이션을 시작합니다. 토큰과 네트워크가 필요 없습니다.

```kotlin
class BotTest {
    @Test
    fun ping() = kiwiTest<MyBot> {
        assertEquals("pong", slash("ping").content)
    }

    @Test
    fun moderation() = kiwiTest<MyBot> {
        val admin = TestUser(id = "1", permissions = setOf(Permission.KICK_MEMBERS))
        val response = click("kick:2:1", user = admin)
        assertEquals("Done.", response.content)
    }
}
```

두 번째 테스트는 example 모듈처럼 `kick:{target}:{owner}` 버튼이 있다고 가정합니다.

동작: `slash`, `autocomplete`, `userCommand`, `messageCommand`, `click`, `select`, `submit`, `emit`.

`Response`에는 `content`, `embeds`, `componentIds`, `modalId`, `choices`, `ephemeral`, `deferred`, 원본 `calls`가
있습니다. `discord.calls`에는 모든 REST 요청이 담기고 `component<T>()`로 컴포넌트를 가져옵니다.

`Response.files`는 첨부된 파일 이름 목록입니다. `@InvokerOnly`를 테스트하려면 명령을 실행한 사람을 넘기세요:
`click("page:2", user = other, invoker = owner)`.
