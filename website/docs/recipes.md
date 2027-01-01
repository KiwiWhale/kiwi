# Recipes

Examples to copy and use. Put a file into your bot's package and fix the `package` line. All six live in the `example` module of the repository, with tests.

## Welcome messages {#welcome}

**In Discord**: A manager runs `/welcome channel:#general message:Hi {user}, read the rules!`. The next person to join is greeted in that channel.

**Before you start**: Turn on **Server Members Intent** in the Developer Portal, under **Bot**. The bot tells you if you forget.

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

**How it works**: The channel and text are saved per server with [`updateSettings`](store.md#settings), so they survive a restart.

## Ticket system {#tickets}

**In Discord**: `/tickets` posts a message with an **Open a ticket** button. Pressing it makes a private thread for that person, with a **Close** button that archives and locks it.

**Before you start**: Give the bot **Create Private Threads**, **Send Messages in Threads** and **Manage Threads** in that channel. Staff see private threads with **Manage Threads**.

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

**How it works**: `@Cooldown(60)` stops one person opening a pile of tickets.

## Levels and XP {#levels}

**In Discord**: Chatting earns 10 XP, at most once a minute, and the bot announces each new level. `/rank` shows yours and `/leaderboard` the top ten.

**Before you start**: Nothing to switch on: it counts messages without reading them.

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

**How it works**: XP lives in [`Store`](store.md). `keys(prefix)` lists the members of one server. For a big server, move it to a [database](store.md#database).

## Daily reward {#daily}

**In Discord**: `/daily` gives 100 coins. Running it again the same day answers with the time left.

**Before you start**: Nothing.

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

**How it works**: `@Cooldown` counts in seconds. Cooldowns are kept in memory, so they start over when the bot restarts: save the date in `Store` if that matters.

## Giveaway {#giveaway}

**In Discord**: `/giveaway prize:A hat minutes:60` posts an **Enter** button. An hour later the bot draws one of the people who pressed it.

**Before you start**: Nothing.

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

**How it works**: The draw is a [`@Task`](scheduling.md): it still happens if the bot restarts in between.

## Role buttons {#roles}

**In Discord**: `/rolebutton role:@News` posts a button. Each press gives the role or takes it back, and only the person who pressed sees the answer.

**Before you start**: The bot needs **Manage Roles**, and its own role must be above the role it hands out.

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

**How it works**: The role id travels inside the button id, `role:{id}`, so nothing has to be saved.

## Try them all

With the repository cloned, one profile turns all six on.

```bash
KIWI_PROFILE=recipes ./gradlew :example:run
```
