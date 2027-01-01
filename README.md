<p align="center">
  <a href="https://kiwiwhale.github.io/kiwi/"><img src="assets/banner.png" alt="kiwi: Discord bots, made simple." width="100%"></a>
</p>

<p align="center">
  <a href="https://central.sonatype.com/artifact/io.github.kiwiwhale.kiwi/kiwi-core"><img src="https://img.shields.io/maven-central/v/io.github.kiwiwhale.kiwi/kiwi-core?style=flat-square&labelColor=12343B&label=Maven%20Central&color=9BD33F" alt="Maven Central"></a>
  <a href="https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework"><img src="https://img.shields.io/jetbrains/plugin/v/37965?style=flat-square&labelColor=12343B&label=IntelliJ%20plugin&color=9BD33F" alt="IntelliJ plugin"></a>
  <a href="https://github.com/KiwiWhale/kiwi/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/KiwiWhale/kiwi/ci.yml?branch=main&style=flat-square&labelColor=12343B&label=build" alt="build"></a>
</p>

<p align="center">A coroutine-native Kotlin framework for Discord bots, on its own gateway and REST client.<br><b>You write types and functions. kiwi does the wiring.</b></p>

<p align="center">
  <a href="https://kiwiwhale.github.io/kiwi/"><b>Documentation</b></a> &nbsp;&nbsp;
  <a href="#quick-start"><b>Quick start</b></a> &nbsp;&nbsp;
  <a href="https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework"><b>IDE plugin</b></a> &nbsp;&nbsp;
  <a href="#compare"><b>Compare</b></a> &nbsp;&nbsp;
  <a href="README.ko.md"><b>한국어</b></a>
</p>

<p align="center"><sub>Kotlin 2.5 · Java 21+ · Discord API v10 · Apache-2.0</sub></p>

<p align="center">
  <img src="assets/demo.gif" alt="Illustration: a Kotlin command returning a Flow edits its Discord reply" width="100%">
</p>

- **One function, one feature.** Annotate it and it is a command, a button, a panel or a task. Nothing to register.
- **The type is the screen.** Parameters become options and a data class becomes a modal.
- **Carries on after a restart.** Tasks, panels, settings and remembered answers are saved.
- **Waiting is ordinary code.** Confirm, ask, stream a `Flow` into a reply, cancel with `@Timeout`.
- **Tested without Discord.** A fake Discord and a test library come with it.

## Features

| Area | What you get |
|---|---|
| **Commands** | slash, user and message menus, text commands, DSL, autocomplete, `/help` |
| **Interactions** | buttons, menus, modals, polls, `confirm` `paginate` `choose` `awaitModal` |
| **Forms** | a data class as a modal, `@Placeholder` `@Default` `@Options` `@Remember`, your own `@Variable` |
| **Guards** | `@RequirePermission` `@RequireRole` `@OwnerOnly` `@Cooldown` `@SameVoice` `@Timeout` `@Lock`, your own with `@Guard` |
| **Discord** | 63 events, forums, threads, moderation, webhooks, AutoMod, message search |
| **Application** | `@Component` `@Config` `@Profile` `@Every` `@Cron`, translations, `Store` |
| **Data** | `kiwi-data` with migrations, or Exposed with HikariCP |
| **Voice** | play, queue, record, Lavalink, resume after a restart, worker bots for several channels |
| **Running** | sharding over one or several processes, `/health` and `/metrics`, a file or database store, one runnable jar |
| **Developing** | own test library, restart on change (`kiwi-devtools`), [IntelliJ plugin](https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework) |

## Quick start

**1.** Add kiwi (Java 21 or newer).

```kotlin
// build.gradle.kts
plugins {
    kotlin("jvm") version "2.5.0"
    application
}

repositories { mavenCentral() }

dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:3.3.0")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:3.3.0")
}

// kiwi's own test runner: ./gradlew test, or ./gradlew test -Pfilter=ping
val kiwiTest = tasks.register<JavaExec>("kiwiTest") {
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("io.github.kiwiwhale.kiwi.check.Runner")
    args(sourceSets.test.get().output.classesDirs.asPath)
    providers.gradleProperty("filter").orNull?.let { args("--filter", it) }
}
tasks.test {
    dependsOn(kiwiTest)
    enabled = false // remove for kotlin.test
}

application { mainClass.set("mybot.MyBotKt") }
```

**2.** Write a command.

```kotlin
// src/main/kotlin/mybot/MyBot.kt
package mybot

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.kiwi

@KiwiApplication
class MyBot

fun main() {
    kiwi<MyBot>()
}

@Component
class Commands {
    @Command("ping", "Check that the bot is alive")
    fun ping() = "pong"
}
```

**3.** Put your token in `.env` and run `./gradlew run`.

```bash
DISCORD_TOKEN=YOUR_TOKEN
DISCORD_DEV_GUILD=YOUR_SERVER_ID
```

Open the invite link printed in the log and type `/ping`. To start from a ready project, copy [`template`](template).

> [!NOTE]
> Keep `.env` out of git. Registration **replaces** the bot's command list with the commands in your code.

## Tour

### A class is the modal

```kotlin
enum class Reason { SPAM, ABUSE, OTHER }

@Remember
data class Report(
    @Placeholder("In one line") val title: String,
    @Default("{name}") val writer: String,
    @Options("rooms") val room: String,
    val reason: Reason = Reason.OTHER,
)

@Component
class Reports {
    @Options("rooms")
    fun rooms() = listOf("lobby", "games")

    @Command("report", "Report something")
    suspend fun report(context: CommandContext) {
        val report = context.form<Report>("Report") ?: return
        context.reply("${report.title} (${report.room})", ephemeral = true)
    }
}
```

### Buttons that carry values

```kotlin
data class Vote(val topic: String, val agree: Boolean)

@Component
class Votes {
    @Command("vote", "Ask for a yes or no")
    fun vote(topic: String) = message {
        content = topic
        row {
            button(Vote(topic.take(50), agree = true), "Yes", ButtonStyle.SUCCESS)
            button(Vote(topic.take(50), agree = false), "No", ButtonStyle.DANGER)
        }
    }

    @Button
    suspend fun voted(context: ComponentContext, vote: Vote) =
        context.reply("${vote.topic}: ${vote.agree}", ephemeral = true)
}
```

### A message that stays current

```kotlin
@Component
class Board(private val bot: DiscordBot) {
    @Panel("status", every = "1m")
    fun status() = embed {
        title = "Status"
        field("Servers", "${bot.guildCount}", inline = true)
    }
}

@Component
class BoardCommands(private val panels: Panels) {
    @Ephemeral
    @Command("board", "Put the status panel here")
    suspend fun board(context: CommandContext): String {
        panels.show("status", context.channelId!!)
        return "Done"
    }
}
```

### Later, even after a restart

```kotlin
@Component
class Reminders(private val client: DiscordClient, private val tasks: Tasks) {
    @Command("remind", "Remind me later")
    fun remind(context: CommandContext, hours: Int, text: String): String {
        tasks.after(hours.hours, ::deliver, context.user.id, text)
        return "I'll remind you in $hours hour(s)."
    }

    @Task
    suspend fun deliver(userId: String, text: String) {
        client.directMessage(userId, text)
    }
}
```

### Tests

```kotlin
class PingTest {
    @Test
    fun `answers ping`() = kiwiTest<MyBot> {
        assertEquals("pong", slash("ping").content)
    }
}

// or as blocks
val pingTests = botTests<MyBot>("ping") {
    test("answers pong") { slash("ping") shouldReply "pong" }
}
```

### Your own variables

```kotlin
@Component
class Wallet(private val store: Store) {
    @Variable("coins")
    fun coins(user: User) = store.getInt("coins.${user.id}")

    @Command("wallet", "Show my coins")
    suspend fun wallet(context: CommandContext) = context.fill("{name} has {coins} coins")
}
```

### Components V2 layouts

<p align="center">
  <img src="assets/components.svg" alt="Diagram of a container holding text, separators, a section, a gallery, a select menu and buttons" width="100%">
</p>

`container` `section` `text` `gallery` `separator` `fileCard` `collapsible` `overflow`. A message using them cannot also have `content` or embeds.

### Coroutines

```kotlin
@Command("build", "Run the build")
@Timeout("1m")
@Lock
fun build(): Flow<String> = flow {
    emit("Compiling…")      // the reply
    compile()
    emit("Testing…")        // edits it
    test()
    emit("Done ✅")
}
```

Components can also ask for a `CoroutineScope` that is cancelled when the bot stops.

### Small things

```kotlin
// resources/emojis/play.png is already an emoji of your bot
button("play", "Play", emoji = emojis.of("play"))

live.show("player:$guildId", channelId, panel)          // one message, edited
client.send(channelId, notice).deleteAfter(6.seconds)
store.save("party.$guildId", party)                     // a data class under a key
quietly("Cleaning up") { client.delete(channelId, id) }
```

### Music

```kotlin
@Command("radio", "Play a link or a search")
suspend fun radio(context: CommandContext, query: String): String {
    val player = lavalink.join(context) ?: return "Join a voice channel first."
    val track = lavalink.load("ytsearch:$query").first ?: return "Nothing found."
    player.play(track)
    return "Queued: ${track.title}"
}
```

`kiwi-lavalink` uses a [Lavalink](https://lavalink.dev) server. `kiwi-voice` plays through the bot itself (Java 22+, ffmpeg, libdave). Use one of the two in a server.

## Built with kiwi

[**kiwi-music**](https://github.com/KiwiWhale/kiwi-music): a self-hosted music bot with a player panel, queue and lyrics. A good place to read a whole kiwi bot.

## IDE plugin

[**Kiwi Bot Framework**](https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework) on the JetBrains Marketplace, for IntelliJ IDEA 2025.1 or newer.
In the IDE: **Settings → Plugins → Marketplace**, search for `Kiwi Bot Framework` and install.

| | |
|---|---|
| **Run tests** | ▶ beside each test, to run or debug only that one |
| **See the connections** | from commands, buttons, events and components to where they are used, and a Kiwi tool window |
| **Catch mistakes** | refused command names, unanswered buttons, missing translations, broken schedules, with quick fixes |
| **Write less** | completion for settings and translation keys, file and live templates, a new bot from the menu |

[Guide](https://kiwiwhale.github.io/kiwi/docs/devtools#intellij) · [Source](kiwi-intellij)

## Compare

Checked on 27 December 2026: kiwi 3.0.0, [Kord](https://github.com/kordlib/kord) 0.18.1, [JDA](https://github.com/discord-jda/JDA) 6.8.0.

| | kiwi | Kord | JDA |
|---|:-:|:-:|:-:|
| Language | Kotlin | Kotlin | Java |
| License | Apache-2.0 | MIT | Apache-2.0 |
| Runs on | JVM 21+ | JVM, JS | Java 8+ |
| Coroutines | built in | built in | with jda-ktx |
| Commands | annotations or DSL | with Kord Extensions | builders and listeners |
| Dependency injection and config | built in | — | — |
| Test kit with a fake Discord | built in | — | — |
| Voice | Java 22+ | experimental | with a DAVE library |
| Music queue | built in or Lavalink | — | third-party |
| Obfuscated channels | yes | snapshot builds | since 6.7.0 |
| Message search | yes | — | since 6.5.0 |
| Track record | new | established | longest and widest |

<sub>"—": the project does not list it as its own feature; a separate library may cover it.</sub>

**Pick something else** if you need Java 8 to 20 or years of production use (JDA), or Kotlin on JavaScript (Kord). kiwi is young, has a small community and is unproven on very large bots.

## Modules

| Module | For |
|---|---|
| [`kiwi-core`](kiwi-core) | application, dependency injection, config, scheduling, store |
| [`kiwi-discord`](kiwi-discord) | gateway, REST, commands, components, events |
| [`kiwi-data`](kiwi-data) | database and migrations |
| [`kiwi-exposed`](kiwi-exposed) | Exposed DSL and DAO with HikariCP |
| [`kiwi-voice`](kiwi-voice) | voice playback and recording, Java 22+ |
| [`kiwi-lavalink`](kiwi-lavalink) | music through a Lavalink server |
| [`kiwi-dashboard`](kiwi-dashboard) | per-server settings in a web page |
| [`kiwi-test`](kiwi-test) | tests against a fake Discord |
| [`kiwi-check`](kiwi-check) | kiwi's own test library: `@Test`, test blocks and a runner |
| [`kiwi-devtools`](kiwi-devtools) | restarts the bot after a build while developing |

The [`example`](example) bot uses all of it: `./gradlew :example:run`.

## Documentation

[Getting started](https://kiwiwhale.github.io/kiwi/docs/getting-started) · [Philosophy](https://kiwiwhale.github.io/kiwi/docs/why#philosophy) · [Commands](https://kiwiwhale.github.io/kiwi/docs/commands) · [Forms](https://kiwiwhale.github.io/kiwi/docs/components#forms) · [Variables](https://kiwiwhale.github.io/kiwi/docs/messages#variables) · [Panels](https://kiwiwhale.github.io/kiwi/docs/panels) · [Testing](https://kiwiwhale.github.io/kiwi/docs/testing) · [Examples](https://kiwiwhale.github.io/kiwi/#examples) · [API](https://kiwiwhale.github.io/kiwi/api/)

## Contributing

Issues and pull requests are welcome: see [CONTRIBUTING.md](CONTRIBUTING.md). Releases are described in [PUBLISHING.md](PUBLISHING.md). Questions and ideas go to [Discussions](https://github.com/KiwiWhale/kiwi/discussions). Video and screen sharing are not supported yet.

## Star history

<a href="https://www.star-history.com/?repos=kiwiwhale%2Fkiwi&type=date&legend=top-left">
 <picture>
   <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=kiwiwhale/kiwi&type=date&theme=dark&legend=top-left" />
   <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=kiwiwhale/kiwi&type=date&legend=top-left" />
   <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=kiwiwhale/kiwi&type=date&legend=top-left" />
 </picture>
</a>

<p align="center">
  <a href="LICENSE">Apache License 2.0</a><br>
  <sub>Not affiliated with Discord or Spring.</sub>
</p>
