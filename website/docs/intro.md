---
sidebar_position: 1
slug: /
---

# Introduction

kiwi is a coroutine-native Kotlin framework for Discord bots. You write functions; kiwi creates your objects,
registers your commands and calls the right function.

```kotlin
@Component
class Commands(private val scores: ScoreService) {
    @Command("score", "Show your score")
    fun score(context: CommandContext) = "You have ${scores.of(context.user.id)} points."
}
```

## Design

- **Spring-style components.** `@Component` classes with constructor injection.
- **One line to start.** `kiwi<MyBot>()` sets up Discord and scheduling. Your own plugins use `install`.
- **No hidden layers.** No proxies or bytecode generation. Wiring uses `kotlin-reflect`.
- **Own Discord layer.** Gateway and REST are written on the JDK HTTP client and coroutines.
