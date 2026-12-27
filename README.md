<p align="center">
  <a href="https://kiwiwhale.github.io/kiwi/"><img src="assets/banner.png" alt="kiwi: Discord bots, made simple." width="100%"></a>
</p>

<p align="center">
  <a href="https://github.com/KiwiWhale/kiwi/actions/workflows/ci.yml"><img src="https://github.com/KiwiWhale/kiwi/actions/workflows/ci.yml/badge.svg" alt="build"></a>
  <a href="https://central.sonatype.com/artifact/io.github.kiwiwhale.kiwi/kiwi-core"><img src="https://img.shields.io/maven-central/v/io.github.kiwiwhale.kiwi/kiwi-core?style=flat-square&label=Maven%20Central&labelColor=12343B&color=9BD33F" alt="Maven Central"></a>
  <img src="https://img.shields.io/badge/Kotlin-2.5-9BD33F?style=flat-square&labelColor=12343B&logo=kotlin&logoColor=F4FBE4" alt="Kotlin 2.5">
  <img src="https://img.shields.io/badge/Java-21%2B-9BD33F?style=flat-square&labelColor=12343B&logo=openjdk&logoColor=F4FBE4" alt="Java 21+">
  <img src="https://img.shields.io/badge/Discord_API-v10-9BD33F?style=flat-square&labelColor=12343B&logo=discord&logoColor=F4FBE4" alt="Discord API v10">
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache--2.0-9BD33F?style=flat-square&labelColor=12343B" alt="License Apache-2.0"></a>
</p>

<p align="center">
  <a href="https://kiwiwhale.github.io/kiwi/"><b>Documentation</b></a> &nbsp;·&nbsp;
  <a href="#quick-start">Quick start</a> &nbsp;·&nbsp;
  <a href="#why-kiwi">Why kiwi</a> &nbsp;·&nbsp;
  <a href="#compare">Compare</a> &nbsp;·&nbsp;
  <a href="CHANGELOG.md">Changelog</a> &nbsp;·&nbsp;
  <a href="README.ko.md">한국어</a>
</p>

<br>

<p align="center">A coroutine-native Kotlin framework for Discord bots.<br><b>Write a function. kiwi turns it into a command.</b></p>

<p align="center">
  <img src="assets/flow.svg" alt="A Kotlin function annotated with @Command answers the /work slash command in Discord" width="100%">
</p>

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
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:2.0.0")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:2.0.0")
    testImplementation(kotlin("test"))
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

## Why kiwi

<table>
<tr>
<td width="50%"><b>Functions are commands</b><br>Parameters become options, the return value becomes the reply.</td>
<td width="50%"><b>Nothing to wire</b><br>Dependency injection, config and registration are built in.</td>
</tr>
<tr>
<td><b>Errors you can act on</b><br>A switched-off privileged intent is named before Discord drops you.</td>
<td><b>Testable without a token</b><br>The whole bot runs against a fake Discord.</td>
</tr>
<tr>
<td><b>Act on what you have</b><br><code>message.reply()</code>, <code>channel.send()</code>, <code>member.kick()</code>.</td>
<td><b>Safe by default</b><br>No accidental pings, and exception text never reaches users.</td>
</tr>
</table>

### Buttons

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
    fun count(answer: String) = "$answer: ${store.increment("vote.$answer")}"
}
```

### Forms: a class is the modal

```kotlin
enum class Reason { SPAM, ABUSE, OTHER }

data class Report(
    val title: String,
    @Field("What happened", long = true) val detail: String?,
    val reason: Reason = Reason.OTHER,
    val proof: Attachment?,          // users, roles, channels and files too
)

@Command("report", "Report something")
suspend fun report(context: CommandContext) {
    val report = context.form<Report>("Report") ?: return
    context.reply("Got ${report.title} (${report.reason})", ephemeral = true)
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

### Asking

```kotlin
@Command("wipe", "Delete everything")
@Confirm("Really delete everything?")
fun wipe() = "Gone."

@Command("feedback", "Send feedback")
suspend fun feedback(context: CommandContext) {
    val form = context.awaitModal("Send feedback") { short("title", "Title") } ?: return
    form.reply("Got: ${form.field("title")}")
}
```

### Forums

```kotlin
@Post("workshop")
suspend fun opened(post: ThreadChannel) {
    if (post.forum()!!.openPosts(post.ownerId).size > 2) {
        post.send("You can have two open posts.")
        post.close()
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
| **Guards** | `@RequirePermission` `@RequireRole` `@OwnerOnly` `@Cooldown`, your own with `@Guard` |
| **Discord** | 63 events, forums, threads, moderation, webhooks, AutoMod, message search |
| **Application** | `@Component` `@Config` `@Profile` `@Every` `@Cron`, translations, `Store` |
| **Data** | `kiwi-data` with migrations, or Exposed with HikariCP |
| **Voice** | play, queue, record, Lavalink, worker bots for several channels |
| **Running** | automatic sharding, cache policies, one runnable jar (`shadowJar`) |

## Compare

Checked on 27 December 2026: kiwi 2.0.0, [Kord](https://github.com/kordlib/kord) 0.18.1, [JDA](https://github.com/discord-jda/JDA) 6.8.0.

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

**Pick something else** if you need Java 8 to 20 or years of production use (JDA), or Kotlin on JavaScript (Kord). kiwi is young, has a small community, is unproven on very large bots, and runs its shards in one process.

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

The [`example`](example) bot uses all of it: `./gradlew :example:run`.

## Documentation

<table>
<tr><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/docs/getting-started"><b>Getting started</b></a><br><sub>install and run</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/docs/commands"><b>Commands</b></a><br><sub>options, subcommands</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/docs/components"><b>Components</b></a><br><sub>buttons, modals, layouts</sub></td></tr>
<tr><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/docs/objects"><b>Objects</b></a><br><sub>reply, send, permissions</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/docs/forum"><b>Forums</b></a><br><sub>posts and tags</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/docs/interactive"><b>Asking and waiting</b></a><br><sub>confirm, pages</sub></td></tr>
<tr><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/docs/events"><b>Events</b></a><br><sub>@Subscribe</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/docs/actions"><b>Server management</b></a><br><sub>channels, roles</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/docs/cache"><b>Cache</b></a><br><sub>members, permissions</sub></td></tr>
<tr><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/docs/database"><b>Database</b></a><br><sub>queries, migrations</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/docs/voice"><b>Voice</b></a><br><sub>play and record</sub></td><td width="33%"><a href="https://kiwiwhale.github.io/kiwi/docs/testing"><b>Testing</b></a><br><sub>no token needed</sub></td></tr>
</table>

## Contributing

Issues and pull requests are welcome: see [CONTRIBUTING.md](CONTRIBUTING.md). Releases are described in [PUBLISHING.md](PUBLISHING.md). Video, screen sharing and multi-process sharding are not supported yet.

<p align="center">
  <a href="LICENSE">Apache License 2.0</a><br>
  <sub>Not affiliated with Discord or Spring.</sub>
</p>
