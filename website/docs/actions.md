# Working with the server

[Managing a server](#actions) · [Working with objects](#objects) · [What the bot already knows](#cache) · [Reading old messages](#search)

## Managing a server {#actions}

Everything a command does to a server goes through `DiscordClient`: timeouts, roles, channels, messages. Ask for it
in any constructor. If you already hold the message or member, you can also [act on it directly](actions.md#objects).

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

### Everything on `DiscordClient`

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

## Working with objects {#objects}

A message can reply to itself, a member can be kicked, a channel can be sent to. You don't have to pass ids and a
client around when you already hold the thing.

### Act on what you have

Messages, channels, members and users can be used directly. kiwi knows which bot the coroutine belongs to.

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

| On | Functions |
|---|---|
| `Message` | `reply` `edit` `delete` `react` `unreact` `pin` `unpin` `startThread` `refresh` |
| `Channel` | `send` `message` `history` `purge` `delete` |
| `Member` | `timeout` `removeTimeout` `kick` `ban` `addRole` `removeRole` `setNickname` `moveTo` |
| `User` | `directMessage` |

They are extension functions in `io.github.kiwiwhale.kiwi.discord.action`, so your IDE adds an import.
If you run several bots in one process and start coroutines yourself, use the `DiscordClient` of the bot you mean.

### What a message holds

`type`, `embeds`, `components` (`allComponents()` flattens the rows), `stickers`, `referencedMessage` for the
message replied to, and `forwarded` for forwarded ones. Text, embeds and components of other people's messages
need the Message Content intent.

### Channel kinds

`TextChannel`, `VoiceChannel`, `ThreadChannel`, `ForumChannel`, `CategoryChannel`, and `MessageChannel` for
anything with a chat. As a command parameter, Discord only offers channels of that kind.

```kotlin
@Command("room", "Describe a voice channel")
fun room(room: VoiceChannel) = "${room.name}: up to ${room.userLimit} people"

@Command("ask", "Open a post in the forum")
suspend fun ask(forum: ForumChannel, title: String): String {
    val post = forum.post(title, "Tell us more here.", "question")
    return "Opened ${post.mention}"
}
```

Elsewhere, use `channel.typed` or `channel.asKind<VoiceChannel>()`. A plain `Channel` works as before.

Discord sends only part of a channel with a command. kiwi fills in the rest from the [cache](actions.md#cache), so limits
and forum tags need the `GUILDS` intent and the channel cache.

### Reordering channels

```kotlin
client.moveChannels(
    guildId,
    listOf(
        ChannelMove(rulesId, position = 0),
        ChannelMove(chatId, parentId = categoryId, syncPermissions = true),
    ),
)
```

### Asking the user

`choose` shows buttons, or a menu past five options. `awaitModal` needs no `@Modal` function: reply with what
it returns, and let the command return nothing.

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

### Permissions

`member.can(Permission.SEND_MESSAGES, channel)` and `member.canModerate(other)` answer from the [cache](actions.md#cache).

### Servers and more

A `Guild` acts on its server: `createChannel`, `createRole`, `members()`, `ban`, `invites()`, `createEmoji`,
`createEvent` and so on. Channels have `edit`, `setPermissions`, `createInvite` and `createWebhook`; messages have
`forward`, `publish` and `clearReactions`; members have `mute`, `deafen` and `setRoles`.

## What the bot already knows {#cache}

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

### Messages

The last 1000 messages the gateway reported are kept, so `message(id)` works and deleted or edited messages can
still be read: `MessageDelete.message`, `MessageUpdate.old`, `MessageBulkDelete.messages`. Change the number with
`messageCacheSize`, or set 0 to keep none. Reading what others write needs the privileged `MESSAGE_CONTENT` intent.
`DiscordClient.message` asks Discord.

### All members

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

### What changed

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

### What is kept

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

### Hidden channels

Discord sends channels the bot may not view with their real name and settings removed. `channel()` and `channels()`
leave them out, `hiddenChannels()` lists them (only the id, type, position and category mean anything), and
`Channel.isHidden` tells them apart.

### Finding by name

`cache.channelsNamed(guildId, "general")`, `rolesNamed` and `membersNamed` ignore case and return every match.

## Reading old messages {#search}

Two ways to get at what was said before your bot looked: **search** finds messages across a server by text, author
or attachment; **history** walks back through one channel.

### Message search

```kotlin
val found = client.searchMessages(guildId) {
    content = "release"
    has += SearchHas.LINK
    authorTypes += SearchAuthor.USER
    after = Instant.now().minus(30, ChronoUnit.DAYS)
}
```

A page holds up to 25 messages, and `searchMessagesFlow` walks through all of them, up to the 10,000 Discord can
reach. It needs `READ_MESSAGE_HISTORY` and the `MESSAGE_CONTENT` intent. While Discord is still indexing a server,
kiwi waits and tries again.

### History and lists

Long lists are a `Flow`, so you take only what you need and kiwi asks for one page at a time.

```kotlin
client.historyFlow(channelId).take(500).collect { }
client.membersFlow(guildId).count()
client.purge(channelId, 300) { it.author?.bot == true }
```

`bansFlow`, `auditLogFlow`, `reactionUsersFlow`, `eventUsersFlow` and `archivedThreadsFlow` work the same way.
`purge` leaves messages older than 14 days, which Discord cannot delete in bulk.
