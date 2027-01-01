---
id: from-jda
title: JDA에서 옮기기
---

JDA로 봇을 만들어 본 사람이, 쓰던 기능이 kiwi에서는 어디에 있는지 찾기 위한 문서입니다.

## 달라지는 점

| JDA | kiwi |
|---|---|
| `ListenerAdapter` | `@Component` 안의 함수 |
| `updateCommands()` | 시작할 때 자동 등록 |
| `.queue()`, `.complete()` | `suspend` 함수 |
| `deferReply()` | 2초가 지나면 자동 |
| `GatewayIntent` | 구독하는 것에 맞춰 설정 (메시지 내용은 직접 추가) |

## 봇 시작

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

토큰은 `DISCORD_TOKEN`, `.env`, `kiwi.properties`에서 읽습니다.

## 옵션과 답장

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

반환값이 답장입니다. 매개변수의 이름과 타입이 옵션이 되고, nullable이거나 기본값이 있으면 선택 옵션입니다.

## 오래 걸리는 명령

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

## 버튼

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

## 이벤트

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

## 메시지 보내기

```java
// JDA
channel.sendMessage("Saved").queue(
    message -> message.delete().queueAfter(5, TimeUnit.SECONDS));
```

```kotlin
// kiwi
client.send(channelId, "Saved").deleteAfter(5.seconds)
```

## 그 밖에 찾을 만한 것

| JDA | kiwi |
|---|---|
| `replyModal` | [`awaitModal`, 폼](components.md#forms) |
| `EventWaiter` (JDA-Utilities) | `awaitComponent`, `awaitMessage`, `ask` |
| `DefaultMemberPermissions` | `@RequirePermission` |
| `AudioSendHandler`, LavaPlayer | [음성](voice), [Lavalink](voice.md#music) |
| `AudioReceiveHandler` | `connection.audio`, `record`, `recordAll` |
| `ShardManager` | [확장](scaling) |

## kiwi에 없는 것

받은 음성은 Opus 상태 그대로입니다. JDA의 `AudioReceiveHandler`가 주는 PCM 디코딩과 여러 사람 음성 합치기는 없습니다. 샘플을 직접 다루는 봇이라면 그 부분은 JDA를 쓰거나 Opus를 직접 디코딩해야 합니다.
