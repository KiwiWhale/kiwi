# 묻고 기다리기

명령어가 더 진행하려면 먼저 물어봐야 할 때가 있습니다. "정말 할까요?", "어느 걸로?", "다음 쪽". 코루틴이라 함수
중간에서 묻고, 대답을 반환값으로 받습니다.

## 확인과 페이지 넘기기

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

## 직접 만든 버튼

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

## 이벤트

```kotlin
val answer = bot.awaitEvent<MessageCreate> { it.message.channelId == channelId }
```

`bot`은 `DiscordBot`을 주입받으면 됩니다. 기다리기만 해서는 인텐트가 추가되지 않으니 직접 켜세요
(`intents += Intent.GUILD_MESSAGES`). 봇을 다시 시작하면 대기 중인 것은 사라집니다. 계속 동작해야 하는 버튼은
`@Button`을 쓰세요.

## 메시지, 반응, 스트림

```kotlin
val answer = bot.awaitMessage(channelId, userId) ?: return "시간이 지났습니다."
val reaction = bot.awaitReaction(messageId)

bot.events<MessageCreate>().filter { it.message.channelId == channelId }.take(3).collect { }
```

## 공개 메시지에서 여는 페이지

`updateOrReply`는 공개 메시지의 버튼에는 본인에게만 보이는 답장을 하고, 그다음부터는 그 자리에서 넘깁니다.

```kotlin
@Button("help:{page}")
suspend fun help(context: ComponentContext, page: Int) =
    context.updateOrReply(helpPage(page))   // helpPage는 ephemeral = true인 메시지를 돌려줍니다
```

## 채팅으로 묻기

```kotlin
@Command("age", "Tell me your age")
suspend fun age(context: CommandContext) {
    val age = context.ask("How old are you?", retry = "A number, please.") { it.toIntOrNull() } ?: return
    context.reply("$age, noted.")
}
```

`ask`는 그 사용자가 같은 채널에 보내는 다음 메시지를 기다리고, 1분이 지나면 null을 돌려줍니다. 서버에서는
`Intent.GUILD_MESSAGES`와 `Intent.MESSAGE_CONTENT`가 필요합니다. 뒤의 것은 특권 인텐트라 개발자 포털에서 켜야 합니다.
