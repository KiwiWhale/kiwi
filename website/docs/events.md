# Events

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

Events (`RawEvent` covers everything else):

`Ready` `GuildAvailable` `GuildJoin` `GuildLeft` `MessageCreate` `MessageUpdate` `MessageDelete` `MessageBulkDelete` `MemberJoin` `MemberUpdate` `MemberLeave` `BanAdd` `BanRemove` `ReactionAdd`
`ReactionRemove` `ChannelCreate` `ChannelUpdate` `ChannelDelete` `ThreadCreate` `RoleCreate` `RoleDelete` `VoiceStateUpdate` `RawEvent`

Intents for subscribed events are added automatically. `MESSAGE_CONTENT` must be added by you. It and
`GUILD_MEMBERS` are privileged: enable them in the Developer Portal. `RawEvent` adds no intents.

Events are handled concurrently, so their order is not guaranteed.
