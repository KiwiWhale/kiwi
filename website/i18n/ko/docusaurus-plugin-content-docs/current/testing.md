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
        val response = click("kick:2", user = admin)
        assertEquals("Done.", response.content)
    }
}
```

두 번째 테스트는 예제 모듈의 `kick:{target}` 버튼을 가정합니다.

동작: `slash`, `autocomplete`, `userCommand`, `messageCommand`, `click`, `select`, `submit`, `emit`.

`Response`에는 `content`, `embeds`, `componentIds`, `modalId`, `choices`, `ephemeral`, `deferred`, 원본 `calls`가
있습니다. `discord.calls`에는 모든 REST 요청이 담기고 `component<T>()`로 컴포넌트를 가져옵니다.

`Response.files`는 첨부된 파일 이름 목록입니다. `@InvokerOnly`를 테스트하려면 명령을 실행한 사람을 넘기세요:
`click("page:2", user = other, invoker = owner)`.

`confirm`이나 `paginate`를 쓰는 명령은 끝날 때까지 기다리므로 동시에 실행합니다:

```kotlin
coroutineScope {
    val run = async { slash("reset") }
    click(awaitComponents().first())
    assertEquals("초기화했습니다.", run.await().content)
}
```

`botPermissions`로 봇의 권한을 바꾸고, `discord.stub("GET", "/channels/300/messages", json)`으로 REST 응답을 지정합니다.

`Response.texts`는 Components V2 메시지의 텍스트 목록입니다.

## 채팅 메시지, 역할, DM

```kotlin
@Test
fun `역할을 검사한다`() = kiwiTest<MyBot> {
    val mod = TestUser(id = "1", roles = listOf(Role("5", "Moderator")))
    assertEquals("잠갔어요.", say("!lock", mod))

    say("안녕", TestUser(id = "2", guildId = null)) // DM
    val sent: List<String> = directMessages("2")
}
```

DM 답을 기다리는 핸들러는 `async`로 실행하고, `awaitDirectMessage(userId)`로 기다린 뒤
`say(text, TestUser(id = userId, guildId = null))`로 답합니다.
