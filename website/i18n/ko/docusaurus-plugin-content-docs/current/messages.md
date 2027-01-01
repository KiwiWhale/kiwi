# 메시지와 임베드

봇이 보내는 것을 만드는 방법입니다. 글, 임베드, 파일, 색, 개인 메시지를 다룹니다. 핸들러는 `String`만 돌려줘도 되고,
글 이상이 필요할 때 `message { }`를 씁니다.

```kotlin
val card = message {
    content = Markdown.bold("Status")
    embed {
        title = "kiwi"
        description = Markdown.timestamp(Instant.now(), TimestampStyle.RELATIVE)
        color = Colors.KIWI
        field("Servers", "3", inline = true)
    }
    row {
        link("https://github.com/KiwiWhale/kiwi", "Source")
    }
}
```

`Markdown`에는 `bold`, `italic`, `underline`, `strikethrough`, `spoiler`, `code`, `codeBlock`, `quote`, `heading`,
`list`, `link`, `user`, `role`, `channel`, `timestamp`, `escape`가 있습니다.

**멘션은 기본적으로 꺼져 있습니다.** 사용자 입력에 `@everyone`이 있어도 아무도 호출되지 않습니다. 특정 멘션은
`mentionUsers(id)`, `mentionRoles(id)`로 허용하세요. 디스코드 길이 제한은 메시지를 만들 때 검사합니다.

상호작용 밖에서는 `DiscordClient`를 주입받아 `send`, `edit`, `delete`, `react`, `directMessage`, `addRole`,
`removeRole`, `kick`, `ban`, `request`를 사용합니다.

## 파일

```kotlin
val report = message {
    file("chart.png", png)
    embed { image = "attachment://chart.png" }
}
```

`file`에는 바이트, 문자열, `Path`를 넣을 수 있고 답장, 수정, `DiscordClient`에서 모두 동작합니다. 메시지 하나에
파일 10개, 합계 25 MiB까지 담을 수 있습니다. 새 파일을 넣어 메시지를 수정하면 기존 파일은 교체됩니다.
파일을 만드는 데 시간이 걸리면 먼저 `defer()`를 호출하세요.

## DM (개인 메시지)

```kotlin
@Component
class Private {
    @Ephemeral
    @Command("secret", "DM으로 비밀 받기")
    suspend fun secret(context: CommandContext): String =
        if (context.dm("암호는 kiwi예요.")) "DM을 확인해 주세요." else "DM이 막혀 있어요."

    @Ephemeral
    @Command("survey", "DM으로 질문에 답하기")
    suspend fun survey(context: CommandContext): String {
        val answer = context.askDm("좋아하는 과일은 뭐예요?", timeout = 2.minutes)
        return if (answer == null) "답이 없었어요." else "${answer}라고 답했어요."
    }

    @Subscribe
    fun read(event: MessageCreate) {
        if (event.message.guildId == null) println(event.message.content)
    }
}
```

| 호출 | 하는 일 |
|---|---|
| `context.dm(text)` | 명령어를 쓴 사람이나 `to = user`에게 보냅니다. 상대가 DM을 막았으면 `false` |
| `context.askDm(question)` | 보내고 답을 기다립니다. 막혀 있거나 시간이 지나면 `null` |
| `client.awaitDirectMessage(userId)` | 그 사용자의 다음 메시지를 기다립니다 |
| `client.directHistory(userId)` | 그 대화의 최근 메시지를 읽습니다 |

DM을 읽는 데에는 특권 인텐트가 필요 없습니다. example 봇의 `/verify`가 이 방법으로 코드를 확인합니다.

## 색

```kotlin
embed {
    color = Colors.hex("#12343B")   // 0x12343B, Colors.rgb(18, 52, 59), Colors.KIWI도 됩니다
}
```

## 잠깐 보이고 사라지는 메시지

`deleteAfter`는 핸들러를 붙잡지 않고 나중에 메시지를 지웁니다.

```kotlin
client.send(channelId, message { content = "대기열에 추가했습니다" }).deleteAfter(6.seconds)
```

핸들러 안에서는 이대로 씁니다. 직접 만든 코루틴에서는 `deleteAfter(6.seconds, client)`처럼 client를 넘기세요. 지우기
전에 봇이 꺼지면 메시지는 남습니다.

## 음성 메시지

```kotlin
@Command("hello", "Say hello out loud")
fun hello() = message { voiceMessage(Path.of("sounds/hello.ogg")) }
```

파일은 Ogg Opus여야 합니다. 파형은 파일에서 추정하며 직접 넘길 수도 있습니다. 음성 메시지에는 다른 내용을
함께 담을 수 없고, 수정할 수 없습니다.

## 긴 글

반환한 문자열이나 `Flow`가 2000자를 넘으면 줄이나 단어 경계에서 잘라 다음 메시지로 이어집니다. 코드 블록이
잘리면 닫았다가 다시 엽니다. 직접 보내는 메시지에는 `splitMessage(text)`를 쓰면 됩니다.
