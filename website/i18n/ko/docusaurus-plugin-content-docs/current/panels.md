# 패널

패널은 kiwi가 한 번 올리고 계속 갱신하는 메시지입니다. 상태판, 순위표, 문의 창구에 씁니다.

```kotlin
@Component
class Board(private val bot: DiscordBot) {
    @Panel("status", every = "1m")
    fun status() = embed {
        title = "Status"
        field("Servers", "${bot.guildCount}", inline = true)
    }
}

@Component
class BoardCommands(private val panels: Panels) {
    @Ephemeral
    @Command("board", "Put the status panel here")
    suspend fun board(context: CommandContext): String {
        panels.show("status", context.channelId!!)
        return "Done"
    }
}
```

함수는 String, Embed, 메시지를 돌려주며 버튼도 넣을 수 있습니다. 채널과 서버가 필요하면 `PanelContext`를 받습니다.

| 호출 | 하는 일 |
|---|---|
| `panels.show(name, channelId)` | 올립니다. 이미 있으면 새로 올려 바꿉니다 |
| `panels.refresh(name)` | 지금 다시 그립니다. 버튼에서 부를 수 있습니다 |
| `panels.remove(name, channelId)` | 갱신을 멈추고 삭제합니다 |

- 패널 위치는 [저장소](store)에 남아서 재시작해도 이어집니다.
- 내용이 바뀐 경우에만 Discord를 호출합니다. embed에 현재 시각을 넣으면 매번 바뀐 것으로 봅니다.
- `every`는 `5s` 이상입니다. 생략하면 `refresh`로만 갱신합니다.
- 메시지가 삭제된 패널은 목록에서 지웁니다.
