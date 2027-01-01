# Working with objects

A message can reply to itself, a member can be kicked, a channel can be sent to. You don't have to pass ids and a
client around when you already hold the thing.

## Act on what you have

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

## What a message holds

`type`, `embeds`, `components` (`allComponents()` flattens the rows), `stickers`, `referencedMessage` for the
message replied to, and `forwarded` for forwarded ones. Text, embeds and components of other people's messages
need the Message Content intent.

## Channel kinds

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

Discord sends only part of a channel with a command. kiwi fills in the rest from the [cache](cache.md), so limits
and forum tags need the `GUILDS` intent and the channel cache.

## Reordering channels

```kotlin
client.moveChannels(
    guildId,
    listOf(
        ChannelMove(rulesId, position = 0),
        ChannelMove(chatId, parentId = categoryId, syncPermissions = true),
    ),
)
```

## Asking the user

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

## Permissions

`member.can(Permission.SEND_MESSAGES, channel)` and `member.canModerate(other)` answer from the [cache](cache.md).

## Servers and more

A `Guild` acts on its server: `createChannel`, `createRole`, `members()`, `ban`, `invites()`, `createEmoji`,
`createEvent` and so on. Channels have `edit`, `setPermissions`, `createInvite` and `createWebhook`; messages have
`forward`, `publish` and `clearReactions`; members have `mute`, `deafen` and `setRoles`.
