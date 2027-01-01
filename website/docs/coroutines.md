# Coroutines

kiwi is written with coroutines from the gateway up, so waiting is ordinary code: no callbacks, no `queue()`, no
futures to join. This page lists what that gives you.

## Wait in the middle of a handler

Each call below suspends only this handler. Other commands keep running.

```kotlin
@Command("setup", "Set up a channel")
suspend fun setup(context: CommandContext) {
    val name = context.choose("Which one?", "news", "chat") ?: return
    if (!context.confirm("Create #$name?")) return
    context.followUp { content = "Creating it" }
}
```

## Reply with a Flow

Return a `Flow` and the first value is the reply; each later one edits that message. Use it for countdowns,
progress, or text that arrives piece by piece.

```kotlin
@Command("build", "Run the build")
fun build(): Flow<String> = flow {
    emit("Compiling…")
    compile()
    emit("Testing…")
    test()
    emit("Done ✅")
}
```

Edits are at least `streamInterval` apart (one second). Values that arrive faster are skipped, and the last one is
always shown. Discord allows editing a reply for 15 minutes.

## Stop what takes too long

`@Timeout` cancels the handler's coroutine and tells the user. Cancellation reaches everything the handler is
waiting for, such as an HTTP call that supports coroutines.

```kotlin
@Command("search", "Search the wiki")
@Timeout("10s")
suspend fun search(query: String) = wiki.search(query)
```

## One at a time

`@Lock` refuses a second run while the first one of the same user is still going, so a double click can't pay twice.

```kotlin
@Button("daily")
@Lock("wallet")
suspend fun daily(context: ComponentContext) = bank.giveDaily(context.user.id)
```

Handlers that share a lock name block each other. Without a name, the lock belongs to that handler alone. It is
kept in memory, so it does not cover other processes.

## Background work

Ask for a `CoroutineScope` and launch in it. It is cancelled when the bot stops, before plugins and the database
close, and a failure in one job is logged without stopping the others.

```kotlin
@Component
class Watcher(private val scope: CoroutineScope, private val client: DiscordClient) {
    @OnStart
    fun start() {
        scope.launch {
            while (isActive) {
                check()
                delay(1.minutes)
            }
        }
    }
}
```

For work on a fixed interval, [`@Every`](scheduling) is shorter.

## Events as a Flow

```kotlin
bot.events<MessageCreate>()
    .filter { it.message.channelId == channelId }
    .take(3)
    .collect { println(it.message.content) }
```

## Blocking code

A function without `suspend` runs on `Dispatchers.IO`, so a blocking library does not stall the rest. Inside a
`suspend` function, wrap blocking calls yourself with `withContext(Dispatchers.IO)`. Blocking code can't be
cancelled, so `@Timeout` waits for it.

## When failure is fine

`quietly` runs a block, logs a failure as a warning and returns null. Cancellation still passes through.

```kotlin
quietly("Removing the old message") { client.delete(channelId, messageId) }
```
