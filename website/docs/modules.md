# Modules

Start with `kiwi-discord` and add a line when you need more.

| Module | What it does | Needs | Guide |
|---|---|---|---|
| `kiwi-discord` | Commands, components, events and the Discord API. Brings kiwi-core with it. | Java 21 | [Read](commands.md) |
| `kiwi-data` | SQL over JDBC with transactions and migrations. | Java 21 | [Read](store.md#database) |
| `kiwi-exposed` | Exposed DSL and DAO with a HikariCP pool. | Java 21 | [Read](exposed.md) |
| `kiwi-dashboard` | A web page where server managers edit the settings. | Java 21 | [Read](dashboard.md) |
| `kiwi-voice` | The bot plays and records audio itself. | Java 22, libdave | [Read](voice.md) |
| `kiwi-lavalink` | Music through a Lavalink server. | Lavalink 4 | [Read](voice.md#music) |
| `kiwi-devtools` | Restarts the bot after a build. | Java 21 | [Read](devtools.md) |
| `kiwi-test` | Runs your handlers without Discord. | Java 21 | [Read](testing.md) |

## Add them

Keep the lines you need.

```kotlin title="build.gradle.kts"
repositories {
    mavenCentral()
}

dependencies {
    implementation("io.github.kiwiwhale.kiwi:kiwi-discord:3.3.0")
    implementation("io.github.kiwiwhale.kiwi:kiwi-data:3.3.0")
    implementation("io.github.kiwiwhale.kiwi:kiwi-exposed:3.3.0")
    implementation("io.github.kiwiwhale.kiwi:kiwi-dashboard:3.3.0")
    implementation("io.github.kiwiwhale.kiwi:kiwi-voice:3.3.0")
    implementation("io.github.kiwiwhale.kiwi:kiwi-lavalink:3.3.0")
    runtimeOnly("io.github.kiwiwhale.kiwi:kiwi-devtools:3.3.0")
    testImplementation("io.github.kiwiwhale.kiwi:kiwi-test:3.3.0")
}
```

## IntelliJ plugin

Not a library but a plugin for the IDE. See [Developer tools](devtools.md#intellij).
