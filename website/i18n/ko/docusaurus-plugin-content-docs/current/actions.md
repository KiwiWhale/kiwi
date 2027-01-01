# 서버 관리

명령어가 서버에 하는 모든 일(타임아웃, 역할, 채널, 메시지)은 `DiscordClient`를 거칩니다. 어느 컴포넌트든 생성자로 받을
수 있습니다. 메시지나 멤버 객체를 이미 가지고 있다면 [객체에서 바로](objects) 할 수도 있습니다.

```kotlin
@Component
class Moderation(private val client: DiscordClient) {
    @GuildOnly
    @RequirePermission(Permission.MODERATE_MEMBERS)
    @RequireBotPermission(Permission.MODERATE_MEMBERS)
    @Command("mute", "타임아웃")
    suspend fun mute(context: CommandContext, member: Member, @Range(min = 1, max = 1440) minutes: Int): String {
        client.timeout(context.guildId!!, member.user.id, minutes.minutes, reason = "by ${context.user.username}")
        return "타임아웃했습니다."
    }
}
```

| 분류 | 메서드 |
|---|---|
| 메시지 | `send` `reply` `edit` `delete` `message` `history` `purge` `pin` `unpin` `react` `unreact` `typing` `directMessage` |
| 채널 | `channel` `channels` `createChannel` `editChannel` `moveChannels` `deleteChannel` `startThread` `createThread` |
| 멤버와 역할 | `guild` `user` `member` `roles` `createRole` `deleteRole` `addRole` `removeRole` `setNickname` |
| 제재 | `timeout` `removeTimeout` `kick` `ban` `unban` |
| 웹훅 | `createWebhook` `send(webhook)` `edit(webhook)` `delete(webhook)` |

`reason`은 감사 로그에 남습니다. `purge`는 디스코드가 한꺼번에 지울 수 없는 2주 지난 메시지를 건너뜁니다.
나머지는 `request`를 사용하세요.

## `DiscordClient`의 전체 기능

| 분야 | 함수 |
|---|---|
| 메시지 | `send` `reply` `edit` `delete` `history` `purge` `bulkDelete` `pin` `unpin` `pins` `react` `unreact` `reactionUsers` `removeReaction` `clearReactions` `forward` `crosspost` `endPoll` `pollVoters` `typing` `directMessage` |
| 채널 | `channel` `channels` `createChannel` `editChannel` `moveChannel` `deleteChannel` `setPermissions` `removePermissions` `follow` |
| 스레드 | `startThread` `createThread` `createPost` `editThread` `joinThread` `leaveThread` `addThreadMember` `removeThreadMember` `threadMemberIds` `activeThreads` `archivedThreads` |
| 멤버 | `member` `members` `searchMembers` `setNickname` `setMyNickname` `addRole` `removeRole` `setRoles` `moveMember` `serverMute` `serverDeafen` |
| 제재 | `timeout` `removeTimeout` `kick` `ban` `unban` `bans` `banOf` `bulkBan` `pruneCount` `prune` `auditLog` |
| 역할 | `roles` `createRole` `editRole` `moveRole` `deleteRole` |
| 서버 | `guild` `editGuild` `leaveGuild` `vanityCode` `integrations` `deleteIntegration` |
| 이모지, 스티커 | `emojis` `createEmoji` `renameEmoji` `deleteEmoji` `applicationEmojis` `createApplicationEmoji` `deleteApplicationEmoji` `stickers` `createSticker` `editSticker` `deleteSticker` |
| 일정 | `scheduledEvents` `scheduledEvent` `createExternalEvent` `createVoiceEvent` `editEvent` `deleteEvent` `eventUsers` |
| 자동 관리 | `autoModRules` `createKeywordRule` `setRuleEnabled` `deleteRule` |
| 초대, 스테이지 | `invites` `invite` `createInvite` `deleteInvite` `stage` `startStage` `setStageTopic` `endStage` |
| 웹훅 | `createWebhook` `webhooks` `send` `edit` `delete` `deleteWebhook` |
| 봇, 유료 기능 | `me` `editMe` `editBanner` `application` `myGuildIds` `skus` `entitlements` `consumeEntitlement` `createTestEntitlement` `deleteTestEntitlement` |
| 사운드보드 | `defaultSounds` `sounds` `createSound` `editSound` `deleteSound` `playSound` |
| 서버 설정 | `templates` `template` `createTemplate` `syncTemplate` `deleteTemplate` `welcomeScreen` `editWelcomeScreen` `widget` `editWidget` `onboarding` `editOnboarding` `guildPreview` |
| 음성 채널, 연결된 역할 | `voiceRegions` `setVoiceStatus` `setStageSpeaker` `roleConnectionMetadata` `setRoleConnectionMetadata` |
