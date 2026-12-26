# 버튼, 선택 메뉴, 모달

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
