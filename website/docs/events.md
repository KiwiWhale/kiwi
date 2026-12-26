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

`Ready` `Resumed` `UserUpdate` `GuildAvailable` `GuildJoin` `GuildLeft` `GuildUpdate` `MessageCreate` `MessageUpdate` `MessageDelete` `MessageBulkDelete` `ReactionAdd` `ReactionRemove` `ReactionRemoveAll` `ReactionRemoveEmoji` `PollVoteAdd` `PollVoteRemove` `TypingStart` `MemberJoin` `MemberUpdate` `MemberLeave` `BanAdd` `BanRemove` `AuditLogEntryCreate` `ChannelCreate` `ChannelUpdate` `ChannelDelete` `ChannelPinsUpdate` `ThreadCreate` `ThreadUpdate` `ThreadDelete` `ThreadMembersUpdate` `RoleCreate` `RoleUpdate` `RoleDelete` `EmojisUpdate` `StickersUpdate` `IntegrationsUpdate` `WebhooksUpdate` `InviteCreate` `InviteDelete` `VoiceStateUpdate` `VoiceServerUpdate` `VoiceChannelEffect` `SoundCreate` `SoundUpdate` `SoundDelete` `PresenceUpdate` `StageInstanceCreate` `StageInstanceUpdate` `StageInstanceDelete` `ScheduledEventCreate` `ScheduledEventUpdate` `ScheduledEventDelete` `ScheduledEventUserAdd` `ScheduledEventUserRemove` `AutoModRuleCreate` `AutoModRuleUpdate` `AutoModRuleDelete` `AutoModAction` `EntitlementCreate` `EntitlementUpdate` `EntitlementDelete` `RawEvent`

Intents for subscribed events are added automatically. `MESSAGE_CONTENT` must be added by you. It and
`GUILD_MEMBERS` are privileged: enable them in the Developer Portal. `RawEvent` adds no intents.

Events are handled concurrently, so their order is not guaranteed.
