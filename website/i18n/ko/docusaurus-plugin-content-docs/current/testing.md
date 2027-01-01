# 테스트

디스코드 없이 봇을 검사합니다. `kiwiTest`는 가짜 디스코드로 진짜 애플리케이션을 띄우고, 사용자처럼 행동(`slash`, `click`,
`submit`)한 뒤 봇이 뭐라고 답했는지 확인합니다. 토큰과 네트워크가 필요 없습니다.

테스트는 `kiwi-test`에 함께 들어 있는 kiwi의 테스트 라이브러리 `kiwi-check`에서 실행되며, 다른 테스트 프레임워크가 필요
없습니다.

## 어노테이션

```kotlin
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals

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

`@Setup`과 `@Cleanup`은 테스트 앞뒤에 실행되고, `@Skip`은 건너뜁니다. 테스트는 `suspend`여도 됩니다.

## 블록

```kotlin
val pingTests = botTests<MyBot>("ping") {
    test("pong으로 답한다") { slash("ping") shouldReply "pong" }
}
```

테스트마다 봇이 새로 뜹니다. 봇이 필요 없으면 `tests("이름") { test("더하기") { 1 + 1 shouldBe 2 } }`를 씁니다.

## 검증

`assertEquals`, `assertNotEquals`, `assertSame`, `assertTrue`, `assertFalse`, `assertNull`, `assertNotNull`,
`assertContains`, `assertFailsWith`, `fail`, 그리고 `shouldBe`, `shouldNotBe`, `shouldContain`, `shouldReply`.

## 실행

[시작하기](getting-started)의 `kiwiTest` 태스크를 넣으면 됩니다.

```bash
./gradlew test                    # 전부
./gradlew test -Pfilter=ping      # 이름에 "ping"이 들어간 것
```

IntelliJ에 [플러그인](devtools.md#intellij)을 설치하면 테스트마다 ▶가 생깁니다. 없으면 직접 만든 `main` 옆의 ▶를 누릅니다: `fun main() = runTests(BotTest::class)`, 전부는 `runTests()`.

## kotlin.test

`kiwiTest { }`는 그냥 함수라서 `kotlin.test`의 `@Test` 안에서도 됩니다. `testImplementation(kotlin("test"))`를 넣고
`tasks.test`에 `useJUnitPlatform()`을 쓰면 테스트마다 ▶가 생깁니다. 두 방식을 함께 돌리려면 `kiwiTest` 태스크를 두고
`tasks.test`를 끄지 않으면 됩니다.

## 사용자처럼 행동하기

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

## 로그

통과한 테스트는 아무것도 출력하지 않습니다. 실패하면 그동안의 로그를 보여 줍니다. 항상 보려면
`kiwiTest<MyBot>(showLogs = true)`로 켭니다.

## 시간 앞당기기

`kiwiTimeTest`는 시계가 멈춘 상태로 봇을 시작합니다. `advance`로 시간을 옮기면 그사이에 예정된 것이 실행됩니다.
`@Every`, `@Cron`, `@Task`, 쿨다운, `@Timeout`, 답을 기다리는 질문까지 포함됩니다.

```kotlin
@Test
fun oncePerHour() = kiwiTimeTest<MyBot> {
    val user = TestUser()
    slash("daily", user = user)
    advance(1.hours)
    assertEquals("Here you go!", slash("daily", user = user).content)
}
```
