# 이벤트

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

이벤트 목록 (`RawEvent`는 나머지 전부):

`Ready` `GuildAvailable` `GuildJoin` `GuildLeft` `MessageCreate` `MessageUpdate` `MessageDelete` `MessageBulkDelete` `MemberJoin` `MemberUpdate` `MemberLeave` `BanAdd` `BanRemove` `ReactionAdd`
`ReactionRemove` `ChannelCreate` `ChannelUpdate` `ChannelDelete` `ThreadCreate` `RoleCreate` `RoleDelete` `VoiceStateUpdate` `RawEvent`

구독한 이벤트의 인텐트는 자동으로 추가됩니다. `MESSAGE_CONTENT`는 직접 추가해야 합니다. 이 인텐트와
`GUILD_MEMBERS`는 특권 인텐트이므로 Developer Portal에서 켜세요. `RawEvent`는 인텐트를 추가하지 않습니다.

이벤트는 동시에 처리되므로 순서는 보장되지 않습니다.
