# Getting started

You need JDK 21 or newer.

## 1. Add the dependency

```kotlin title="build.gradle.kts"
repositories {
    mavenCentral()
    maven("https://jitpack.io")
}

dependencies {
    implementation("com.github.KiwiWhale.kiwi:kiwi-discord:v0.1.0")
    testImplementation("com.github.KiwiWhale.kiwi:kiwi-test:v0.1.0")
}
```

The coordinates work after the `v0.1.0` tag is published.

## 2. Write the bot

```kotlin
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
