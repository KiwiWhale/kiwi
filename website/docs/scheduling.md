# Scheduled work

Run code without anyone typing a command. There are three kinds:

| You want | Use |
|---|---|
| "every 10 minutes" | `@Every` |
| "at 9 on weekdays" | `@Cron` |
| "in 3 hours, once, even if the bot restarts" | `@Task` |

## Every

Put `@Every` on a function of a component. Nothing else is needed to switch it on.

```kotlin
fun main() = kiwi<MyBot>()

@Component
class Cleanup {
    @Every("10m", initialDelay = "30s")
    suspend fun sweep() {
    }
}
```

The interval is measured from the end of one run to the start of the next, so runs never overlap. A failing run is
logged and the schedule continues. Scheduling is always available.

## Cron

`@Cron` follows the calendar instead of counting an interval.

```kotlin
@Component
class Announcer(private val client: DiscordClient) {
    @Cron("0 9 * * MON-FRI", zone = "Asia/Seoul")
    suspend fun goodMorning() {
        client.send("123456789012345678", "Good morning!")
    }
}
```

The fields are `minute hour day month weekday`. A sixth field in front adds seconds. `*`, lists (`1,15`), ranges
(`9-18`), steps (`*/10`) and names (`MON`, `JAN`) work. When both day and weekday are restricted, either one is enough.
Without `zone` the machine's time zone is used, so set it when you host somewhere else.

## Later, once

`@Task` is work you ask for when you need it, such as a reminder or the end of a mute.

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

- `tasks.after(3.days, ...)` or `tasks.at(instant, ...)` returns an id for `tasks.cancel(id)`. `tasks.scheduled()` lists what is waiting.
- Waiting tasks are saved in the [store](store). An overdue one runs as soon as the bot is up again.
- A task that was running when the bot stopped runs again, so make it safe to repeat. One that throws is logged and dropped.
- Parameters can be String, Int, Long, Double or Boolean.
- Tasks can be added once the application has started.
