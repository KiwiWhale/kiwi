# Application and injection

How your classes get created and handed to each other. Read this when one component needs another, when you want to
put an interface between them, or when you need an object of a library that you can't annotate.

The short version: mark a class `@Component`, and write what it needs in its constructor.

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

## Beans

Classes you don't own can't carry `@Component`. Build them in a `@Bean` function instead.

```kotlin
@Component
class HttpSetup {
    @Bean
    fun http(): HttpClient = HttpClient.newHttpClient()
}

@Component
class Weather(private val http: HttpClient)
```

The parameters of a bean function are injected like constructor parameters. `@Primary` and `@Profile` work on it too.
Handler annotations belong on `@Component` classes, not on what a bean returns.

## Events

Inject `EventPublisher` to tell other components that something happened, without depending on them.

```kotlin
data class LevelUp(val userId: String, val level: Int)

@Component
class Levels(private val events: EventPublisher) {
    suspend fun gain(userId: String) = events.publish(LevelUp(userId, 2))
}

@Component
class Rewards(private val store: Store) {
    @EventListener
    fun reward(event: LevelUp) {
        store.increment("coins.${event.userId}", 100)
    }
}
```

Listeners are chosen by the parameter type. `publish` runs them together and returns when they finish. A failing
listener is logged and the others still run.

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
