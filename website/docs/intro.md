---
slug: /
---

# Introduction

kiwi brings the programming model of Spring Boot to Discord bots, in coroutine-native Kotlin: you declare classes,
the framework creates them, registers your commands and calls the right function.

```kotlin
@KiwiApplication
class MyBot

fun main() = kiwi<MyBot>()
```

That is the whole entry point. Everything else is a component found by package scanning.

kiwi follows six rules, written down in [Philosophy](why.md#philosophy).

Fast to write, fast to start: the example bot logged in with 35 commands registered in 1.6 to 1.8 seconds
(MacBook Pro, Java 25; Gradle's build time not included).

## Coming from Spring

| Spring | kiwi |
|---|---|
| `@SpringBootApplication` | `@KiwiApplication` |
| `runApplication<App>()` | `kiwi<MyBot>()` |
| `@Component` `@Service` `@Repository` | `@Component` |
| `@Primary` | `@Primary` |
| `@ConfigurationProperties` | `@Config` |
| `@RequestMapping` | `@Command` |
| `@EventListener` | `@Subscribe` |
| `@Scheduled` | `@Every` |
| `@PostConstruct` `@PreDestroy` | `@OnStart` `@OnStop` |
| `application.properties` | `kiwi.properties` |

:::note

kiwi is inspired by Spring but is not Spring, and does not support every Spring feature.

:::

## Design

- **No hidden layers.** No proxies or bytecode generation. Wiring uses `kotlin-reflect`.
- **Own Discord layer.** Gateway and REST are written on the JDK HTTP client and coroutines.
- **Modules when you need them.** `kiwi-data` adds a database, `kiwi-voice` adds voice.

## Where to go next

| I want to | Read |
|---|---|
| Run my first bot | [Getting started](getting-started) |
| Understand the code I see | [How kiwi works](concepts) |
| Make commands, buttons, forms | [Commands](commands), [Buttons](components), [Forms](components.md#forms) |
| React when something happens | [Events](events) |
| Keep data | [Saving data](store), [Exposed](exposed) |
| Play audio | [Voice](voice), [Music](voice.md#music) |
| Test without Discord | [Testing](testing) |
