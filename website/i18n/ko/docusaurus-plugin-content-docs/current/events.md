# 이벤트

이벤트는 "무슨 일이 생겼다"고 디스코드가 봇에게 알려 주는 것입니다. 메시지가 올라왔다, 멤버가 들어왔다, 반응이
달렸다 같은 것들입니다. 반응하려면 `@Subscribe`를 붙인 함수를 만들고, 받고 싶은 이벤트를 파라미터로 적습니다.
파라미터 타입이 곧 필터입니다.

```kotlin
@Component
class Welcome(private val client: DiscordClient) {
    @Subscribe
    suspend fun joined(event: MemberJoin) {
        client.directMessage(event.member.user.id, "어서 오세요!")
    }
}
```

## 인텐트

디스코드는 봇이 달라고 한 것만 보냅니다. `@Subscribe` 함수에 필요한 인텐트는 kiwi가 알아서 요청하므로 보통은 할
일이 없습니다. 두 가지는 **특권 인텐트**라서 개발자 포털의 **Bot** 메뉴에서도 켜야 합니다.

| 인텐트 | 필요한 경우 |
|---|---|
| `MESSAGE_CONTENT` | 남이 쓴 글의 내용을 읽을 때. 직접 추가합니다: `intents += Intent.MESSAGE_CONTENT` |
| `GUILD_MEMBERS` | 멤버 입장, 퇴장, 변경 이벤트 |

```kotlin
fun main() = kiwi<MyBot> {
    intents += Intent.MESSAGE_CONTENT
}

@Component
class Listeners(private val client: DiscordClient) {
    @Subscribe
    suspend fun onMessage(event: MessageCreate) {
        if (event.message.author?.bot == true) return
        if (event.message.content == "!kiwi") client.send(event.message.channelId, "🥝")
    }
}
```

## 어떤 이벤트가 있나

| 분류 | 이벤트 |
|---|---|
| 연결 | `Ready` `Resumed` `UserUpdate` |
| 서버 | `GuildAvailable` `GuildJoin` `GuildLeft` `GuildUpdate` `AuditLogEntryCreate` |
| 메시지 | `MessageCreate` `MessageUpdate` `MessageDelete` `MessageBulkDelete` `TypingStart` |
| 반응, 투표 | `ReactionAdd` `ReactionRemove` `ReactionRemoveAll` `ReactionRemoveEmoji` `PollVoteAdd` `PollVoteRemove` |
| 멤버 | `MemberJoin` `MemberUpdate` `MemberLeave` `BanAdd` `BanRemove` `PresenceUpdate` |
| 채널, 스레드 | `ChannelCreate` `ChannelUpdate` `ChannelDelete` `ChannelPinsUpdate` `ThreadCreate` `ThreadUpdate` `ThreadDelete` `ThreadMembersUpdate` |
| 역할, 이모지, 초대 | `RoleCreate` `RoleUpdate` `RoleDelete` `EmojisUpdate` `StickersUpdate` `IntegrationsUpdate` `WebhooksUpdate` `InviteCreate` `InviteDelete` |
| 음성 | `VoiceStateUpdate` `VoiceServerUpdate` `VoiceEmpty` `VoiceChannelEffect` `SoundCreate` `SoundUpdate` `SoundDelete` |
| 스테이지, 일정 | `StageInstanceCreate` `StageInstanceUpdate` `StageInstanceDelete` `ScheduledEventCreate` `ScheduledEventUpdate` `ScheduledEventDelete` `ScheduledEventUserAdd` `ScheduledEventUserRemove` |
| AutoMod, 유료 기능 | `AutoModRuleCreate` `AutoModRuleUpdate` `AutoModRuleDelete` `AutoModAction` `EntitlementCreate` `EntitlementUpdate` `EntitlementDelete` |
| 그 밖의 모든 것 | `RawEvent` (인텐트를 추가하지 않습니다) |

`VoiceEmpty`는 kiwi가 만든 이벤트입니다. 봇이 있는 음성 채널에 봇만 남았을 때 옵니다. [음성](voice)을 참고하세요.

이벤트는 동시에 처리되므로 순서가 보장되지 않습니다. 내 컴포넌트끼리 알리려면
[애플리케이션 이벤트](application)를 쓰세요.
