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
| `if (event.getName().equals(…))` | one annotated function per command |
| `.queue()`, `.complete()` | `suspend` functions |
| `deferReply()` | automatic after 2 seconds |
| `GatewayIntent` | taken from what you subscribe to, except message content |
| fields and `static` singletons | constructor parameters |

## Move over in this order {#order}

1. Start a kiwi project from [the template](first-bot.md) and reuse your token in `.env`.
2. Move one command at a time: the `if` branch of your listener becomes a function.
3. Move buttons, menus and modals. Keep the same custom ids, so buttons already posted keep working.
4. Move events and scheduled work.
5. Add a [test](testing.md) for each command, then stop the JDA bot and start this one.

Both bots can be in one server while you move, if the new one uses its own test application.

## Starting the bot {#start}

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

The token comes from `DISCORD_TOKEN`, `.env` or `kiwi.properties`.

## Options and replies {#options}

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

The return value is the reply. The parameter's name and type become the option, and a nullable or defaulted one is optional.

## Choices and autocomplete {#choices}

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

An `enum class` parameter gives its values as choices too.

## Slow commands {#slow}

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

After 2 seconds without an answer, kiwi defers for you.

## Buttons {#buttons}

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

A button id may hold values: `@Button("ticket:{id}")`.

## Select menus {#menus}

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

## Modals {#modals}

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

The question and the answer stay in one function. For separate handlers, use `showModal` and `@Modal`.

## Embeds {#embeds}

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

## Permissions and cooldowns {#rules}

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

## Moderation {#moderation}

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

`client.ban` and `client.kick` work the same way.

## Events {#events}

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

The intent is turned on in code for you. Privileged ones still need the switch in the Developer Portal.

## Sending messages {#sending}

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

## Scheduled work {#schedules}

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

For one-off work that survives a restart, use [`@Task`](scheduling.md).

## Errors {#errors}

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

One handler covers every command that throws it.

## Keeping data {#state}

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

[`Store`](store.md) survives restarts. There is SQL and Exposed for more.

## Testing {#testing}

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

The whole bot runs against a fake Discord, with no token. See [Testing](testing.md).

## Other things you may look for {#others}

| JDA | kiwi |
|---|---|
| `replyModal` | [`awaitModal`, forms](components.md#forms) |
| `EventWaiter` (JDA-Utilities) | `awaitComponent`, `awaitMessage`, `ask` |
| `AudioSendHandler`, LavaPlayer | [voice](voice.md), [Lavalink](voice.md#music) |
| `AudioReceiveHandler` | `connection.audio`, `record`, `recordAll` |
| `ShardManager` | [scaling](scaling.md) |
| `Webhook`, `ThreadChannel`, forum posts | [the server](actions.md), [forum](forum.md) |

## What kiwi does not have {#missing}

Received audio stays Opus encoded. There is no decoded PCM and no mixing of speakers, which JDA's `AudioReceiveHandler` offers. If your bot processes samples, stay with JDA for that part or decode the Opus frames yourself.
