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
| `if (event.getName().equals(…))` | 명령마다 함수 하나 |
| `.queue()`, `.complete()` | `suspend` 함수 |
| `deferReply()` | 2초가 지나면 자동 |
| `GatewayIntent` | 구독하는 것에 맞춰 설정 (메시지 내용은 직접 추가) |
| fields and `static` singletons | 생성자 매개변수로 주입 |

## 옮기는 순서 {#order}

1. [첫 봇 만들기](first-bot.md)의 템플릿으로 프로젝트를 만들고 토큰은 `.env`에 그대로 씁니다.
2. 명령을 하나씩 옮깁니다. 리스너의 `if` 한 갈래가 함수 하나가 됩니다.
3. 버튼, 선택 메뉴, 모달을 옮깁니다. custom id를 그대로 두면 이미 올린 버튼도 계속 동작합니다.
4. 이벤트와 예약 작업을 옮깁니다.
5. 명령마다 [테스트](testing.md)를 붙인 뒤, JDA 봇을 끄고 새 봇을 켭니다.

새 봇에 테스트용 애플리케이션을 따로 쓰면, 옮기는 동안 두 봇을 한 서버에 둘 수 있습니다.

## 봇 시작 {#start}

```java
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

## 옵션과 답장 {#options}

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
@Component
class Greetings {
    @Ephemeral
    @Command("greet", "Say hello")
    fun greet(@Option("Who") user: User) = "Hello <@${user.id}>"
}
```

반환값이 답장입니다. 매개변수의 이름과 타입이 옵션이 되고, nullable이거나 기본값이 있으면 선택 옵션입니다.

## 선택지와 자동 완성 {#choices}

```java
// JDA
OptionData size = new OptionData(OptionType.STRING, "size", "Size", true)
    .addChoice("small", "small")
    .addChoice("large", "large");
OptionData fruit = new OptionData(OptionType.STRING, "fruit", "Fruit", true, true);

@Override
public void onCommandAutoCompleteInteraction(CommandAutoCompleteInteractionEvent event) {
    String typed = event.getFocusedOption().getValue();
    event.replyChoiceStrings(fruits.stream().filter(f -> f.startsWith(typed)).toList()).queue();
}
```

```kotlin
// kiwi
@Component
class Orders {
    private val fruits = listOf("apple", "banana", "kiwi")

    @Command("order", "Order a drink")
    fun order(@Choices("small", "large") size: String, fruit: String) = "$size $fruit juice"

    @Autocomplete("order", "fruit")
    fun suggest(input: String) = fruits.filter { it.startsWith(input) }
}
```

매개변수를 `enum class`로 써도 값들이 선택지가 됩니다.

## 오래 걸리는 명령 {#slow}

```java
// JDA
event.deferReply().queue();
event.getHook().sendMessage(slowAnswer()).queue();
```

```kotlin
// kiwi
@Component
class Reports {
    @Command("report", "Build a report")
    suspend fun report(): String {
        delay(10.seconds)
        return "Done."
    }
}
```

2초 안에 답이 없으면 kiwi가 대신 defer합니다.

## 버튼 {#buttons}

```java
// JDA
event.reply("Ready?")
    .addComponents(ActionRow.of(Button.success("yes", "Yes")))
    .queue();

@Override
public void onButtonInteraction(ButtonInteractionEvent event) {
    if (event.getComponentId().equals("yes")) event.editMessage("Go!").queue();
}
```

```kotlin
// kiwi
@Component
class Ready {
    @Command("ready", "Ask if you are ready")
    fun ready() = message {
        content = "Ready?"
        row { button("yes", "Yes", ButtonStyle.SUCCESS) }
    }

    @Button("yes")
    suspend fun yes(context: ComponentContext) = context.update { content = "Go!" }
}
```

버튼 id에 값을 담을 수 있습니다: `@Button("ticket:{id}")`.

## 선택 메뉴 {#menus}

```java
// JDA
StringSelectMenu menu = StringSelectMenu.create("color")
    .addOption("Green", "green")
    .addOption("Brown", "brown")
    .build();
event.reply("Which color?").addComponents(ActionRow.of(menu)).queue();

@Override
public void onStringSelectInteraction(StringSelectInteractionEvent event) {
    if (event.getComponentId().equals("color")) event.reply(event.getValues().get(0)).queue();
}
```

```kotlin
// kiwi
@Component
class Colors {
    @Command("color", "Pick a color")
    fun color() = message {
        content = "Which color?"
        stringSelect("color") {
            option("green", "Green")
            option("brown", "Brown")
        }
    }

    @Select("color")
    fun chosen(values: List<String>) = values.first()
}
```

## 모달 {#modals}

```java
// JDA
TextInput title = TextInput.create("title", TextInputStyle.SHORT).build();
event.replyModal(Modal.create("feedback", "Feedback")
    .addComponents(Label.of("Title", title))
    .build()).queue();

@Override
public void onModalInteraction(ModalInteractionEvent event) {
    if (event.getModalId().equals("feedback"))
        event.reply(event.getValue("title").getAsString()).queue();
}
```

```kotlin
// kiwi
data class Feedback(val title: String)

@Component
class FeedbackCommands {
    @Command("feedback", "Send feedback")
    suspend fun feedback(context: CommandContext) {
        val feedback = context.form<Feedback>("Feedback") ?: return
        context.reply("Thanks: ${feedback.title}")
    }
}
```

묻는 곳과 받는 곳이 한 함수에 있습니다. 나눠 쓰고 싶으면 `showModal`과 `@Modal`을 쓰세요.

## 임베드 {#embeds}

```java
// JDA
MessageEmbed embed = new EmbedBuilder()
    .setTitle("Status")
    .setColor(0x9BD33F)
    .addField("Servers", "12", true)
    .build();
event.replyEmbeds(embed).queue();
```

```kotlin
// kiwi
@Component
class Status {
    @Command("status", "How the bot is doing")
    fun status() = embed {
        title = "Status"
        color = 0x9BD33F
        field("Servers", "12", inline = true)
    }
}
```

## 권한과 쿨다운 {#rules}

```java
// JDA
Commands.slash("clear", "Delete messages")
    .setDefaultPermissions(DefaultMemberPermissions.enabledFor(Permission.MESSAGE_MANAGE))
    .setContexts(InteractionContextType.GUILD);

// cooldowns: your own Map<userId, timestamp>
```

```kotlin
// kiwi
@Component
class Cleanup(private val client: DiscordClient) {
    @GuildOnly
    @RequirePermission(Permission.MANAGE_MESSAGES)
    @Cooldown(30)
    @Command("clear", "Delete messages")
    suspend fun clear(context: CommandContext, @Range(min = 1, max = 100) count: Int): String {
        val deleted = client.purge(context.channelId!!, count)
        return "Deleted $deleted."
    }
}
```

## 관리 {#moderation}

```java
// JDA
guild.ban(user, 1, TimeUnit.DAYS).reason("spam").queue();
guild.timeoutFor(user, Duration.ofMinutes(10)).queue();
```

```kotlin
// kiwi
@Component
class Moderation(private val client: DiscordClient) {
    @RequirePermission(Permission.MODERATE_MEMBERS)
    @Command("mute", "Time someone out")
    suspend fun mute(context: CommandContext, user: User): String {
        client.timeout(context.guildId!!, user.id, 10.minutes, reason = "spam")
        return "Muted <@${user.id}> for 10 minutes."
    }
}
```

`client.ban`, `client.kick`도 같은 방식입니다.

## 이벤트 {#events}

```java
// JDA
// also enable GUILD_MEMBERS on the builder
@Override
public void onGuildMemberJoin(GuildMemberJoinEvent event) {
    event.getGuild().addRoleToMember(event.getMember(), role).queue();
}
```

```kotlin
// kiwi
@Component
class AutoRole(private val client: DiscordClient) {
    @Subscribe
    suspend fun joined(event: MemberJoin) {
        client.addRole(event.guildId, event.member.user.id, "123456789012345678")
    }
}
```

인텐트는 코드에서 알아서 켭니다. 특권 인텐트는 Developer Portal의 스위치도 켜야 합니다.

## 메시지 보내기 {#sending}

```java
// JDA
channel.sendMessage("Saved").queue(
    message -> message.delete().queueAfter(5, TimeUnit.SECONDS));
```

```kotlin
// kiwi
@Component
class Notices(private val client: DiscordClient) {
    suspend fun saved(channelId: String) {
        client.send(channelId, "Saved").deleteAfter(5.seconds)
    }
}
```

## 예약 작업 {#schedules}

```java
// JDA
ScheduledExecutorService pool = Executors.newSingleThreadScheduledExecutor();
pool.scheduleAtFixedRate(() -> refresh(), 0, 10, TimeUnit.MINUTES);
```

```kotlin
// kiwi
@Component
class Refresh {
    @Every("10m")
    suspend fun refresh() {
    }

    @Cron("0 9 * * *", zone = "Asia/Seoul")
    suspend fun morning() {
    }
}
```

다시 켜도 남는 한 번짜리 예약은 [`@Task`](scheduling.md)를 쓰세요.

## 에러 처리 {#errors}

```java
// JDA
try {
    buy(event);
} catch (NotEnoughCoins e) {
    event.reply("You need " + e.price + " coins.").setEphemeral(true).queue();
}
```

```kotlin
// kiwi
class NotEnoughCoins(val price: Int) : RuntimeException()

@Component
class ShopErrors {
    @ExceptionHandler
    fun broke(error: NotEnoughCoins) = "You need ${error.price} coins."
}
```

이 예외를 던지는 모든 명령을 함수 하나가 처리합니다.

## 값 저장 {#state}

```java
// JDA
// your own database or file
Map<String, Integer> points = new ConcurrentHashMap<>();
```

```kotlin
// kiwi
@Component
class Points(private val store: Store) {
    @Command("work", "Earn points")
    fun work(context: CommandContext) = "Total: ${store.increment("points.${context.user.id}", 10)}"
}
```

[`Store`](store.md)는 다시 켜도 남습니다. 더 필요하면 SQL과 Exposed가 있습니다.

## 테스트 {#testing}

```java
// JDA
// mock SlashCommandInteractionEvent, ReplyCallbackAction, ...
```

```kotlin
// kiwi
class PingTest {
    @Test
    fun `answers ping`() = kiwiTest<MyBot> {
        assertEquals("pong", slash("ping").content)
    }
}
```

봇 전체가 토큰 없이 가짜 Discord에서 실행됩니다. [테스트](testing.md)를 보세요.

## 그 밖에 찾을 만한 것 {#others}

| JDA | kiwi |
|---|---|
| `replyModal` | [`awaitModal`, forms](components.md#forms) |
| `EventWaiter` (JDA-Utilities) | `awaitComponent`, `awaitMessage`, `ask` |
| `AudioSendHandler`, LavaPlayer | [voice](voice.md), [Lavalink](voice.md#music) |
| `AudioReceiveHandler` | `connection.audio`, `record`, `recordAll` |
| `ShardManager` | [scaling](scaling.md) |
| `Webhook`, `ThreadChannel`, forum posts | [the server](actions.md), [forum](forum.md) |

## kiwi에 없는 것 {#missing}

받은 음성은 Opus로 인코딩된 상태입니다. JDA의 `AudioReceiveHandler`와 달리 디코딩된 PCM이나 말하는 사람들의 믹싱은 없습니다. 샘플을 직접 다루는 봇이라면 그 부분은 JDA를 쓰거나 Opus 프레임을 직접 디코딩해야 합니다.
