# 레시피

복사해서 바로 쓰는 예제입니다. 파일 하나를 봇의 패키지에 넣고 `package` 줄만 맞추면 됩니다. 여섯 개 모두 저장소의 `example` 모듈에 있고 테스트를 통과합니다.

## 환영 메시지 {#welcome}

**디스코드에서**: 관리자가 `/welcome channel:#general message:{user}님 반가워요!`를 실행하면, 다음에 들어오는 사람부터 그 채널에서 인사를 받습니다.

**준비**: Developer Portal의 **Bot**에서 **Server Members Intent**를 켜세요. 잊으면 봇이 알려 줍니다.

```kotlin title="Welcome.kt"
package mybot

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Ephemeral
import io.github.kiwiwhale.kiwi.discord.annotation.RequirePermission
import io.github.kiwiwhale.kiwi.discord.annotation.Subscribe
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.updateSettings
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.channel.TextChannel
import io.github.kiwiwhale.kiwi.discord.event.MemberJoin
import io.github.kiwiwhale.kiwi.discord.settings.GuildSettings

data class WelcomeSettings(val channelId: String = "", val message: String = "Welcome, {user}!")

@Component
class Welcome(private val client: DiscordClient, private val settings: GuildSettings) {
    @Ephemeral
    @Command("welcome", "Greet new members in a channel")
    @RequirePermission(Permission.MANAGE_GUILD)
    fun setup(context: CommandContext, channel: TextChannel, message: String = "Welcome, {user}!"): String {
        context.updateSettings<WelcomeSettings> { WelcomeSettings(channel.id, message) }
        return "New members are greeted in <#${channel.id}>."
    }

    @Subscribe
    suspend fun joined(event: MemberJoin) {
        val saved = settings.get(WelcomeSettings::class, event.guildId)
        if (saved.channelId.isEmpty()) return
        client.send(saved.channelId, saved.message.replace("{user}", "<@${event.member.user.id}>"))
    }
}
```

**설명**: 채널과 문구는 [`updateSettings`](store.md#settings)로 서버마다 저장돼서, 다시 켜도 남습니다.

## 티켓 시스템 {#tickets}

**디스코드에서**: `/tickets`를 실행하면 **Open a ticket** 버튼이 달린 메시지가 올라옵니다. 누르면 그 사람 전용 비공개 스레드가 생기고, **Close** 버튼을 누르면 보관하고 잠급니다.

**준비**: 그 채널에서 봇에게 **비공개 스레드 만들기**, **스레드에서 메시지 보내기**, **스레드 관리** 권한을 주세요. 운영진은 **스레드 관리** 권한이 있으면 비공개 스레드를 봅니다.

```kotlin title="Tickets.kt"
package mybot

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Cooldown
import io.github.kiwiwhale.kiwi.discord.annotation.RequirePermission
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.message.ButtonStyle
import io.github.kiwiwhale.kiwi.discord.message.message

@Component
class Tickets(private val client: DiscordClient) {
    @Command("tickets", "Put the ticket button in this channel")
    @RequirePermission(Permission.MANAGE_CHANNELS)
    fun panel() = message {
        content = "Need help? Open a ticket and only you and the staff will see it."
        row { button("ticket:open", "Open a ticket", ButtonStyle.PRIMARY) }
    }

    @Button("ticket:open")
    @Cooldown(60)
    suspend fun open(context: ComponentContext) {
        val channel = context.channelId ?: return
        val thread = client.createThread(channel, "ticket-${context.user.username}", private = true)
        client.addThreadMember(thread.id, context.user.id)
        client.send(thread.id, message {
            content = "<@${context.user.id}>, what can we help with?"
            row { button("ticket:close", "Close", ButtonStyle.DANGER) }
        })
        context.reply("Your ticket: <#${thread.id}>", ephemeral = true)
    }

    @Button("ticket:close")
    suspend fun close(context: ComponentContext) {
        val thread = context.channelId ?: return
        context.reply("Closed by <@${context.user.id}>.")
        client.editThread(thread, archived = true, locked = true)
    }
}
```

**설명**: `@Cooldown(60)`이 한 사람이 티켓을 여러 개 만드는 것을 막습니다.

## 레벨 시스템 {#levels}

**디스코드에서**: 대화하면 1분에 한 번까지 10 XP가 쌓이고, 레벨이 오르면 봇이 알려 줍니다. `/rank`는 내 레벨, `/leaderboard`는 상위 10명입니다.

**준비**: 켤 것은 없습니다. 메시지 내용은 읽지 않고 개수만 셉니다.

```kotlin title="Levels.kt"
package mybot

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.GuildOnly
import io.github.kiwiwhale.kiwi.discord.annotation.Subscribe
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.event.MessageCreate
import io.github.kiwiwhale.kiwi.store.Store
import io.github.kiwiwhale.kiwi.time.KiwiTime
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sqrt

@Component
class Levels(private val store: Store, private val client: DiscordClient) {
    private val lastCounted = ConcurrentHashMap<String, Long>()

    // One message a minute counts, so that flooding doesn't pay.
    @Subscribe
    suspend fun count(event: MessageCreate) {
        val guild = event.message.guildId ?: return
        val author = event.message.author?.takeUnless { it.bot } ?: return
        val key = "xp:$guild:${author.id}"
        val now = KiwiTime.System.nanos()
        val last = lastCounted[key]
        if (last != null && now - last < 60_000_000_000) return
        lastCounted[key] = now

        val xp = store.increment(key, 10)
        if (level(xp) > level(xp - 10)) {
            client.send(event.message.channelId, "<@${author.id}> reached level ${level(xp)}!")
        }
    }

    @Command("rank", "Your level in this server")
    @GuildOnly
    fun rank(context: CommandContext): String {
        val xp = store.getLong("xp:${context.guildId}:${context.user.id}")
        return "Level ${level(xp)} with $xp XP."
    }

    @Command("leaderboard", "The ten most active members")
    @GuildOnly
    fun leaderboard(context: CommandContext): String {
        val prefix = "xp:${context.guildId}:"
        val top = store.keys(prefix).map { it.removePrefix(prefix) to store.getLong(it) }
            .sortedByDescending { it.second }.take(10)
        if (top.isEmpty()) return "Nobody has any XP yet."
        return top.withIndex().joinToString("\n") { [place, entry] ->
            "${place + 1}. <@${entry.first}>: level ${level(entry.second)}"
        }
    }

    private fun level(xp: Long) = sqrt(xp / 100.0).toInt()
}
```

**설명**: XP는 [`Store`](store.md)에 저장됩니다. `keys(prefix)`로 한 서버의 사람들을 모읍니다. 서버가 크면 [데이터베이스](store.md#database)로 옮기세요.

## 출석 보상 {#daily}

**디스코드에서**: `/daily`를 하면 100코인을 받습니다. 같은 날 다시 하면 남은 시간을 알려 줍니다.

**준비**: 필요한 것 없음.

```kotlin title="Daily.kt"
package mybot

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Cooldown
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.store.Store

@Component
class Daily(private val store: Store) {
    @Command("daily", "Collect your daily coins")
    @Cooldown(86_400)
    fun daily(context: CommandContext): String {
        val coins = store.increment("daily:${context.user.id}", 100)
        return "+100 coins. You have $coins."
    }
}
```

**설명**: `@Cooldown`은 초 단위입니다. 쿨다운은 메모리에 있어서 봇을 다시 켜면 처음부터입니다. 그게 곤란하면 날짜를 `Store`에 저장하세요.

## 추첨 이벤트 {#giveaway}

**디스코드에서**: `/giveaway prize:모자 minutes:60`을 실행하면 **Enter** 버튼이 올라오고, 한 시간 뒤 누른 사람 중 한 명을 뽑습니다.

**준비**: 필요한 것 없음.

```kotlin title="Giveaway.kt"
package mybot

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.Task
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Range
import io.github.kiwiwhale.kiwi.discord.annotation.RequirePermission
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.scheduling.Tasks
import io.github.kiwiwhale.kiwi.store.Store
import java.util.UUID
import kotlin.time.Duration.Companion.minutes

@Component
class Giveaway(private val store: Store, private val tasks: Tasks, private val client: DiscordClient) {
    @Command("giveaway", "Draw a winner after a while")
    @RequirePermission(Permission.MANAGE_GUILD)
    suspend fun start(context: CommandContext, prize: String, @Range(min = 1, max = 10_080) minutes: Int) {
        val channel = context.channelId ?: return
        val id = UUID.randomUUID().toString().take(8)
        context.reply(message {
            content = "**$prize** goes to one of you in $minutes minutes."
            row { button("giveaway:$id", "Enter") }
        })
        // Saved with the task, so the draw still happens after a restart.
        tasks.after(minutes.minutes, ::draw, channel, id, prize)
    }

    @Button("giveaway:{id}")
    suspend fun enter(context: ComponentContext, id: String) {
        store["giveaway:$id:${context.user.id}"] = true
        context.reply("You are in. Good luck!", ephemeral = true)
    }

    @Task
    suspend fun draw(channel: String, id: String, prize: String) {
        val prefix = "giveaway:$id:"
        val entries = store.keys(prefix)
        val winner = entries.randomOrNull()?.removePrefix(prefix)
        client.send(channel, if (winner == null) "Nobody entered for $prize." else "<@$winner> wins **$prize**!")
        entries.forEach(store::remove)
    }
}
```

**설명**: 추첨은 [`@Task`](scheduling.md)라서, 중간에 봇을 다시 켜도 실행됩니다.

## 역할 버튼 {#roles}

**디스코드에서**: `/rolebutton role:@News`를 실행하면 버튼이 올라옵니다. 누를 때마다 역할을 주거나 뺏고, 답은 누른 사람에게만 보입니다.

**준비**: 봇에 **역할 관리** 권한이 필요하고, 봇의 역할이 나눠 주는 역할보다 위에 있어야 합니다.

```kotlin title="Roles.kt"
package mybot

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Ephemeral
import io.github.kiwiwhale.kiwi.discord.annotation.RequirePermission
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.message.message

@Component
class Roles(private val client: DiscordClient) {
    @Command("rolebutton", "A button that gives or takes a role")
    @RequirePermission(Permission.MANAGE_ROLES)
    fun post(role: Role) = message {
        content = "Press to get or drop <@&${role.id}>."
        row { button("role:${role.id}", role.name) }
    }

    @Ephemeral
    @Button("role:{id}")
    suspend fun toggle(context: ComponentContext, id: String): String? {
        val guild = context.guildId ?: return null
        val member = context.member ?: return null
        return if (id in member.roleIds) {
            client.removeRole(guild, context.user.id, id)
            "Removed <@&$id>."
        } else {
            client.addRole(guild, context.user.id, id)
            "You now have <@&$id>."
        }
    }
}
```

**설명**: 역할 id가 버튼 id(`role:{id}`) 안에 들어 있어서 따로 저장할 게 없습니다.

## 직접 돌려 보기

저장소를 받았다면 프로필 하나로 여섯 개를 모두 켤 수 있습니다.

```bash
KIWI_PROFILE=recipes ./gradlew :example:run
```
