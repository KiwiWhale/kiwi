# 답장과 메시지 꾸미기

[메시지와 임베드](#messages) · [이모지](#emojis) · [번역](#translations) · [글 속의 변수](#variables)

## 메시지와 임베드 {#messages}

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

### 파일

```kotlin
val report = message {
    file("chart.png", png)
    embed { image = "attachment://chart.png" }
}
```

`file`에는 바이트, 문자열, `Path`를 넣을 수 있고 답장, 수정, `DiscordClient`에서 모두 동작합니다. 메시지 하나에
파일 10개, 합계 25 MiB까지 담을 수 있습니다. 새 파일을 넣어 메시지를 수정하면 기존 파일은 교체됩니다.
파일을 만드는 데 시간이 걸리면 먼저 `defer()`를 호출하세요.

### DM (개인 메시지)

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

### 색

```kotlin
embed {
    color = Colors.hex("#12343B")   // 0x12343B, Colors.rgb(18, 52, 59), Colors.KIWI도 됩니다
}
```

### 잠깐 보이고 사라지는 메시지

`deleteAfter`는 핸들러를 붙잡지 않고 나중에 메시지를 지웁니다.

```kotlin
client.send(channelId, message { content = "대기열에 추가했습니다" }).deleteAfter(6.seconds)
```

핸들러 안에서는 이대로 씁니다. 직접 만든 코루틴에서는 `deleteAfter(6.seconds, client)`처럼 client를 넘기세요. 지우기
전에 봇이 꺼지면 메시지는 남습니다.

### 음성 메시지

```kotlin
@Command("hello", "Say hello out loud")
fun hello() = message { voiceMessage(Path.of("sounds/hello.ogg")) }
```

파일은 Ogg Opus여야 합니다. 파형은 파일에서 추정하며 직접 넘길 수도 있습니다. 음성 메시지에는 다른 내용을
함께 담을 수 없고, 수정할 수 없습니다.

### 긴 글

반환한 문자열이나 `Flow`가 2000자를 넘으면 줄이나 단어 경계에서 잘라 다음 메시지로 이어집니다. 코드 블록이
잘리면 닫았다가 다시 엽니다. 직접 보내는 메시지에는 `splitMessage(text)`를 쓰면 됩니다.

## 이모지 {#emojis}

`src/main/resources/emojis/`에 그림을 넣으면 봇 전용 이모지가 됩니다. 서버의 이모지 칸을 쓰지 않고 모든 서버에서
쓸 수 있고, 개발자 포털에 손으로 올릴 필요도 없습니다.

```text
src/main/resources/emojis/
  play.png
  pause.png
```

시작할 때 파일 이름(`play`, `pause`)으로 한 번만 올립니다. 그다음 `Emojis`를 받아 씁니다.

```kotlin
@Component
class Player(private val emojis: Emojis) {
    @Command("player", "플레이어 보기")
    fun player() = message {
        content = "${emojis.of("play")} 준비 완료"
        row {
            button("play", "", emoji = emojis.of("play"))
            button("pause", "일시정지", emoji = emojis.of("pause"))
        }
    }
}
```

| 호출 | 돌려주는 것 |
|---|---|
| `emojis.of("play")` | 메시지, 버튼, 메뉴에 넣는 `<:play:id>` 글자. 없으면 null |
| `emojis["play"]` | id가 담긴 `Emoji`. 없으면 null |

- 이름은 영문, 숫자, `_`로 2~32자입니다. png, jpg, gif, webp 파일이며 256 KiB까지입니다.
- 이미 있는 이모지는 다시 올리지 않습니다. 그림을 바꾸려면 파일 이름을 바꾸세요.
- 애플리케이션에 원래 있던 이모지도 찾을 수 있습니다.

## 번역 {#translations}

봇 하나로 여러 언어를 씁니다. 디스코드 앱 언어에 따라 한국어 사용자에게는 한국어, 영어 사용자에게는 영어로
답합니다. 글은 파일에 쓰고 코드에서는 키로 부릅니다. `src/main/resources/lang/`에 언어마다 파일을 하나씩 두세요.

```properties title="lang/en.properties"
greet=Hello, {name}!
```

```properties title="lang/ko.properties"
greet={name}님, 안녕하세요!
```

```kotlin
@Command("greet", "Say hello")
fun greet(context: CommandContext) = context.t("greet", "name" to context.user.username)
```

`en-GB`는 `en`을, 그다음 기본 언어(`kiwi.language`, 없으면 `en`)를 찾습니다. 없는 키는 키 이름이 그대로 보이고 로그에
한 번 남습니다. 봇 옆의 `./lang` 파일이 패키지 안의 파일보다 우선하므로 다시 빌드하지 않고 문구를 바꿀 수 있습니다.
핸들러 밖에서는 `Translations`를 주입받으세요.

### 기본 메시지

다음 키로 kiwi가 직접 보내는 말을 언어별로 바꿉니다: `kiwi.error`, `kiwi.cooldown` (`{seconds}`),
`kiwi.missingPermission`, `kiwi.missingBotPermission` (`{permissions}`), `kiwi.guildOnly`, `kiwi.notOwner`,
`kiwi.notInvoker`, `kiwi.unknown`.

명령어 이름과 설명은 `@Localized`로 번역합니다. [명령어](commands.md)를 보세요.

## 글 속의 변수 {#variables}

글에 `{coins}`라고 쓰면 보는 사람의 값으로 바뀝니다. 코드로 만들지 않는 글, 즉 폼의 힌트, 언어 파일, 관리자가 적은
안내문에 편리합니다. `@Variable`로 직접 만듭니다.

```kotlin
@Component
class Economy(private val store: Store) {
    @Variable("coins")
    fun coins(user: User) = store.getInt("coins.${user.id}")
}
```

```kotlin
data class Bet(
    @Default("{coins}") val amount: Int,
    @Placeholder("{name}, {coins}") val memo: String?,
)
```

| 기본 제공 | 값 |
|---|---|
| `{name}` | 서버에서의 이름 |
| `{username}` | 계정 이름 |
| `{id}` | 사용자 ID |
| `{server}` | 서버 이름 |

`@Variable` 함수는 `User`와 `Member?`를 받을 수 있고 `suspend`여도 됩니다.

### 채워지는 곳

- `@Placeholder`, `@Default`, 폼 제목
- 직접 채우는 글과 `translate`로 읽는 lang 파일

```kotlin
context.reply(context.fill("{name}: {coins}"))
context.reply(context.translate("wallet"))
```

패널에는 사용자가 없습니다. `Variables`를 주입받아 `variables.fill(text, guildId = guildId)`를 부르세요.

:::caution

직접 쓴 글만 채우세요. 값은 한 번만 넣고 다시 채우지 않지만, 사용자가 입력한 메시지를 채우면 변수 값을 엿볼 수 있게 됩니다.

:::

폼은 3초 안에 열려야 하므로 이 함수는 빠르게 끝나야 합니다.

### 속도

Discord는 폼이 3초 안에 열려야 받아 줍니다. 약 1.5초가 지나도 끝나지 않는 `@Variable`, `@Options` 함수는 기다리지
않습니다. 글자는 비워 두고 메뉴는 선택지가 없는 것으로 보며, 함수 이름을 담은 경고를 남깁니다. 오래 걸리는 값은
캐시하세요. `context.fill`처럼 다른 곳에서는 끝날 때까지 기다립니다.
