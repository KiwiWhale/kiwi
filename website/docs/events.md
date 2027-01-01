# Events

An event is Discord telling your bot that something happened: a message was sent, a member joined, a reaction was
added. To react to one, write a function with `@Subscribe` and put the event you want as its parameter. The
parameter's type is the whole filter.

```kotlin
@Component
class Welcome(private val client: DiscordClient) {
    @Subscribe
    suspend fun joined(event: MemberJoin) {
        client.directMessage(event.member.user.id, "Welcome!")
    }
}
```

## Intents

Discord only sends what a bot asks for. kiwi asks for what your `@Subscribe` functions need, so you normally do
nothing. Two are **privileged** and must also be switched on in the Developer Portal under **Bot**:

| Intent | Needed for |
|---|---|
| `MESSAGE_CONTENT` | Reading what others wrote. Add it yourself: `intents += Intent.MESSAGE_CONTENT` |
| `GUILD_MEMBERS` | Member join, leave and update events |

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

## Which events there are

| About | Events |
|---|---|
| Connection | `Ready` `Resumed` `UserUpdate` |
| Servers | `GuildAvailable` `GuildJoin` `GuildLeft` `GuildUpdate` `AuditLogEntryCreate` |
| Messages | `MessageCreate` `MessageUpdate` `MessageDelete` `MessageBulkDelete` `TypingStart` |
| Reactions, polls | `ReactionAdd` `ReactionRemove` `ReactionRemoveAll` `ReactionRemoveEmoji` `PollVoteAdd` `PollVoteRemove` |
| Members | `MemberJoin` `MemberUpdate` `MemberLeave` `BanAdd` `BanRemove` `PresenceUpdate` |
| Channels, threads | `ChannelCreate` `ChannelUpdate` `ChannelDelete` `ChannelPinsUpdate` `ThreadCreate` `ThreadUpdate` `ThreadDelete` `ThreadMembersUpdate` |
| Roles, emojis, invites | `RoleCreate` `RoleUpdate` `RoleDelete` `EmojisUpdate` `StickersUpdate` `IntegrationsUpdate` `WebhooksUpdate` `InviteCreate` `InviteDelete` |
| Voice | `VoiceStateUpdate` `VoiceServerUpdate` `VoiceEmpty` `VoiceChannelEffect` `SoundCreate` `SoundUpdate` `SoundDelete` |
| Stages, scheduled events | `StageInstanceCreate` `StageInstanceUpdate` `StageInstanceDelete` `ScheduledEventCreate` `ScheduledEventUpdate` `ScheduledEventDelete` `ScheduledEventUserAdd` `ScheduledEventUserRemove` |
| AutoMod, paid features | `AutoModRuleCreate` `AutoModRuleUpdate` `AutoModRuleDelete` `AutoModAction` `EntitlementCreate` `EntitlementUpdate` `EntitlementDelete` |
| Anything else | `RawEvent` (adds no intents) |

`VoiceEmpty` is kiwi's own: only bots are left in the bot's voice channel. See [Voice](voice).

Events are handled concurrently, so their order is not guaranteed. To tell your own components that something
happened, use [application events](application#events) instead.
