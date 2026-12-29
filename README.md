<p align="center">
  <a href="https://kiwiwhale.github.io/kiwi/"><img src="assets/banner.png" alt="kiwi: Discord bots, made simple." width="100%"></a>
</p>

<p align="center">
  <a href="https://github.com/KiwiWhale/kiwi/actions/workflows/ci.yml"><img src="https://github.com/KiwiWhale/kiwi/actions/workflows/ci.yml/badge.svg" alt="build"></a>
  <a href="https://central.sonatype.com/artifact/io.github.kiwiwhale.kiwi/kiwi-core"><img src="https://img.shields.io/maven-central/v/io.github.kiwiwhale.kiwi/kiwi-core?style=flat-square&label=Maven%20Central&labelColor=12343B&color=9BD33F" alt="Maven Central"></a>
  <img src="https://img.shields.io/badge/Kotlin-2.5-9BD33F?style=flat-square&labelColor=12343B&logo=kotlin&logoColor=F4FBE4" alt="Kotlin 2.5">
  <img src="https://img.shields.io/badge/Java-21%2B-9BD33F?style=flat-square&labelColor=12343B&logo=openjdk&logoColor=F4FBE4" alt="Java 21+">
  <img src="https://img.shields.io/badge/Discord_API-v10-9BD33F?style=flat-square&labelColor=12343B&logo=discord&logoColor=F4FBE4" alt="Discord API v10">
  <a href="https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework"><img src="https://img.shields.io/jetbrains/plugin/v/37965?style=flat-square&label=IntelliJ%20plugin&labelColor=12343B&color=9BD33F&logo=intellijidea&logoColor=F4FBE4" alt="IntelliJ plugin"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache--2.0-9BD33F?style=flat-square&labelColor=12343B" alt="License Apache-2.0"></a>
</p>

<p align="center">
  <a href="https://kiwiwhale.github.io/kiwi/"><b>Documentation</b></a> &nbsp;·&nbsp;
  <a href="#philosophy">Philosophy</a> &nbsp;·&nbsp;
  <a href="#quick-start">Quick start</a> &nbsp;·&nbsp;
  <a href="#compare">Compare</a> &nbsp;·&nbsp;
  <a href="https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework">IntelliJ plugin</a> &nbsp;·&nbsp;
  <a href="CHANGELOG.md">Changelog</a> &nbsp;·&nbsp;
  <a href="README.ko.md">한국어</a>
</p>

<br>

<p align="center">A coroutine-native Kotlin framework for Discord bots.<br><b>You write types and functions. kiwi does the wiring.</b></p>

<p align="center">
  <img src="assets/flow.svg" alt="A Kotlin function annotated with @Command answers the /work slash command in Discord" width="100%">
</p>

## Philosophy

| | Rule | What it means |
|:-:|---|---|
| 1 | **A function is a feature** | Annotate a function and it is a command, a button, a panel or a task. There is nothing to register. |
| 2 | **The type is the screen** | Parameters become options and a data class becomes a modal. You describe the data, not the Discord JSON. |
| 3 | **One noun per name** | `@Command`, `@Panel`, `@Task`, `@Variable`. If you can say what it is, you can guess its name. |
| 4 | **It carries on after a restart** | Tasks, panels, server settings and remembered form answers are saved without extra work. |
| 5 | **Fail early, in words** | A wrong declaration or a switched-off intent is reported with what to change, as soon as kiwi can see it. |
| 6 | **Safe unless you say otherwise** | Nobody is pinged by accident, exception text stays in the log, and what users type is never filled with variables. |

## Fast

**Fast to write. Fast to start.** One annotated function is a feature, and `kiwiTest` tries it without a token or a
connection. This is how long the [example bot](example) took to log in to Discord with 35 commands registered:

| | Three starts |
|---|---|
| `./gradlew :example:run` | 1.83 s, 1.69 s, 1.64 s |
| `java -jar` | 1.75 s, 1.63 s, 1.65 s |

Measured on a MacBook Pro with Java 25, from kiwi's own `started in` line, so Gradle's build time is not in it. Your
machine and network will give other numbers.

## Quick start

**1.** Add kiwi.

```kotlin
// build.gradle.kts
plugins {
    kotlin("jvm") version "2.5.0"
    application
}

repositories { mavenCentral() }

dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:3.0.0")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:3.0.0")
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

@KiwiApplication
class MyBot

fun main() = kiwi<MyBot>()

@Component
class Commands {
    @Command("ping", "Check that the bot is alive")
    fun ping() = "pong"
}
```

**3.** Put your token in `.env`, then run `./gradlew run`.

```bash
DISCORD_TOKEN=YOUR_TOKEN
DISCORD_DEV_GUILD=YOUR_SERVER_ID
```

Open the invite link printed in the log and type `/ping`. Or copy the [`template`](template) folder and start from there.

> [!NOTE]
> Keep `.env` out of git. Registration **replaces** the bot's command list with the commands in your code.

## A tour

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

### Panels: a message that stays current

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
@Test
fun ping() = kiwiTest<MyBot> {
    assertEquals("pong", slash("ping").content)
}
```

<details>
<summary><b>Components V2 layouts</b></summary>
<br>

<p align="center">
  <img src="assets/components.svg" alt="Diagram of a container holding text, separators, a section, a gallery, a select menu and buttons" width="100%">
</p>

`container` `section` `text` `gallery` `separator` `fileCard`. A message using them cannot also have `content` or embeds.

</details>

<details>
<summary><b>Music</b></summary>
<br>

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

</details>

## Features

| Area | What you get |
|---|---|
| **Commands** | slash, user and message menus, text commands, DSL, autocomplete, `/help` |
| **Interactions** | buttons, menus, modals, polls, `confirm` `paginate` `choose` `awaitModal` |
| **Forms** | a data class as a modal, `@Placeholder` `@Default` `@Options` `@Remember`, your own `@Variable` |
| **Guards** | `@RequirePermission` `@RequireRole` `@OwnerOnly` `@Cooldown`, your own with `@Guard` |
| **Discord** | 63 events, forums, threads, moderation, webhooks, AutoMod, message search |
| **Application** | `@Component` `@Config` `@Profile` `@Every` `@Cron`, translations, `Store` |
| **Data** | `kiwi-data` with migrations, or Exposed with HikariCP |
| **Voice** | play, queue, record, Lavalink, worker bots for several channels |
| **Running** | sharding over one or several processes, `/health` and `/metrics`, a file or database store, one runnable jar |
| **Developing** | own test library, restart on change (`kiwi-devtools`), [IntelliJ plugin](https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework) |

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
| [`kiwi-test`](kiwi-test) | tests against a fake Discord |
| [`kiwi-check`](kiwi-check) | kiwi's own test library: `@Test`, test blocks and a runner |
| [`kiwi-devtools`](kiwi-devtools) | restarts the bot after a build while developing |

The [`example`](example) bot uses all of it: `./gradlew :example:run`.

## IDE plugin

[**Kiwi Bot Framework**](https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework) on the JetBrains Marketplace, for IntelliJ IDEA 2026.3 or newer.
In the IDE: **Settings → Plugins → Marketplace**, search for `Kiwi Bot Framework` and install.

| | |
|---|---|
| **Run tests** | ▶ beside each test, to run or debug only that one |
| **See the connections** | from commands, buttons, events and components to where they are used, and a Kiwi tool window |
| **Catch mistakes** | refused command names, unanswered buttons, missing translations, broken schedules, with quick fixes |
| **Write less** | completion for settings and translation keys, file and live templates, a new bot from the menu |

[Guide](https://kiwiwhale.github.io/kiwi/docs/intellij) · [Source](kiwi-intellij)

## Documentation

[Getting started](https://kiwiwhale.github.io/kiwi/docs/getting-started) · [Philosophy](https://kiwiwhale.github.io/kiwi/docs/philosophy) · [Commands](https://kiwiwhale.github.io/kiwi/docs/commands) · [Forms](https://kiwiwhale.github.io/kiwi/docs/forms) · [Variables](https://kiwiwhale.github.io/kiwi/docs/variables) · [Panels](https://kiwiwhale.github.io/kiwi/docs/panels) · [Testing](https://kiwiwhale.github.io/kiwi/docs/testing) · [Examples](https://kiwiwhale.github.io/kiwi/examples)

## Contributing

Issues and pull requests are welcome: see [CONTRIBUTING.md](CONTRIBUTING.md). Releases are described in [PUBLISHING.md](PUBLISHING.md). Video and screen sharing are not supported yet.

<p align="center">
  <a href="LICENSE">Apache License 2.0</a><br>
  <sub>Not affiliated with Discord or Spring.</sub>
</p>
