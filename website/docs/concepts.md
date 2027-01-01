# How kiwi works

Four ideas are enough to read any kiwi bot. Everything else on this site is built from them.

## 1. You write classes, kiwi creates them

Put `@Component` on a class and kiwi makes one instance of it at startup. You never call the constructor, and you
never keep a list of your classes anywhere: kiwi scans the package of your `@KiwiApplication` class.

```kotlin
@KiwiApplication
class MyBot

fun main() = kiwi<MyBot>()

@Component
class Greetings {
    @Command("hello", "Say hello")
    fun hello() = "Hello!"
}
```

## 2. The constructor says what you need

Ask for something in the constructor and kiwi passes it in. That is all "dependency injection" means here.

```kotlin
@Component
class Points(private val store: Store, private val client: DiscordClient)
```

`Store`, `DiscordClient`, `DiscordBot`, `CoroutineScope` and your own components can all be asked for this way.
See [Application and injection](application).

## 3. An annotation says when a function is called

| You write | kiwi calls it when |
|---|---|
| `@Command("ping")` | someone types `/ping` |
| `@Button("vote:{id}")` | someone presses that button |
| `@Modal("report")` | someone sends that form |
| `@Subscribe` | Discord reports the event in the parameter |
| `@Every("10m")` | ten minutes have passed |

The parameters of the function say what it gets: `fun order(drink: String, size: Size?)` becomes a command with
those two options. What the function returns is the reply.

## 4. Handlers are coroutines

A handler may be `suspend`, so it can wait for a database, a web request or a button without blocking anything.
If it takes more than two seconds, kiwi tells Discord to wait. See [Coroutines](coroutines).

## What happens at startup

1. Settings are read from the environment, `.env` and `kiwi.properties`.
2. Components are found and created.
3. Handlers are checked. A command Discord would refuse stops the start here, with the reason.
4. The bot connects, registers commands that changed, and runs `@OnStart` functions.
