# Getting started

You need JDK 21 or newer.

## 1. Add the dependency

```kotlin title="build.gradle.kts"
repositories {
    mavenCentral()
}

dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:1.0.0")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:1.0.0")
}
```

The coordinates work once 1.0.0 is released on Maven Central.

## 2. Write the bot

```kotlin title="src/main/kotlin/com/example/bot/MyBot.kt"
package com.example.bot

@KiwiApplication
class MyBot

fun main() = kiwi<MyBot>()

@Component
class Commands {
    @Command("ping", "Check that the bot is alive")
    fun ping() = "pong"
}
```

`kiwi` scans the package of the application class, so put your components in that package or below it.

## 3. Configure and run

```properties title="kiwi.properties"
discord.token=YOUR_TOKEN
discord.devGuild=YOUR_SERVER_ID
```

Keep this file out of version control, or use the `DISCORD_TOKEN` environment variable instead. Invite the bot with
the `bot` and `applications.commands` scopes, run it, and type `/ping`.

## Starter template

The `template` folder of the repository is a small project to copy: two commands, a per-server setting, translations
and tests.
