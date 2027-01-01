# 채팅 명령어

`!ping`처럼 일반 메시지로 치는 명령어입니다. 보통은 슬래시 명령어가 낫고, 간단한 관리 도구를 만들거나 예전 봇을 옮길 때
씁니다.

```kotlin
@Component
class Chat {
    @TextCommand("ping")
    fun ping() = "pong"

    @TextCommand("add")
    fun add(a: Int, b: Int = 1) = "${a + b}"

    @TextCommand("tag add")
    fun tag(context: TextContext, name: String, body: String) = "${context.user.username} saved $name"
}
```

:::caution
Discord 개발자 포털에서 봇의 **Message Content Intent**를 켜야 합니다 (Bot → Privileged Gateway Intents).
켜지 않으면 텍스트 명령어가 있는 봇은 접속하지 못합니다.
:::

## 인자

이름 뒤의 단어가 순서대로 매개변수에 들어갑니다.

| 메시지 | 함수 | 값 |
|---|---|---|
| `!add 2 3` | `add(a: Int, b: Int = 1)` | `2`, `3` |
| `!warn @kim 시끄러움` | `warn(target: User, reason: String?)` | 사용자, `"시끄러움"` |
| `!tag add "두 단어" 안녕` | `tag(name: String, body: String)` | `"두 단어"`, `"안녕"` |

- 마지막 `String`은 메시지의 나머지를 모두 받습니다.
- `String`, `Int`, `Long`, `Double`, `Boolean`, `Duration`, enum, `User`를 쓸 수 있습니다. 사용자는 멘션이나 ID로 적습니다.
- 기본값이 있거나 nullable인 매개변수는 생략할 수 있습니다.
- 형식이 맞지 않으면 `Usage: !add <a> [b]`처럼 사용법을 답합니다.

`TextContext` 매개변수를 넣으면 `message`, `user`, `member`를 읽고 `reply`를 호출할 수 있습니다.

## 되묻기

`context.choose`, `confirm`, `paginate`, `awaitComponent`, `@Confirm`은 슬래시 명령어처럼 텍스트 명령어에서도 됩니다.
채팅 메시지로는 모달을 열 수 없으므로 폼은 슬래시 명령어나 버튼에서 씁니다.

## 접두사

```properties
discord.prefix=?
```

기본값은 `!`입니다. `@GuildOnly`, `@RequireRole`, `@RequirePermission`, `@Cooldown` 같은 검사도 그대로 씁니다.
채팅 메시지는 비공개로 답할 수 없으므로 `@Ephemeral`은 쓸 수 없습니다. 텍스트 명령어는 DM에서도 동작합니다.
