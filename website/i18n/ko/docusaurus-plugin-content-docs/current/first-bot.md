# 첫 봇 만들기

빈 폴더에서 시작해 명령어와 버튼, 기억하는 값까지 만듭니다. 15분쯤 걸립니다.

## 1. 봇 계정 만들기

1. [Discord Developer Portal](https://discord.com/developers/applications)에서 **New Application**을 누릅니다.
2. **Bot**에서 **Reset Token**을 누르고 토큰을 복사합니다. 토큰은 봇의 비밀번호입니다. 어디에도 올리거나 커밋하지 마세요.
3. **General Information**에서 **Application ID**를 복사합니다.
4. 아래 주소에 id를 넣어 열고 내 서버를 고릅니다.

```text
https://discord.com/oauth2/authorize?client_id=YOUR_APPLICATION_ID&scope=bot+applications.commands
```

## 2. 프로젝트 가져오기

JDK 21 이상이 필요합니다. 저장소의 `template`이 준비된 프로젝트입니다.

```bash
git clone --depth 1 https://github.com/KiwiWhale/kiwi
cp -r kiwi/template my-bot
cd my-bot
```

`build.gradle.kts` 옆에 `.env` 파일을 만듭니다. 서버 id는 디스코드 **고급** 설정에서 **개발자 모드**를 켠 뒤
서버를 오른쪽 클릭하면 복사할 수 있습니다.

```bash title=".env"
DISCORD_TOKEN=YOUR_TOKEN
DISCORD_DEV_GUILD=YOUR_SERVER_ID
```

## 3. 명령어 추가

```kotlin title="src/main/kotlin/mybot/Hello.kt"
package mybot

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Command

@Component
class Hello {
    @Command("hi", "인사하기")
    fun hi(name: String = "친구") = "$name, 안녕!"
}
```

```bash
./gradlew run
```

서버에서 `/hi`를 입력하면 **디스코드에** `친구, 안녕!`이 뜨고, `name`은 채워도 되는 옵션으로 보입니다.

## 4. 기억하는 버튼

```kotlin title="src/main/kotlin/mybot/Counter.kt"
package mybot

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.store.Store

@Component
class Counter(private val store: Store) {
    @Command("counter", "다 같이 올리는 숫자")
    fun counter() = view(store.getLong("counter"))

    @Button("counter:add")
    suspend fun add(context: ComponentContext) {
        context.updateOrReply(view(store.increment("counter")))
    }

    private fun view(count: Long) = message {
        content = "$count 번 눌렸어요."
        row { button("counter:add", "+1") }
    }
}
```

봇을 껐다가 다시 실행하세요. `/counter`에 버튼이 뜨고, 누를 때마다 숫자가 바뀌며, 다시 켜도 남아 있습니다.
`Store`가 `data/store.properties`에 저장합니다.

## 5. 디스코드 없이 테스트

```kotlin title="src/test/kotlin/mybot/CounterTest.kt"
package mybot

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.test.kiwiTest

class CounterTest {
    @Test
    fun `counts presses`() = kiwiTest<MyBot>(mapOf("kiwi.store" to "build/test-store.properties-${System.nanoTime()}")) {
        click("counter:add")
        assertEquals("2 번 눌렸어요.", click("counter:add").content)
    }
}
```

```bash
./gradlew test
```

## 다음은

복사해 쓸 [레시피](recipes.md), 원리를 알려면 [kiwi가 동작하는 방식](concepts.md), 답이 없으면
[문제 해결](troubleshooting.md).
