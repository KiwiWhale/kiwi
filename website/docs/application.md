# Application and injection

```kotlin
interface Greeter {
    fun greet(name: String): String
}

@Primary
@Component
class FriendlyGreeter : Greeter {
    override fun greet(name: String) = "Hello, $name!"
}

@Component
class Welcome(private val greeter: Greeter) {
    @OnStart
    fun ready() = println(greeter.greet("kiwi"))
}
```

## Rules

- Every component is a singleton, created at startup.
- Dependencies come through the primary constructor. Parameters with defaults keep the default when nothing matches.
- With several implementations, mark one `@Primary`. Ask for `List<Greeter>` to receive all of them.
- Circular dependencies stop startup and print the cycle.
- `application.provide(instance)` adds an object you built yourself. It wins over scanned classes.
- `@OnStart` runs after all plugins have started, `@OnStop` before they stop.

## Modules

Split setup into extension functions.

```kotlin
fun DiscordConfig.moderation() {
    commands {
        slash("rules", "Show the rules") {
            execute { "Be kind." }
        }
    }
}

fun main() = kiwi<MyBot> {
    moderation()
}
```
