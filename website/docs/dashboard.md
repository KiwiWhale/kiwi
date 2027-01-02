---
id: dashboard
title: Web dashboard
---

Lets server managers change their server's settings in a browser.

```kotlin title="build.gradle.kts"
implementation("io.github.kiwiwhale.kiwi:kiwi-dashboard:3.3.1")
```

```kotlin
@Dashboard("Welcome")
data class Welcome(
    @Field("Message", long = true) val message: String = "Hello!",
    @Range(1, 10) val limit: Int = 3,
    val enabled: Boolean = true,
)

@Component
class DashboardCommands(private val dashboard: WebDashboard) {
    @Command("dashboard", "Edit this server's settings")
    suspend fun open(context: CommandContext) = dashboard.open(context)
}
```

```properties title="kiwi.properties"
kiwi.dashboard.port=8080
```

Read the values with `context.settings<Welcome>()` as usual. Properties can be text, numbers, `Boolean`, `Duration`, enums and lists of them, and each needs a default.

## Who gets in

There is no password. `open` checks for the Manage Server permission and answers privately with a link that works once, for 10 minutes. The page stays open for 30 minutes and only shows that server. Restarting the bot ends every session.

## Opening it to others

It listens on `127.0.0.1` only. To let others reach it, put a reverse proxy with HTTPS in front and set `kiwi.dashboard.url=https://bot.example.com`. `kiwi.dashboard.host` changes where it listens.
