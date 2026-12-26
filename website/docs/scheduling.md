# Scheduling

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
