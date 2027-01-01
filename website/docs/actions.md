# Managing a server

Everything a command does to a server goes through `DiscordClient`: timeouts, roles, channels, messages. Ask for it
in any constructor. If you already hold the message or member, you can also [act on it directly](objects).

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
| Channels | `channel` `channels` `createChannel` `editChannel` `moveChannels` `deleteChannel` `startThread` `createThread` |
| Members and roles | `guild` `user` `member` `roles` `createRole` `deleteRole` `addRole` `removeRole` `setNickname` |
| Moderation | `timeout` `removeTimeout` `kick` `ban` `unban` |
| Webhooks | `createWebhook` `send(webhook)` `edit(webhook)` `delete(webhook)` |

`reason` appears in the audit log. `purge` skips messages older than two weeks, which Discord cannot bulk delete.
Anything else goes through `request`.

## Everything on `DiscordClient`

| Area | Functions |
|---|---|
| Messages | `send` `reply` `edit` `delete` `history` `purge` `bulkDelete` `pin` `unpin` `pins` `react` `unreact` `reactionUsers` `removeReaction` `clearReactions` `forward` `crosspost` `endPoll` `pollVoters` `typing` `directMessage` |
| Channels | `channel` `channels` `createChannel` `editChannel` `moveChannel` `deleteChannel` `setPermissions` `removePermissions` `follow` |
| Threads | `startThread` `createThread` `createPost` `editThread` `joinThread` `leaveThread` `addThreadMember` `removeThreadMember` `threadMemberIds` `activeThreads` `archivedThreads` |
| Members | `member` `members` `searchMembers` `setNickname` `setMyNickname` `addRole` `removeRole` `setRoles` `moveMember` `serverMute` `serverDeafen` |
| Moderation | `timeout` `removeTimeout` `kick` `ban` `unban` `bans` `banOf` `bulkBan` `pruneCount` `prune` `auditLog` |
| Roles | `roles` `createRole` `editRole` `moveRole` `deleteRole` |
| Server | `guild` `editGuild` `leaveGuild` `vanityCode` `integrations` `deleteIntegration` |
| Emojis, stickers | `emojis` `createEmoji` `renameEmoji` `deleteEmoji` `applicationEmojis` `createApplicationEmoji` `deleteApplicationEmoji` `stickers` `createSticker` `editSticker` `deleteSticker` |
| Events | `scheduledEvents` `scheduledEvent` `createExternalEvent` `createVoiceEvent` `editEvent` `deleteEvent` `eventUsers` |
| AutoMod | `autoModRules` `createKeywordRule` `setRuleEnabled` `deleteRule` |
| Invites, stages | `invites` `invite` `createInvite` `deleteInvite` `stage` `startStage` `setStageTopic` `endStage` |
| Webhooks | `createWebhook` `webhooks` `send` `edit` `delete` `deleteWebhook` |
| Bot, paid features | `me` `editMe` `editBanner` `application` `myGuildIds` `skus` `entitlements` `consumeEntitlement` `createTestEntitlement` `deleteTestEntitlement` |
| Soundboard | `defaultSounds` `sounds` `createSound` `editSound` `deleteSound` `playSound` |
| Setup | `templates` `template` `createTemplate` `syncTemplate` `deleteTemplate` `welcomeScreen` `editWelcomeScreen` `widget` `editWidget` `onboarding` `editOnboarding` `guildPreview` |
| Voice channels, linked roles | `voiceRegions` `setVoiceStatus` `setStageSpeaker` `roleConnectionMetadata` `setRoleConnectionMetadata` |
