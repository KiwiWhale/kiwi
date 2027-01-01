# 버튼, 선택 메뉴, 모달

메시지 아래에 붙는 누를 수 있는 것들과, 입력 칸이 있는 팝업 창입니다. 각각에 id를 정해 주면, 그 id를 적은 함수가 사용될
때 불립니다.

## 첫 예제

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

## Custom id

`{name}` 부분은 같은 이름의 파라미터로 전달됩니다. 값에는 `:`를 넣을 수 없고, id는 100자까지입니다.

:::warning
메시지를 볼 수 있는 사람은 누구나 버튼을 누를 수 있습니다. 버튼 핸들러에도 `@RequirePermission`을 붙이거나
`@InvokerOnly`를 사용하세요.
:::

## 값을 담는 버튼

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

## enum으로 고르기

```kotlin
enum class Color { RED, DARK_BLUE }

val color = context.choose<Color>("무슨 색?") ?: return
```

## 선택 메뉴

`stringSelect`, `userSelect`, `roleSelect`, `channelSelect`로 만들고 `@Select`로 처리합니다. `context.values`,
`users`, `roles`, `channels`를 읽거나 `values: List<String>` 파라미터를 받습니다.

## 모달

모달은 첫 응답이어야 하므로 오래 걸리는 작업보다 먼저 `showModal`을 호출하세요. 입력 id는 파라미터 이름과 연결됩니다.

## 메시지 수정

`context.update { }`는 컴포넌트가 달린 메시지를 수정합니다. 본문, 임베드, 컴포넌트가 모두 교체됩니다.

## 실행한 사람만

```kotlin
@InvokerOnly
@Button("page:{number}")
suspend fun page(context: ComponentContext, number: Int) = context.update { content = "Page $number" }
```

다른 사람이 누르면 본인에게만 보이는 거절 메시지(`messages.notInvoker`)가 나갑니다. 주인은 디스코드의 interaction
메타데이터에서 가져오므로 `custom_id`에 사용자 id를 넣을 필요가 없습니다. `DiscordClient.send`로 보낸 메시지에는
주인이 없어서 `@InvokerOnly` 버튼을 아무도 쓸 수 없습니다. 애너테이션 핸들러에서만 동작합니다.

## 레이아웃 (Components V2)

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

## 접는 블록과 오버플로 메뉴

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

## 이미지 형식

`avatarUrl`, `iconUrl`, `bannerUrl`은 PNG를, 움직이는 이미지는 GIF를 줍니다. 다른 형식은
`user.avatarUrl(ImageFormat.AVIF)`처럼 요청합니다. WebP와 AVIF도 움직임이 유지됩니다.

## 이모지

`button`, `link`, 선택 메뉴의 `option`에 `emoji`를 넣을 수 있습니다. 유니코드 이모지나 `<:이름:아이디>`를 씁니다.
이모지가 있는 버튼은 글자를 비워도 됩니다.

## 모달 입력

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

## 투표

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
