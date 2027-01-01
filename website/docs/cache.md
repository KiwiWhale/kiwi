# What the bot already knows

Discord tells the bot about servers, channels, roles and members as it connects. kiwi keeps that in memory, so
looking it up is instant and costs no request. This page also covers checking permissions.

```kotlin
@Component
class Info(private val bot: DiscordBot) {
    @GuildOnly
    @Command("whois", "Show a member")
    fun whois(context: CommandContext, member: Member): String {
        val guildId = context.guildId!!
        val roles = member.roleIds.mapNotNull { bot.cache.role(guildId, it)?.name }
        val manages = bot.cache.permissions(guildId, member.user.id)?.contains(Permission.MANAGE_GUILD) == true
        return "${member.displayName}: ${roles.joinToString()}" + if (manages) " (manager)" else ""
    }
}
```

| Call | Returns |
|---|---|
| `guilds` `guild(id)` | servers the bot is in |
| `channel(id)` `channels(guildId)` | channels and active threads |
| `role(guildId, id)` `roles(guildId)` | roles, highest first |
| `member(guildId, userId)` `members(guildId)` `user(id)` | cached members |
| `voiceState(guildId, userId)` `voiceMembers(channelId)` | who is in voice |
| `permissions(guildId, userId, channelId)` | effective permissions, with channel overwrites and timeouts |
| `canModerate(guildId, actorId, targetId)` | whether role order allows it |

A lookup returns null when the thing isn't cached.

## Messages

The last 1000 messages the gateway reported are kept, so `message(id)` works and deleted or edited messages can
still be read: `MessageDelete.message`, `MessageUpdate.old`, `MessageBulkDelete.messages`. Change the number with
`messageCacheSize`, or set 0 to keep none. Reading what others write needs the privileged `MESSAGE_CONTENT` intent.
`DiscordClient.message` asks Discord.

## All members

Discord sends only a few members at startup. `loadMembers` fetches the rest and needs the privileged
`GUILD_MEMBERS` intent. Voice states need `GUILD_VOICE_STATES`, presences `GUILD_PRESENCES`.

```kotlin
@Component
class Counter(private val bot: DiscordBot) {
    @GuildOnly
    @Command("bots", "Count the bots")
    suspend fun bots(context: CommandContext): String {
        context.defer()
        val members = bot.loadMembers(context.guildId!!)
        return "${members.count { it.user.bot }} bots"
    }
}

fun main() = kiwi<MyBot> {
    intents += Intent.GUILD_MEMBERS
}
```

## What changed

Update events carry the cached value from before:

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

## What is kept

```kotlin
kiwi<MyBot> {
    cache {
        members = MemberCachePolicy.VOICE or MemberCachePolicy.OWNER
        presences = false
        messages = 0
    }
}
```

The bot itself is always kept.

## Hidden channels

Discord sends channels the bot may not view with their real name and settings removed. `channel()` and `channels()`
leave them out, `hiddenChannels()` lists them (only the id, type, position and category mean anything), and
`Channel.isHidden` tells them apart.

## Finding by name

`cache.channelsNamed(guildId, "general")`, `rolesNamed` and `membersNamed` ignore case and return every match.
