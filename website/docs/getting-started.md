# Getting started

You need JDK 21 or newer.

## 1. Add the dependency

```kotlin title="build.gradle.kts"
repositories {
    mavenCentral()
}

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
```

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

```bash title=".env"
DISCORD_TOKEN=YOUR_TOKEN
DISCORD_DEV_GUILD=YOUR_SERVER_ID
```

Keep this file out of version control. Invite the bot with
the `bot` and `applications.commands` scopes, run it, and type `/ping`.

Using IntelliJ IDEA? The [kiwi plugin](devtools.md#intellij) runs tests from the gutter and finds mistakes as you write.

## Starter template

The `template` folder of the repository is a small project to copy: two commands, a per-server setting, translations
and tests.

## Docker

The [template](https://github.com/KiwiWhale/kiwi/tree/main/template) has a `Dockerfile`:

```bash
docker build -t my-bot .
docker run -d --env-file .env -v my-bot-data:/app/data my-bot
```

The token comes from `.env` when the container starts and is not part of the image. Settings you keep in
`kiwi.properties` are left out too: add them to `.env` as `DISCORD_DEVGUILD=...`, or mount the file at `/app/kiwi.properties`.

## Restart on change

```kotlin title="build.gradle.kts"
runtimeOnly("io.github.kiwiwhale.kiwi:kiwi-devtools:3.3.0")
```

With it, the bot restarts whenever its compiled classes change: build in the IDE (⌘F9 or Ctrl+F9), or leave
`./gradlew -t classes` running next to `./gradlew run`. A change that stops the bot from starting is reported, and the
next one is waited for. It does nothing when run from a jar, or with `kiwi.devtools=false`.
