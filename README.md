<p align="center">
  <img src="assets/banner.svg" alt="kiwi: Discord bots, made simple." width="100%">
</p>

<p align="center">
  <b>English</b> · <a href="README.ko.md">한국어</a> · <a href="https://kiwiwhale.github.io/kiwi/">Documentation</a>
</p>

# kiwi

A coroutine-native Kotlin framework for Discord bots. Spring-style components, one line to start, and its own
gateway and REST client, so no JDA or Kord underneath.

```kotlin
@KiwiApplication
class MyBot

fun main() = kiwi<MyBot>()

@Component
class Commands {
    @Command("ping", "Check that the bot is alive")
    fun ping() = "pong"

    @Command("dice", "Roll a dice")
    fun dice(@Option("Number of sides") sides: Int = 6) = "You rolled ${(1..sides).random()}."
}
```

## Features

- **Commands:** slash commands, subcommands, user and message menus, autocomplete, annotations or DSL
- **Components:** buttons, select menus, modals, custom id parameters such as `kick:{target}`, `@InvokerOnly`
- **Replies:** automatic defer, ephemeral replies, embeds, file uploads, Markdown helpers
- **Guards:** permissions, guild only, per-user cooldown, interceptors
- **Events:** `@Subscribe` with intents added automatically
- **Application:** constructor injection, `@Primary`, configuration binding, `@OnStart`, `@OnStop`, `@Every`
- **Safety:** nobody is pinged by default, errors are not leaked to users, problems are reported at startup
- **Testing:** run your bot without a token or network

## Installation

Requires JDK 21 or newer. Releases are distributed through [JitPack](https://jitpack.io) once a tag is published.

```kotlin
repositories {
    mavenCentral()
    maven("https://jitpack.io")
}

dependencies {
    implementation("com.github.KiwiWhale.kiwi:kiwi-discord:v0.1.0")
    testImplementation("com.github.KiwiWhale.kiwi:kiwi-test:v0.1.0")
}
```

## Run the example

1. Create an application in the [Discord Developer Portal](https://discord.com/developers/applications) and copy
   the bot token.
2. Invite it with the `bot` and `applications.commands` scopes.
3. Copy `kiwi.properties.example` to `kiwi.properties` and fill it in, or set `DISCORD_TOKEN`.
4. Run `./gradlew :example:run`.

Set `discord.devGuild` while developing so that command changes show up immediately.

> Registration replaces the application's command list with the commands declared in your code.

## Modules

| Module | Contents |
|---|---|
| `kiwi-core` | Application, dependency injection, configuration, scheduling |
| `kiwi-discord` | Gateway, REST, commands, components, events |
| `kiwi-test` | `kiwiTest` and a fake Discord |
| `example` | A complete bot |

## Not supported yet

Voice, Components V2 layouts, and most cache or management endpoints. Use `DiscordClient.request`
for endpoints without a helper.

## License

[Apache License 2.0](LICENSE)
