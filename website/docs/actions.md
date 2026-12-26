# Managing the server

Inject `DiscordClient` into any component.

```kotlin
@Component
class Moderation(private val client: DiscordClient) {
    @GuildOnly
    @RequirePermission(Permission.MODERATE_MEMBERS)
    @RequireBotPermission(Permission.MODERATE_MEMBERS)
    @Command("mute", "Time a member out")
    suspend fun mute(context: CommandContext, member: Member, @Range(min = 1, max = 1440) minutes: Int): String {
        client.timeout(context.guildId!!, member.user.id, minutes.minutes, reason = "by ${context.user.username}")
        return "Muted."
    }
}
```

| Area | Methods |
|---|---|
| Messages | `send` `reply` `edit` `delete` `message` `history` `purge` `pin` `unpin` `react` `unreact` `typing` `directMessage` |
| Channels | `channel` `channels` `createChannel` `editChannel` `deleteChannel` `startThread` `createThread` |
| Members and roles | `guild` `user` `member` `roles` `createRole` `deleteRole` `addRole` `removeRole` `setNickname` |
| Moderation | `timeout` `removeTimeout` `kick` `ban` `unban` |
| Webhooks | `createWebhook` `send(webhook)` `edit(webhook)` `delete(webhook)` |

`reason` appears in the audit log. `purge` skips messages older than two weeks, which Discord cannot bulk delete.
Anything else goes through `request`.
