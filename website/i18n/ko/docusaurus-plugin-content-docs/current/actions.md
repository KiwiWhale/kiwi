# 서버 다루기

[서버 관리](#actions) · [객체 다루기](#objects) · [봇이 이미 알고 있는 것 (캐시)](#cache) · [지난 메시지 읽기](#search)

## 서버 관리 {#actions}

명령어가 서버에 하는 모든 일(타임아웃, 역할, 채널, 메시지)은 `DiscordClient`를 거칩니다. 어느 컴포넌트든 생성자로 받을
수 있습니다. 메시지나 멤버 객체를 이미 가지고 있다면 [객체에서 바로](actions.md#objects) 할 수도 있습니다.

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

### `DiscordClient`의 전체 기능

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

## 객체 다루기 {#objects}

메시지에 바로 답장하고, 멤버를 바로 내보내고, 채널에 바로 보낼 수 있습니다. 객체를 이미 가지고 있다면 id와 client를
넘겨 가며 쓸 필요가 없습니다. 지금 코루틴이 어느 봇의 것인지 kiwi가 알고 있습니다.

### 가지고 있는 객체에서 바로 하기

메시지, 채널, 멤버, 유저에서 바로 동작을 부를 수 있습니다. 지금 코루틴이 어느 봇의 것인지 kiwi가 알고 있습니다.

```kotlin
import io.github.kiwiwhale.kiwi.discord.action.*

@Component
class Greeter {
    @Subscribe
    suspend fun greet(event: MessageCreate) {
        val message = event.message
        if (message.content != "hi") return
        message.react("👋")
        message.reply("hello")
    }
}
```

| 대상 | 함수 |
|---|---|
| `Message` | `reply` `edit` `delete` `react` `unreact` `pin` `unpin` `startThread` `refresh` |
| `Channel` | `send` `message` `history` `purge` `delete` |
| `Member` | `timeout` `removeTimeout` `kick` `ban` `addRole` `removeRole` `setNickname` `moveTo` |
| `User` | `directMessage` |

`io.github.kiwiwhale.kiwi.discord.action`의 확장 함수라서 IDE가 import를 넣어 줍니다.
한 프로세스에서 봇을 여러 개 실행하면서 코루틴을 직접 시작했다면, 원하는 봇의 `DiscordClient`를 사용하세요.

### 메시지에 담긴 정보

`type`, `embeds`, `components`(`allComponents()`는 줄을 펼쳐 줍니다), `stickers`, 답장한 원문인
`referencedMessage`, 전달된 메시지인 `forwarded`가 있습니다. 다른 사람 메시지의 글, 임베드, 버튼은
Message Content 인텐트가 있어야 읽을 수 있습니다.

### 채널 종류

`TextChannel`, `VoiceChannel`, `ThreadChannel`, `ForumChannel`, `CategoryChannel`, 그리고 채팅이 있는 모든
채널인 `MessageChannel`이 있습니다. 명령어 매개변수로 쓰면 디스코드가 그 종류의 채널만 보여 줍니다.

```kotlin
@Command("room", "Describe a voice channel")
fun room(room: VoiceChannel) = "${room.name}: up to ${room.userLimit} people"

@Command("ask", "Open a post in the forum")
suspend fun ask(forum: ForumChannel, title: String): String {
    val post = forum.post(title, "Tell us more here.", "question")
    return "Opened ${post.mention}"
}
```

다른 곳에서는 `channel.typed`나 `channel.asKind<VoiceChannel>()`을 사용합니다. 기존의 `Channel`도 그대로 쓸 수 있습니다.

디스코드는 명령어에 채널 정보의 일부만 보냅니다. 나머지는 kiwi가 [캐시](actions.md#cache)에서 채우므로, 인원 제한이나
포럼 태그를 읽으려면 `GUILDS` 인텐트와 채널 캐시가 필요합니다.

### 채널 순서 바꾸기

```kotlin
client.moveChannels(
    guildId,
    listOf(
        ChannelMove(rulesId, position = 0),
        ChannelMove(chatId, parentId = categoryId, syncPermissions = true),
    ),
)
```

### 사용자에게 물어보기

`choose`는 버튼을 보여 주고, 선택지가 다섯 개를 넘으면 메뉴를 보여 줍니다. `awaitModal`은 `@Modal` 함수 없이
동작합니다. 돌려받은 객체로 응답하고, 명령어 함수는 아무것도 반환하지 않으면 됩니다.

```kotlin
@Command("report", "Report something")
suspend fun report(context: CommandContext) {
    val kind = context.choose("What is it?", "Bug", "Idea") ?: return
    context.followUp { content = "Thanks for the $kind" }
}

@Command("feedback", "Send feedback")
suspend fun feedback(context: CommandContext) {
    val form = context.awaitModal("Feedback") { short("title", "Title") } ?: return
    form.reply("Got: ${form.field("title")}")
}
```

### 권한

`member.can(Permission.SEND_MESSAGES, channel)`과 `member.canModerate(other)`는 [캐시](actions.md#cache)를 보고 답합니다.

### 서버와 그 밖의 객체

`Guild`에서 `createChannel`, `createRole`, `members()`, `ban`, `invites()`, `createEmoji`, `createEvent` 등을 바로
부릅니다. 채널에는 `edit`, `setPermissions`, `createInvite`, `createWebhook`, 메시지에는 `forward`, `publish`,
`clearReactions`, 멤버에는 `mute`, `deafen`, `setRoles`가 있습니다.

## 봇이 이미 알고 있는 것 (캐시) {#cache}

디스코드는 연결할 때 서버, 채널, 역할, 멤버를 알려 줍니다. kiwi가 메모리에 보관하므로 조회는 즉시 끝나고 요청도 들지
않습니다. 권한 확인 방법도 여기서 다룹니다. `bot.cache`에는 게이트웨이가 알려준 서버, 채널, 스레드, 역할, 멤버,
이모지, 스티커, 음성 상태, 접속 상태가 들어 있습니다.

```kotlin
@Component
class Info(private val bot: DiscordBot) {
    @GuildOnly
    @Command("whois", "멤버 정보")
    fun whois(context: CommandContext, member: Member): String {
        val guildId = context.guildId!!
        val roles = member.roleIds.mapNotNull { bot.cache.role(guildId, it)?.name }
        val manages = bot.cache.permissions(guildId, member.user.id)?.contains(Permission.MANAGE_GUILD) == true
        return "${member.displayName}: ${roles.joinToString()}" + if (manages) " (관리자)" else ""
    }
}
```

| 호출 | 반환 |
|---|---|
| `guilds` `guild(id)` | 봇이 들어간 서버 |
| `channel(id)` `channels(guildId)` | 채널과 활성 스레드 |
| `role(guildId, id)` `roles(guildId)` | 역할, 높은 순서 |
| `member(guildId, userId)` `members(guildId)` `user(id)` | 캐시된 멤버 |
| `voiceState(guildId, userId)` `voiceMembers(channelId)` | 음성 채널에 있는 사람 |
| `permissions(guildId, userId, channelId)` | 채널 덮어쓰기와 타임아웃까지 반영한 실제 권한 |
| `canModerate(guildId, actorId, targetId)` | 역할 순서상 제재할 수 있는지 |

캐시에 없으면 null을 돌려줍니다.

### 메시지

게이트웨이가 알려 준 최근 메시지 1000개를 보관합니다. `message(id)`로 읽을 수 있고, 삭제되거나 수정된 메시지도
`MessageDelete.message`, `MessageUpdate.old`, `MessageBulkDelete.messages`로 확인할 수 있습니다. 개수는
`messageCacheSize`로 바꾸며 0이면 보관하지 않습니다. 다른 사람의 메시지 내용을 읽으려면 특권 인텐트
`MESSAGE_CONTENT`가 필요합니다. `DiscordClient.message`는 디스코드에 직접 요청합니다.

### 전체 멤버

Discord는 시작할 때 멤버 일부만 보냅니다. `loadMembers`로 나머지를 가져오며, 특권 인텐트 `GUILD_MEMBERS`가
필요합니다. 음성 상태는 `GUILD_VOICE_STATES`, 접속 상태는 `GUILD_PRESENCES`가 필요합니다.

```kotlin
@Component
class Counter(private val bot: DiscordBot) {
    @GuildOnly
    @Command("bots", "봇 수 세기")
    suspend fun bots(context: CommandContext): String {
        context.defer()
        val members = bot.loadMembers(context.guildId!!)
        return "${members.count { it.user.bot }}개의 봇"
    }
}

fun main() = kiwi<MyBot> {
    intents += Intent.GUILD_MEMBERS
}
```

### 무엇이 바뀌었는지

수정 이벤트에는 캐시에 있던 이전 값이 함께 옵니다.

```kotlin
@Component
class Renames(private val client: DiscordClient) {
    @Subscribe
    suspend fun renamed(event: ChannelUpdate) {
        val before = event.old?.name ?: return
        if (before != event.channel.name) client.send(event.channel.id, "$before → ${event.channel.name}")
    }
}
```

### 무엇을 보관할지

```kotlin
kiwi<MyBot> {
    cache {
        members = MemberCachePolicy.VOICE or MemberCachePolicy.OWNER
        presences = false
        messages = 0
    }
}
```

봇 자신은 항상 보관합니다.

### 가려진 채널

디스코드는 봇이 볼 수 없는 채널을 이름과 설정을 지운 채 보냅니다. `channel()`과 `channels()`는 이런 채널을
제외하고, `hiddenChannels()`로 따로 볼 수 있습니다(id, 종류, 위치, 카테고리만 의미가 있습니다).
`Channel.isHidden`으로 구분합니다.

### 이름으로 찾기

`cache.channelsNamed(guildId, "general")`, `rolesNamed`, `membersNamed`는 대소문자를 무시하고 맞는 것을 모두 돌려줍니다.

## 지난 메시지 읽기 {#search}

이미 지나간 메시지를 가져오는 방법은 두 가지입니다. **검색**은 글, 작성자, 첨부로 서버 전체에서 찾고, **기록**은 채널
하나를 거슬러 올라갑니다.

### 메시지 검색

```kotlin
val found = client.searchMessages(guildId) {
    content = "릴리즈"
    has += SearchHas.LINK
    authorTypes += SearchAuthor.USER
    after = Instant.now().minus(30, ChronoUnit.DAYS)
}
```

한 페이지는 최대 25개이며, `searchMessagesFlow`는 디스코드가 닿을 수 있는 10,000개까지 모두 훑습니다.
`READ_MESSAGE_HISTORY` 권한과 `MESSAGE_CONTENT` 인텐트가 필요합니다. 디스코드가 서버를 색인하는 중이면
kiwi가 기다렸다가 다시 시도합니다.

### 기록과 목록

긴 목록은 `Flow`라서 필요한 만큼만 가져오고, kiwi는 한 페이지씩 요청합니다.

```kotlin
client.historyFlow(channelId).take(500).collect { }
client.membersFlow(guildId).count()
client.purge(channelId, 300) { it.author?.bot == true }
```

`bansFlow`, `auditLogFlow`, `reactionUsersFlow`, `eventUsersFlow`, `archivedThreadsFlow`도 같은 방식입니다.
`purge`는 14일이 지난 메시지는 남깁니다. 디스코드가 일괄 삭제를 허용하지 않기 때문입니다.
