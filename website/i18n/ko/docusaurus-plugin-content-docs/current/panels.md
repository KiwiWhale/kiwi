# 패널과 라이브 메시지

새 메시지를 계속 올리는 대신, 채널에 하나를 두고 내용이 바뀔 때마다 **고쳐 쓰는** 메시지입니다. 상태판, 순위표,
문의 창구, 음악 플레이어에 씁니다.

- **패널**은 `@Panel`로 선언하고, kiwi가 타이머에 맞춰 다시 그립니다.
- **라이브 메시지**는 일이 생길 때마다 `LiveMessages`로 직접 보여 줍니다.

## 패널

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

## 라이브 메시지

`LiveMessages`를 받아, 메시지마다 원하는 키를 붙입니다.

```kotlin
@Component
class NowPlaying(private val live: LiveMessages) {
    suspend fun show(guildId: String, channelId: String, title: String) {
        live.show("player:$guildId", channelId, message { content = "▶ $title" }, repostAfter = 50.minutes)
    }

    suspend fun clear(guildId: String) = live.remove("player:$guildId")
}
```

- 처음 `show`는 메시지를 올리고, 그다음부터는 고칩니다. 누가 지웠으면 다시 올립니다.
- 다른 채널을 넘기면 그 채널로 옮깁니다.
- `repostAfter`를 주면 그보다 오래된 메시지는 새로 올립니다. 디스코드는 한 시간 넘은 메시지의 수정을 느리게 만듭니다.
- 메시지 위치는 [저장소](store)에 남아서, 봇을 다시 켜도 두 개가 생기지 않습니다.
