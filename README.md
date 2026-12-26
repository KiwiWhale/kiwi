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
  <a href="#why-kiwi">Why kiwi</a> ·
  <a href="#compare">Compare</a> ·
  <a href="#quick-start">Quick start</a> ·
  <a href="#music">Music</a> ·
  <a href="CHANGELOG.md">Changelog</a>
</p>

<p align="center"><b>English</b> · <a href="README.ko.md">한국어</a></p>

---

**kiwi** is a coroutine-native Kotlin framework for Discord bots. A command is a function: its parameters are the options, its return value is the reply, and the framework creates, connects and registers the rest.

```kotlin
@Component
class Commands(private val store: Store) {
    @Command("work", "Earn coins")
    @Cooldown(seconds = 60)
    fun work(context: CommandContext) = "${store.increment("coins.${context.user.id}", 10)} coins"
}
```

## Why kiwi

The parts you would otherwise build yourself are already there.

### It tells you what is wrong before Discord drops you

A privileged intent that is switched off normally shows up as close code 4014. kiwi checks before connecting and names the switch:

```text
Switch these on before the bot can connect:
  - Server Members Intent (for GUILD_MEMBERS)
https://discord.com/developers/applications/<your id>/bot  ->  Privileged Gateway Intents
```

### One annotation asks "are you sure?"

```kotlin
@Command("wipe", "Delete everything")
@Confirm("Really delete everything?", yes = "Delete")
fun wipe() = "Gone."
```

Only the caller can press the buttons, and the function runs only if they agree.

### The whole bot runs in a unit test

```kotlin
@Test
fun ping() = kiwiTest<MyBot> {
    assertEquals("pong", slash("ping").content)
}
```

No token, no network: slash commands, buttons, modals and events against a fake Discord.

### And the rest

- **Restarts skip registration** when the global commands have not changed.
- **Requests are checked against Discord's OpenAPI description** in kiwi's own tests.
- **Act on objects** with `message.reply()` or `channel.send()`, and take a `VoiceChannel` as a command option.
- **Forums** with `@Post`, and `context.choose` or `context.awaitModal` to ask without extra handlers.
- **Music, database and translations** are modules of the same project, wired by dependency injection.
- **Safe by default:** nobody is pinged by accident, and exception text never reaches users.

## Compare

Checked on 27 December 2026 against kiwi 1.1.0, [Kord](https://github.com/kordlib/kord) 0.18.1 and [JDA](https://github.com/discord-jda/JDA) 6.8.0.

| | kiwi | Kord | JDA |
|---|---|---|---|
| Written in | Kotlin | Kotlin | Java |
| License | Apache-2.0 | MIT | Apache-2.0 |
| Runs on | JVM 21+ | JVM and JS | Java 8+ |
| Coroutines | built in | built in | with jda-ktx |
| Command framework | built in: annotations or DSL | with Kord Extensions | builders and listeners |
| Dependency injection and config | built in | — | — |
| Test kit with a fake Discord | built in | — | — |
| Voice | `kiwi-voice`, Java 22+ | experimental | with a DAVE library |
| Music queue | built in, or `kiwi-lavalink` | — | third-party libraries |
| Hidden (obfuscated) channels | yes | snapshot builds | yes, since 6.7.0 |
| Message search | yes | — | yes, since 6.5.0 |
| Track record | new | established | the longest and widest |

"—" means the project does not list it as its own feature; a separate library may cover it.

**Pick something else when** you need Java 8 to 20 or years of production use and answers online (JDA), or Kotlin on JavaScript and close access to the raw API (Kord). kiwi is young, has a small community, has not been proven on very large bots, and runs its shards in one process.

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
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:1.1.0")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:1.1.0")
    testImplementation(kotlin("test"))
}

application {
    mainClass.set("mybot.MyBotKt")
}
```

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

`.env`

```bash
DISCORD_TOKEN=YOUR_TOKEN
DISCORD_DEV_GUILD=YOUR_SERVER_ID
```

Run `./gradlew run`, open the invite link printed in the log, and type `/ping`. If it stops with `Cannot register commands`, the bot is not in that server yet: invite it and run again. Keep `.env` out of git. Other settings go in `kiwi.properties`.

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

  Discord bots, made simple.   v1.1.0 · Java 25

INFO  kiwi.discord - Invite the bot: https://discord.com/oauth2/authorize?client_id=...
INFO  kiwi.discord - Registered 28 command(s) globally
INFO  example - Logged in as kiwi
INFO  kiwi - ExampleBot started in 475 ms (12 components)
```

</details>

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
| Confirmation | `@Confirm` on a command |
| Music | `connection.player`, `Lavalink` (`kiwi-voice`, `kiwi-lavalink`) |
| Search and history | `searchMessages`, `historyFlow`, `purge`, `membersFlow` |
| Waiting and streams | `awaitMessage`, `awaitReaction`, `bot.events<E>()` as a `Flow` |
| Cache policy and hidden channels | `cache { }`, `MemberCachePolicy`, `cache.hiddenChannels` |
| Testing | `kiwiTest` `FakeDiscord` |

To start a bot, copy the [`template`](template) folder.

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

## Music

`kiwi-voice` plays through the bot itself (Java 22+, ffmpeg and libdave):

```kotlin
@Component
class Music(private val voice: Voice) {
    @GuildOnly
    @Command("play", "Play a local file")
    suspend fun play(context: CommandContext): String {
        val connection = voice.join(context) ?: return "Join a voice channel first."
        connection.player.play(Track.file(Path.of("sounds/song.mp3")))
        return "Queued."
    }
}
```

`kiwi-lavalink` hands the work to a [Lavalink](https://lavalink.dev) server:

```kotlin
@Component
class Radio(private val lavalink: Lavalink) {
    @GuildOnly
    @Command("radio", "Play from a link or a search")
    suspend fun radio(context: CommandContext, query: String): String {
        val player = lavalink.join(context) ?: return "Join a voice channel first."
        val track = lavalink.load("ytsearch:$query").first ?: return "Nothing found."
        player.play(track)
        return "Queued ${track.title}."
    }
}
```

Both have a queue, skip, pause, seek, volume, loop and player events. YouTube search needs the source plugin on your Lavalink server. Use one of the two in a server, not both.

## Modules

| Module | Role |
|---|---|
| [`kiwi-core`](kiwi-core) | Application, dependency injection, configuration, scheduling, store |
| [`kiwi-discord`](kiwi-discord) | Gateway, REST, commands, components, events |
| [`kiwi-data`](kiwi-data) | Database and migrations |
| [`kiwi-exposed`](kiwi-exposed) | Exposed DSL and DAO with HikariCP |
| [`kiwi-voice`](kiwi-voice) | Voice playback and recording, Java 22+ |
| [`kiwi-lavalink`](kiwi-lavalink) | Music through a Lavalink server |
| [`kiwi-test`](kiwi-test) | Tests against a fake Discord |
| [`example`](example) | A complete bot |

Run the example with `./gradlew :example:run`, or build one runnable jar with `./gradlew :example:shadowJar` and start it with `java -jar target/example-1.1.0-all.jar`. `./gradlew build` puts the jars in `target/`.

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
