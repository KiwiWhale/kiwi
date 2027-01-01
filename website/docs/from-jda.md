---
id: from-jda
title: Coming from JDA
---

For people who have written a bot with JDA and want to know where everything went.

## What changes

| JDA | kiwi |
|---|---|
| `ListenerAdapter` | functions in a `@Component` |
| `updateCommands()` | done at startup |
| `.queue()`, `.complete()` | `suspend` functions |
| `deferReply()` | automatic after 2 seconds |
| `GatewayIntent` | taken from what you subscribe to, except message content |

## Starting the bot

```kotlin
// JDA
JDABuilder.createDefault(token)
    .addEventListeners(new MyListener())
    .build()
    .updateCommands()
    .addCommands(Commands.slash("ping", "Check that the bot is alive"))
    .queue();
```

```kotlin
// kiwi
@KiwiApplication
class MyBot

fun main() = kiwi<MyBot>()

@Component
class PingCommands {
    @Command("ping", "Check that the bot is alive")
    fun ping() = "pong"
}
```

The token comes from `DISCORD_TOKEN`, `.env` or `kiwi.properties`.

## Options and replies

```java
// JDA
@Override
public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
    if (!event.getName().equals("greet")) return;
    User user = event.getOption("user", OptionMapping::getAsUser);
    event.reply("Hello " + user.getAsMention()).setEphemeral(true).queue();
}
```

```kotlin
// kiwi
@Ephemeral
@Command("greet", "Say hello")
fun greet(@Option("Who") user: User) = "Hello <@${user.id}>"
```

The return value is the reply. The parameter's name and type become the option, and a nullable or defaulted one is optional.

## Slow commands

```java
// JDA
event.deferReply().queue();
event.getHook().sendMessage(slowAnswer()).queue();
```

```kotlin
// kiwi
@Command("report", "Build a report")
suspend fun report(): String = slowAnswer()
```

## Buttons

```java
// JDA
event.reply("Ready?").addActionRow(Button.success("yes", "Yes")).queue();

@Override
public void onButtonInteraction(ButtonInteractionEvent event) {
    if (event.getComponentId().equals("yes")) event.editMessage("Go!").queue();
}
```

```kotlin
// kiwi
@Command("ready", "Ask if you are ready")
fun ready() = message {
    content = "Ready?"
    row { button("yes", "Yes", ButtonStyle.SUCCESS) }
}

@Button("yes")
suspend fun yes(context: ComponentContext) = context.update { content = "Go!" }
```

## Events

```java
// JDA: also enable GUILD_MEMBERS on the builder
@Override
public void onGuildMemberJoin(GuildMemberJoinEvent event) {
    event.getGuild().addRoleToMember(event.getMember(), role).queue();
}
```

```kotlin
// kiwi: the intent is turned on for you
@Subscribe
suspend fun joined(event: MemberJoin) {
    client.addRole(event.guildId, event.member.user.id, roleId)
}
```

## Sending messages

```java
// JDA
channel.sendMessage("Saved").queue(
    message -> message.delete().queueAfter(5, TimeUnit.SECONDS));
```

```kotlin
// kiwi
client.send(channelId, "Saved").deleteAfter(5.seconds)
```

## Other things you may look for

| JDA | kiwi |
|---|---|
| `replyModal` | [`awaitModal`, forms](components.md#forms) |
| `EventWaiter` (JDA-Utilities) | `awaitComponent`, `awaitMessage`, `ask` |
| `DefaultMemberPermissions` | `@RequirePermission` |
| `AudioSendHandler`, LavaPlayer | [voice](voice), [Lavalink](voice.md#music) |
| `AudioReceiveHandler` | `connection.audio`, `record`, `recordAll` |
| `ShardManager` | [scaling](scaling) |

## What kiwi does not have

Received audio stays Opus encoded. There is no decoded PCM and no mixing of speakers, which JDA's `AudioReceiveHandler` offers. If your bot processes samples, stay with JDA for that part or decode the Opus frames yourself.
