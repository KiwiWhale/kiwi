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
