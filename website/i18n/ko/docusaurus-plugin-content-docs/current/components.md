# 버튼, 폼, 대화

[버튼, 선택 메뉴, 모달](#components) · [폼](#forms) · [묻고 기다리기](#interactive)

## 버튼, 선택 메뉴, 모달 {#components}

메시지 아래에 붙는 누를 수 있는 것들과, 입력 칸이 있는 팝업 창입니다. 각각에 id를 정해 주면, 그 id를 적은 함수가 사용될
때 불립니다.

### 첫 예제

```kotlin
@Component
class Polls {
    @Command("poll", "Start a poll")
    fun poll() = message {
        content = "Ready?"
        row {
            button("vote:1:yes", "Yes", ButtonStyle.SUCCESS)
            button("vote:1:no", "No", ButtonStyle.DANGER)
        }
    }

    @Button("vote:{poll}:{choice}")
    suspend fun vote(context: ComponentContext, poll: Int, choice: String) {
        context.reply("You voted $choice on poll $poll.", ephemeral = true)
    }

    @Command("report", "Report a problem")
    suspend fun report(context: CommandContext) = context.showModal("report", "Report") {
        short("title", "Title")
        paragraph("details", "Details", required = false)
    }

    @Modal("report")
    fun submitted(title: String, details: String?) = "Received: $title"
}
```

### Custom id

`{name}` 부분은 같은 이름의 파라미터로 전달됩니다. 값에는 `:`를 넣을 수 없고, id는 100자까지입니다.

:::warning
메시지를 볼 수 있는 사람은 누구나 버튼을 누를 수 있습니다. 버튼 핸들러에도 `@RequirePermission`을 붙이거나
`@InvokerOnly`를 사용하세요.
:::

### 값을 담는 버튼

`button`에 ID 대신 data class를 넘깁니다. 그 클래스를 받는, ID 없는 `@Button`이 클릭을 받습니다.

```kotlin
data class Vote(val pollId: Int, val choice: Int)

row { button(Vote(pollId = 12, choice = 1), "찬성") }

@Button
suspend fun vote(context: ComponentContext, vote: Vote) = context.update { content = "${vote.choice}번에 투표" }
```

- 프로퍼티는 `String`, 숫자, `Boolean`, `Duration`, enum, value class이며 nullable도 됩니다. 여기서는 `:`를 써도 됩니다.
- ID 전체는 여전히 100자까지라서, 긴 글 대신 id를 담으세요.
- 값이 없는 버튼은 `data object`로 만듭니다.
- 메뉴에는 `customId(data)`를 ID로 주고 `@Select`에서 클래스를 받습니다. 테스트도 `click(customId(Vote(12, 1)))`처럼 씁니다.
- 클래스 이름이 ID에 들어갑니다. 이름을 바꾸면 이미 보낸 버튼은 처리되지 않습니다.

### enum으로 고르기

```kotlin
enum class Color { RED, DARK_BLUE }

val color = context.choose<Color>("무슨 색?") ?: return
```

### 선택 메뉴

`stringSelect`, `userSelect`, `roleSelect`, `channelSelect`로 만들고 `@Select`로 처리합니다. `context.values`,
`users`, `roles`, `channels`를 읽거나 `values: List<String>` 파라미터를 받습니다.

### 모달

모달은 첫 응답이어야 하므로 오래 걸리는 작업보다 먼저 `showModal`을 호출하세요. 입력 id는 파라미터 이름과 연결됩니다.

### 메시지 수정

`context.update { }`는 컴포넌트가 달린 메시지를 수정합니다. 본문, 임베드, 컴포넌트가 모두 교체됩니다.

### 실행한 사람만

```kotlin
@InvokerOnly
@Button("page:{number}")
suspend fun page(context: ComponentContext, number: Int) = context.update { content = "Page $number" }
```

다른 사람이 누르면 본인에게만 보이는 거절 메시지(`messages.notInvoker`)가 나갑니다. 주인은 디스코드의 interaction
메타데이터에서 가져오므로 `custom_id`에 사용자 id를 넣을 필요가 없습니다. `DiscordClient.send`로 보낸 메시지에는
주인이 없어서 `@InvokerOnly` 버튼을 아무도 쓸 수 없습니다. 애너테이션 핸들러에서만 동작합니다.

### 레이아웃 (Components V2)

컨테이너와 섹션으로 메시지를 꾸밉니다.

```kotlin
val card = message {
    container(accent = Colors.KIWI) {
        text("## Title")
        section("Text beside a button") { button("more", "More") }
        separator()
        gallery("attachment://chart.png")
        fileCard("report.txt")
    }
    file("chart.png", png)
    file("report.txt", "ok")
}
```

`section`에는 텍스트 1~3개와 `thumbnail` 또는 버튼 하나가 필요합니다. 이 컴포넌트를 쓰는 메시지에는 `content`와 임베드를
넣을 수 없고, 첨부 파일은 `gallery`, `section`, `fileCard`로 보여 줘야 합니다. 메시지 하나에 컴포넌트 40개, 글자 4000자까지입니다.
레이아웃 메시지를 수정할 때는 `content` 대신 `text()`를 쓰세요.

### 접는 블록과 오버플로 메뉴

```kotlin
message {
    collapsible {
        item("규칙", expanded = true) { text("서로 존중해요") }
        item("관리", description = "운영진용") {
            section("Kiwi") {
                overflow {
                    item("warn", "경고")
                    item("kick", "추방", danger = true)
                    link("https://discord.com/safety", "안전 센터")
                }
            }
        }
    }
    section("작은 그림", thumbnail = "https://example.com/a.png", thumbnailSize = ThumbnailSize.SMALL)
}
```

- `collapsible`에는 항목을 1~10개 넣습니다. 여닫는 건 Discord가 하고 봇에는 요청이 오지 않습니다. 항목에는 버튼 줄,
  섹션, 텍스트, 갤러리, 파일, 구분선을 넣을 수 있고, 접는 블록 안에 접는 블록은 넣을 수 없습니다.
- `overflow` 메뉴는 `row` 안이나 `section`의 액세서리로 씁니다. 항목은 1~8개이고 `group("이름")`으로 묶을 수 있습니다.
  항목을 누르면 같은 id의 버튼과 똑같이 `@Button` 함수가 실행되고, data class를 받는 함수도 됩니다.
  테스트에서는 `pick("kick")`을 씁니다.
- 둘 중 하나라도 있으면 Components V2 메시지라서 `content`와 임베드를 넣을 수 없습니다.
- `section` 썸네일 크기는 `LARGE_RESPONSIVE`(Discord 기본값), `LARGE`, `MEDIUM_RESPONSIVE`, `MEDIUM`, `SMALL`입니다.

### 이미지 형식

`avatarUrl`, `iconUrl`, `bannerUrl`은 PNG를, 움직이는 이미지는 GIF를 줍니다. 다른 형식은
`user.avatarUrl(ImageFormat.AVIF)`처럼 요청합니다. WebP와 AVIF도 움직임이 유지됩니다.

### 이모지

`button`, `link`, 선택 메뉴의 `option`에 `emoji`를 넣을 수 있습니다. 유니코드 이모지나 `<:이름:아이디>`를 씁니다.
이모지가 있는 버튼은 글자를 비워도 됩니다.

### 모달 입력

`short`, `paragraph` 말고도 `select`, `userSelect`, `roleSelect`, `channelSelect`, `mentionableSelect`,
`files`, `radio`, `checkboxes`, `checkbox`, `color`, `text`를 쓸 수 있습니다. 매개변수는 입력 id로 채워집니다.

```kotlin
@Component
class Report {
    @Command("bug", "버그 신고")
    suspend fun bug(context: CommandContext) = context.showModal("bug", "버그 신고") {
        select("area", "어디서") {
            option("chat", "채팅", emoji = "💬")
            option("voice", "음성", emoji = "🔊")
        }
        radio("severity", "심각도") {
            option("low", "가벼움")
            option("high", "심각함")
        }
        files("shots", "스크린샷", max = 3, required = false, types = listOf("image"))
        checkbox("contact", "연락해도 됩니다")
    }

    @Modal("bug")
    fun submitted(area: List<String>, severity: String, shots: List<Attachment>, contact: Boolean) =
        "${area.first()} / $severity / ${shots.size} / $contact"
}
```

### 투표

```kotlin
@Component
class Lunch {
    @Command("lunch", "점심 투표")
    fun lunch() = message {
        poll("점심 뭐 먹지?", duration = 2.hours, multiple = true) {
            answer("라면", "🍜")
            answer("피자", "🍕")
        }
    }
}
```

`PollVoteAdd`로 투표를 받고, `client.endPoll`로 일찍 끝낼 수 있습니다.

## 폼 {#forms}

팝업 창 하나로 값을 여러 개 받습니다. 원하는 것을 data class로 적으면 kiwi가 입력 칸을 그리고, 입력값을 검사하고, 객체로
돌려줍니다. id도, 파싱도 없습니다. 생성자 프로퍼티 하나가 입력 칸 하나입니다.

```kotlin
enum class Reason { SPAM, ABUSE, OTHER }

data class Report(
    val title: String,
    @Field("What happened", long = true) val detail: String?,
    val reason: Reason = Reason.OTHER,
)

@Command("report", "Report something")
suspend fun report(context: CommandContext) {
    val report = context.form<Report>("Report") ?: return
    context.reply("Got ${report.title} (${report.reason})", ephemeral = true)
}
```

| 프로퍼티 | 입력 칸 |
|---|---|
| `String`, `Int`, `Long`, `Double` | 텍스트 칸, `long = true`면 여러 줄 |
| `Duration` | 텍스트 칸, `10m`이나 `1h 30m`처럼 입력 |
| 글자, 숫자, 시간, enum의 `List`와 `Set` | 텍스트 칸, 쉼표로 구분 |
| `Boolean` | 체크박스 |
| enum | 10개까지는 라디오, 25개까지는 메뉴 |
| `User`, `Role`, `Channel` | 선택 메뉴 |
| `Attachment` | 파일 올리기 |
| `Color` | Discord 색상 선택기. 임베드에는 `color.rgb`를 쓰고, `@Default("#9BD33F")`로 미리 고를 수 있습니다 |

- nullable이거나 기본값이 있는 프로퍼티는 비워 둘 수 있습니다.
- `@Range`와 `@Length`로 입력값을 검사합니다. 맞지 않으면 사용자에게 알리고 `form`은 null을 돌려줍니다. 문구는 lang 파일의 `kiwi.invalidField`로 바꿉니다.
- `context.form("Edit", report)`는 기존 객체의 값을 채워서 보여 줍니다.
- 프로퍼티는 1~25개입니다. 모달 하나에는 5개까지라, 더 길면 다음 모달로 이어집니다(아래 참고).
- 첫 응답이어야 하므로 답장, defer, 오래 걸리는 작업보다 먼저 호출하고, `@Confirm`과 함께 쓰지 않습니다.

### 긴 폼

프로퍼티가 5개를 넘으면 적은 순서대로 5개씩 묻습니다. Discord는 모달에서 바로 다음 모달을 열 수 없어서, 본인에게만
보이는 **계속** 버튼을 거치며 제목에는 `(1/2)`가 붙습니다.

- 마지막 페이지를 보내기 전에는 아무것도 반환하거나 기억하지 않습니다.
- 실수로 닫은 모달은 같은 버튼으로 다시 열 수 있습니다.
- 버튼 글자는 [번역](messages.md#translations) 파일의 `kiwi.next`입니다.

### 테스트에서 폼 검사하기

폼 클래스는 누군가 열 때 처음 읽힙니다. `checkForm`은 그 전에 읽어서, 물어볼 수 없는 타입이나 대응하는 함수가 없는
`@Options`, `{이름}`이 있으면 실패합니다.

```kotlin
@Test
fun formsCanBeShown() = kiwiTest<MyBot> {
    bot.checkForm<Order>()
}
```

### 실행 중에 정하는 선택지와 기억

```kotlin
@Component
class Shop {
    @Options("fruits")
    fun fruits() = listOf("kiwi", "mango")
}

@Remember
data class Order(
    @Options("fruits") val fruit: String,
    val memo: String?,
)
```

- `@Options`는 같은 이름의 함수가 돌려준 목록을 메뉴로 보여 줍니다(최대 25개). 함수는 `User`, `Member?`를 받을 수 있고 `suspend`여도 됩니다.
- `@Remember`는 지난번에 보낸 값을 다시 채웁니다. 클래스에 붙이면 전부, 프로퍼티에 붙이면 그 칸만입니다. 사용자별로 [저장소](store)에 남고 `context.forgetForm<Order>()`로 지웁니다.
- 채우는 순서는 넘긴 객체, 기억한 값, `@Default`입니다.
- 선택 메뉴(User, Role, Channel, `@Options`, enum)에도 `@Placeholder`를 쓸 수 있습니다.
- 글 안의 `{coins}` 같은 값은 [변수](messages.md#variables)를 보세요.

### 미리 채우기

```kotlin
data class Profile(
    @Default("{name}") val nickname: String,
    @Default("AAA") val code: String?,
)
```

창이 열릴 때 칸에 미리 적혀 있는 글입니다. `{name}`은 서버에서의 이름, `{username}`은 계정 이름, `{id}`는 사용자 ID입니다. 텍스트와 숫자 칸에만 쓸 수 있고, `context.form("Edit", profile)`처럼 객체를 넘기면 그 값이 우선합니다.

### 힌트 문구

```kotlin
data class Profile(
    @Placeholder("이름을 입력해주세요.") val name: String,
    val bio: String?,
)
```

빈 칸에 회색으로 보이는 글입니다. 적지 않으면 kiwi가 라벨로 만들어 줍니다. 필수가 아닌 칸(nullable이거나 기본값이 있는 칸)에는 `(선택)`이 붙습니다. 자동 문구는 lang 파일의 `kiwi.placeholder`, `kiwi.placeholderOptional`(`{field}`)로 바꿉니다.

### 사람과 파일 고르기

```kotlin
data class Punish(
    val target: User,
    val role: Role?,
    @ChannelTypes(ChannelType.TEXT) val channel: Channel?,
    val proof: Attachment?,
)

val punish = context.form<Punish>("Punish") ?: return
```

선택 메뉴와 파일 칸은 기존 객체를 넘겨도 빈 상태로 시작합니다.

## 묻고 기다리기 {#interactive}

명령어가 더 진행하려면 먼저 물어봐야 할 때가 있습니다. "정말 할까요?", "어느 걸로?", "다음 쪽". 코루틴이라 함수
중간에서 묻고, 대답을 반환값으로 받습니다.

### 확인과 페이지 넘기기

```kotlin
@Command("reset", "데이터 초기화")
suspend fun reset(context: CommandContext) {
    if (!context.confirm("정말 초기화할까요?")) return
    context.reply("초기화했습니다.")
}

@Command("rules", "서버 규칙")
suspend fun rules(context: CommandContext) = context.paginate(listOf(
    embed { title = "1. 서로 존중하기" },
    embed { title = "2. 도배 금지" },
))
```

`confirm`은 버튼 두 개를 보여 주고, 취소하거나 30초 안에 답이 없으면 `false`를 돌려줍니다. `paginate`는 이전/다음
버튼을 붙이고 2분 뒤에 없앱니다. 두 가지 모두 명령을 실행한 사람만 누를 수 있습니다.

### 직접 만든 버튼

```kotlin
val click = context.awaitComponent("red", "blue") {
    context.reply {
        content = "색을 고르세요"
        row {
            button("red", "빨강")
            button("blue", "파랑")
        }
    }
}
click?.update { content = "${click.customId}을(를) 골랐습니다." }
```

id, 사용자, 채널이 모두 맞아야 하므로, 같은 명령이 동시에 두 번 실행될 수 있다면 id를 겹치지 않게 만드세요.

### 이벤트

```kotlin
val answer = bot.awaitEvent<MessageCreate> { it.message.channelId == channelId }
```

`bot`은 `DiscordBot`을 주입받으면 됩니다. 기다리기만 해서는 인텐트가 추가되지 않으니 직접 켜세요
(`intents += Intent.GUILD_MESSAGES`). 봇을 다시 시작하면 대기 중인 것은 사라집니다. 계속 동작해야 하는 버튼은
`@Button`을 쓰세요.

### 메시지, 반응, 스트림

```kotlin
val answer = bot.awaitMessage(channelId, userId) ?: return "시간이 지났습니다."
val reaction = bot.awaitReaction(messageId)

bot.events<MessageCreate>().filter { it.message.channelId == channelId }.take(3).collect { }
```

### 공개 메시지에서 여는 페이지

`updateOrReply`는 공개 메시지의 버튼에는 본인에게만 보이는 답장을 하고, 그다음부터는 그 자리에서 넘깁니다.

```kotlin
@Button("help:{page}")
suspend fun help(context: ComponentContext, page: Int) =
    context.updateOrReply(helpPage(page))   // helpPage는 ephemeral = true인 메시지를 돌려줍니다
```

### 채팅으로 묻기

```kotlin
@Command("age", "Tell me your age")
suspend fun age(context: CommandContext) {
    val age = context.ask("How old are you?", retry = "A number, please.") { it.toIntOrNull() } ?: return
    context.reply("$age, noted.")
}
```

`ask`는 그 사용자가 같은 채널에 보내는 다음 메시지를 기다리고, 1분이 지나면 null을 돌려줍니다. 서버에서는
`Intent.GUILD_MESSAGES`와 `Intent.MESSAGE_CONTENT`가 필요합니다. 뒤의 것은 특권 인텐트라 개발자 포털에서 켜야 합니다.
