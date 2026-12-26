<p align="center">
  <a href="https://kiwiwhale.github.io/kiwi/"><img src="assets/banner.png" alt="kiwi: Discord bots, made simple." width="100%"></a>
</p>

<p align="center">
  <a href="https://github.com/KiwiWhale/kiwi/actions/workflows/ci.yml"><img src="https://github.com/KiwiWhale/kiwi/actions/workflows/ci.yml/badge.svg" alt="build"></a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Kotlin-2.5-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin 2.5">
  <img src="https://img.shields.io/badge/Java-21%2B-f89820?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21+">
  <img src="https://img.shields.io/badge/Discord_API-v10-5865F2?style=for-the-badge&logo=discord&logoColor=white" alt="Discord API v10">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache--2.0-6db33f?style=for-the-badge" alt="License Apache-2.0"></a>
  <a href="https://central.sonatype.com/artifact/io.github.kiwiwhale.kiwi/kiwi-core"><img src="https://img.shields.io/maven-central/v/io.github.kiwiwhale.kiwi/kiwi-core?style=for-the-badge&label=Maven%20Central" alt="Maven Central"></a>
</p>

<p align="center">
  <a href="https://kiwiwhale.github.io/kiwi/">Documentation</a> ·
  <a href="#quick-start">Quick start</a> ·
  <a href="#components">Components</a> ·
  <a href="#more-examples">More examples</a> ·
  <a href="CHANGELOG.md">Changelog</a>
</p>

<p align="center"><b>English</b> · <a href="README.ko.md">한국어</a></p>

---

**kiwi** is a Spring-style Kotlin framework for Discord bots. Write classes, add annotations, and let the framework create, connect and register them.

<table>
<tr>
<td width="33%" valign="top">
<h3 align="center">Annotations</h3>
<p align="center">Commands, buttons and events are plain functions with an annotation.</p>
</td>
<td width="33%" valign="top">
<h3 align="center">One line to start</h3>
<p align="center"><code>kiwi&lt;MyBot&gt;()</code> scans, wires, registers and connects.</p>
</td>
<td width="33%" valign="top">
<h3 align="center">Every component</h3>
<p align="center">Buttons, select menus, modals and Components V2 layouts.</p>
</td>
</tr>
<tr>
<td width="33%" valign="top">
<h3 align="center">Own client</h3>
<p align="center">Its own gateway and REST client. No JDA or Kord underneath.</p>
</td>
<td width="33%" valign="top">
<h3 align="center">Safe by default</h3>
<p align="center">Nobody is pinged by accident and errors never reach users.</p>
</td>
<td width="33%" valign="top">
<h3 align="center">Testable</h3>
<p align="center">Run the whole bot in a test, without a token or network.</p>
</td>
</tr>
</table>

## Features

| Feature | Annotations and API |
|---|---|
| Dependency injection | `@Component` `@Bean` `@Config` `@Profile` `@Primary` |
| Lifecycle and scheduling | `@OnStart` `@OnStop` `@Every` `@Cron` `@EventListener` |
| Commands | `@Command` `@UserCommand` `@MessageCommand` or DSL, `/help` |
| Options | `@Option` `@Range` `@Length` `@Choices` `@Autocomplete` |
| Components | `@Button` `@Select` `@Modal`, rows and menus, emojis, polls, selects and files in modals |
| Layouts (Components V2) | `container` `section` `text` `gallery` `separator` `fileCard` |
| Dialogs | `confirm` `paginate` `awaitComponent` `awaitEvent` |
| Guards | `@RequirePermission` `@RequireBotPermission` `@RequireRole` `@GuildOnly` `@OwnerOnly` `@InvokerOnly` `@Cooldown`, your own with `@Guard` |
| Text commands | `@TextCommand`, any prefix |
| Direct messages | `context.dm()` `context.askDm()` |
| Server settings | `context.settings<T>()` `context.updateSettings<T>()` |
| Cache and permissions | `bot.cache` `loadMembers` `permissions` `canModerate` |
| Reach | `@Localized` `@UserInstall` `@ChannelTypes`, automatic sharding |
| Events | `@Subscribe`, 63 typed events, intents added automatically |
| Server management | `DiscordClient`: messages, channels, threads, roles, moderation, webhooks, emojis, stickers, soundboard, events, AutoMod, invites |
| Errors | `@ExceptionHandler` `onError` |
| Translations | `context.t()`, `lang/ko.properties` |
| Saved data | `Store` |
| Database | `Database`, transactions, migrations (`kiwi-data`) |
| Exposed | DSL and DAO with HikariCP: SQLite, PostgreSQL, MySQL, MariaDB, H2, tables created by `@Table` (`kiwi-exposed`) |
| Voice | join, play, queue, record, end-to-end encrypted (`kiwi-voice`) |
| Worker bots | one jar, several bot accounts, one per voice channel (`discord.workers`) |
| Testing | `kiwiTest` `FakeDiscord` |

To start a bot, copy the [`template`](template) folder.

## Quick start

`build.gradle.kts`

```kotlin
plugins {
    kotlin("jvm") version "2.5.0"
    application
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:1.0.0")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:1.0.0")
    testImplementation(kotlin("test"))
}

application {
    mainClass.set("mybot.MyBotKt")
}
```

> The coordinates work once 1.0.0 is released on Maven Central. Until then, run `./gradlew publishToMavenLocal` in this repository, add `mavenLocal()`, and use `io.github.kiwiwhale.kiwi:kiwi-discord:1.0.0`.

`src/main/kotlin/mybot/MyBot.kt`

```kotlin
package mybot

@KiwiApplication
class MyBot

fun main() = kiwi<MyBot>()

@Component
class Commands {
    @Command("ping", "Check that the bot is alive")
    fun ping() = "pong"
}
```

`kiwi.properties`

```properties
discord.token=YOUR_TOKEN
discord.devGuild=YOUR_SERVER_ID
```

Run `./gradlew run`, open the invite link printed in the log, and type `/ping`. If it stops with `Cannot register commands`, the bot is not in that server yet: invite it and run again. Keep `kiwi.properties` out of git, or use the `DISCORD_TOKEN` environment variable.

> Registration **replaces** the application's command list with the commands in your code.

<details>
<summary><b>Startup log of the example bot</b></summary>
<br>

```text
  ██   ██   ██████   ██      ██   ██████
  ██  ██      ██     ██      ██     ██
  █████       ██     ██  ██  ██     ██
  ██  ██      ██     ██ ████ ██     ██
  ██   ██   ██████    ███  ███    ██████

  Discord bots, made simple.   v1.0.0 · Java 25

INFO  kiwi.discord - Invite the bot: https://discord.com/oauth2/authorize?client_id=...
INFO  kiwi.discord - Registered 28 command(s) globally
INFO  example - Logged in as kiwi
INFO  kiwi - ExampleBot started in 475 ms (12 components)
```

</details>

## Components

Lay a message out with containers, sections and galleries, and handle clicks with `@Button` and `@Select`.

<p align="center">
  <img src="assets/components.svg" alt="Diagram of a container holding text, separators, a section, a gallery, a select menu and buttons" width="100%">
</p>

<p align="center"><sub>A diagram of the layout. Discord draws it in its own style.</sub></p>

```kotlin
private const val IMAGES = "https://example.com"

@Component
class Status {
    @Command("status", "Server status")
    fun status() = message {
        container(accent = Colors.KIWI) {
            text("## Server status\nEverything is running.")
            separator()
            section("**Season 3 has started**\nJoin before Friday to get the early bird badge.", thumbnail = "$IMAGES/kiwi.png")
            separator()
            gallery("$IMAGES/1.png", "$IMAGES/2.png", "$IMAGES/3.png")
            stringSelect("region", placeholder = "Choose your region") {
                option("asia", "Asia")
                option("europe", "Europe")
            }
            row {
                button("join", "Join", ButtonStyle.SUCCESS)
                button("rules", "Rules", ButtonStyle.SECONDARY)
                button("leave", "Leave", ButtonStyle.DANGER)
            }
        }
    }

    @Button("join")
    fun join() = "Welcome!"
}
```

A message that uses `container`, `section`, `text`, `gallery`, `separator` or `fileCard` cannot also have `content` or embeds; use `text()`.

### Buttons with values

```kotlin
@Component
class Vote(private val store: Store) {
    @Command("vote", "Start a vote")
    fun vote(topic: String) = message {
        content = topic
        row {
            button("vote:yes", "Yes", ButtonStyle.SUCCESS)
            button("vote:no", "No", ButtonStyle.DANGER)
        }
    }

    @Button("vote:{answer}")
    fun count(answer: String) = message {
        content = "$answer: ${store.increment("vote.$answer")}"
        ephemeral = true
    }
}
```

### Select menus and modals

```kotlin
@Component
class Tickets {
    @Command("ticket", "Open a ticket")
    fun ticket() = message {
        stringSelect("kind", placeholder = "What is it about?") {
            option("bug", "Bug")
            option("idea", "Idea")
        }
    }

    @Select("kind")
    suspend fun kind(context: ComponentContext, values: List<String>) =
        context.showModal("ticket:${values.first()}", "New ticket") {
            short("title", "Title")
            paragraph("body", "Details", required = false)
        }

    @Ephemeral
    @Modal("ticket:{kind}")
    fun submit(kind: String, title: String, body: String?) = "Created a $kind ticket: $title"
}
```

## More examples

Click to open.

<details>
<summary><b>Option rules, subcommands and user menus</b></summary>
<br>

```kotlin
@Component
class Tools {
    @Command("roll", "Roll dice")
    fun roll(@Range(min = 1, max = 10) count: Int = 1) = List(count) { (1..6).random() }.joinToString()

    @Command("tag add", "Add a tag")
    fun addTag(
        @Length(min = 2, max = 30) name: String,
        @Choices("public", "private") scope: String = "public",
    ) = "$name ($scope)"

    @UserCommand("Wave")
    fun wave(user: User) = "👋 ${user.mention}"
}
```

</details>

<details>
<summary><b>Confirmations and pages</b></summary>
<br>

Only the person who ran the command can press these buttons.

```kotlin
@Component
class Dialogs {
    @Command("reset", "Reset your data")
    suspend fun reset(context: CommandContext) {
        if (!context.confirm("Really reset?")) return
        context.reply("Done.")
    }

    @Command("rules", "Server rules")
    suspend fun rules(context: CommandContext) = context.paginate(
        listOf(embed { title = "1. Be kind" }, embed { title = "2. No spam" }),
    )
}
```

</details>

<details>
<summary><b>Events</b></summary>
<br>

`MemberJoin` needs the Server Members intent, enabled in the Developer Portal.

```kotlin
@Component
class Welcome(private val client: DiscordClient) {
    @Subscribe
    suspend fun joined(event: MemberJoin) {
        client.send("CHANNEL_ID", "Welcome ${event.member.displayName}!")
    }
}
```

</details>

<details>
<summary><b>Moderation</b></summary>
<br>

```kotlin
@Component
class Moderation(private val client: DiscordClient) {
    @GuildOnly
    @Ephemeral
    @RequirePermission(Permission.MODERATE_MEMBERS)
    @RequireBotPermission(Permission.MODERATE_MEMBERS)
    @Command("mute", "Time a member out")
    suspend fun mute(context: CommandContext, member: Member, @Range(min = 1, max = 1440) minutes: Int): String {
        client.timeout(context.guildId!!, member.user.id, minutes.minutes)
        return "${member.displayName} is muted for $minutes minutes."
    }
}
```

</details>

<details>
<summary><b>Saved data and scheduled tasks</b></summary>
<br>

`Store` is a small file in `data/`. Use a database for large data.

```kotlin
@Component
class Coins(private val store: Store, private val bot: DiscordBot) {
    @Command("work", "Earn coins")
    fun work(context: CommandContext) = "${store.increment("coins.${context.user.id}", 10)} coins"

    @Every("10m")
    suspend fun status() = bot.presence("${bot.guildCount} servers", ActivityType.WATCHING)
}
```

</details>

<details>
<summary><b>Cache and permissions</b></summary>
<br>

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

</details>

<details>
<summary><b>Webhooks</b></summary>
<br>

A webhook URL is a secret; read it from configuration (`NEWS_WEBHOOK`).

```kotlin
@Config("news")
data class NewsConfig(val webhook: String)

@Component
class News(private val client: DiscordClient, private val config: NewsConfig) {
    @OnStart
    suspend fun announce() {
        client.send(Webhook.fromUrl(config.webhook), "The bot is up.", username = "kiwi news")
    }
}
```

</details>

<details>
<summary><b>Testing</b></summary>
<br>

No token or network is needed.

```kotlin
class BotTest {
    @Test
    fun ping() = kiwiTest<MyBot> {
        assertEquals("pong", slash("ping").content)
    }
}
```

</details>

## Modules

| Module | Role |
|---|---|
| [`kiwi-core`](kiwi-core) | Application, dependency injection, configuration, scheduling, store |
| [`kiwi-discord`](kiwi-discord) | Gateway, REST, commands, components, events |
| [`kiwi-data`](kiwi-data) | Database and migrations |
| [`kiwi-exposed`](kiwi-exposed) | Exposed DSL and DAO with HikariCP |
| [`kiwi-voice`](kiwi-voice) | Voice playback and recording, Java 22+ |
| [`kiwi-test`](kiwi-test) | Tests against a fake Discord |
| [`example`](example) | A complete bot |

Run the example with `./gradlew :example:run`. `./gradlew build` puts the jars in `target/`.

## Documentation

| Page | What is in it |
|---|---|
| [Getting started](https://kiwiwhale.github.io/kiwi/docs/getting-started) | Install and run your first bot |
| [Commands](https://kiwiwhale.github.io/kiwi/docs/commands) | Slash commands, options, subcommands |
| [Components](https://kiwiwhale.github.io/kiwi/docs/components) | Buttons, menus, modals, layouts |
| [Asking and waiting](https://kiwiwhale.github.io/kiwi/docs/interactive) | Confirmations, pages, waiting |
| [Managing the server](https://kiwiwhale.github.io/kiwi/docs/actions) | Moderation, channels, webhooks |
| [Cache and permissions](https://kiwiwhale.github.io/kiwi/docs/cache) | Servers, channels, members, permissions |
| [Voice](https://kiwiwhale.github.io/kiwi/docs/voice) | Playing, recording, libdave setup |
| [Worker bots](https://kiwiwhale.github.io/kiwi/docs/workers) | Several voice channels at once from one jar |
| [Database](https://kiwiwhale.github.io/kiwi/docs/database) | Queries, transactions, migrations |
| [Testing](https://kiwiwhale.github.io/kiwi/docs/testing) | Testing without Discord |

## Not supported yet

Video and screen sharing, and shards spread over several processes. Use `DiscordClient.request` for endpoints without a helper.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md). Releases are described in [PUBLISHING.md](PUBLISHING.md).

## License

[Apache License 2.0](LICENSE)

---

<p align="center"><sub>Not affiliated with Discord or Spring.</sub></p>
