# 봇이 이미 알고 있는 것 (캐시)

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

## 메시지

게이트웨이가 알려 준 최근 메시지 1000개를 보관합니다. `message(id)`로 읽을 수 있고, 삭제되거나 수정된 메시지도
`MessageDelete.message`, `MessageUpdate.old`, `MessageBulkDelete.messages`로 확인할 수 있습니다. 개수는
`messageCacheSize`로 바꾸며 0이면 보관하지 않습니다. 다른 사람의 메시지 내용을 읽으려면 특권 인텐트
`MESSAGE_CONTENT`가 필요합니다. `DiscordClient.message`는 디스코드에 직접 요청합니다.

## 전체 멤버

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

## 무엇이 바뀌었는지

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

## 무엇을 보관할지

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

## 가려진 채널

디스코드는 봇이 볼 수 없는 채널을 이름과 설정을 지운 채 보냅니다. `channel()`과 `channels()`는 이런 채널을
제외하고, `hiddenChannels()`로 따로 볼 수 있습니다(id, 종류, 위치, 카테고리만 의미가 있습니다).
`Channel.isHidden`으로 구분합니다.

## 이름으로 찾기

`cache.channelsNamed(guildId, "general")`, `rolesNamed`, `membersNamed`는 대소문자를 무시하고 맞는 것을 모두 돌려줍니다.
