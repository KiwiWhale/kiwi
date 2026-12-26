# Why kiwi

The parts you would otherwise build yourself are already there.

## It tells you what is wrong before Discord drops you

A privileged intent that is switched off normally shows up as close code 4014. kiwi checks before connecting and names the switch:

```text
Switch these on before the bot can connect:
  - Server Members Intent (for GUILD_MEMBERS)
https://discord.com/developers/applications/<your id>/bot  ->  Privileged Gateway Intents
```

## One annotation asks "are you sure?"

```kotlin
@Command("wipe", "Delete everything")
@Confirm("Really delete everything?", yes = "Delete")
fun wipe() = "Gone."
```

Only the caller can press the buttons, and the function runs only if they agree.

## The whole bot runs in a unit test

```kotlin
@Test
fun ping() = kiwiTest<MyBot> {
    assertEquals("pong", slash("ping").content)
}
```

No token, no network: slash commands, buttons, modals and events against a fake Discord.

## And the rest

- **Restarts skip registration** when the global commands have not changed.
- **Requests are checked against Discord's OpenAPI description** in kiwi's own tests.
- **Music, database and translations** are modules of the same project, wired by dependency injection.
- **Safe by default:** nobody is pinged by accident, and exception text never reaches users.

## kiwi, Kord and JDA

Checked on 27 December 2026 against kiwi 1.1.0, [Kord](https://github.com/kordlib/kord) 0.18.1 and [JDA](https://github.com/discord-jda/JDA) 6.8.0.

| | kiwi | Kord | JDA |
|---|---|---|---|
| Written in | Kotlin | Kotlin | Java |
| License | Apache-2.0 | MIT | Apache-2.0 |
| Runs on | JVM 21+ | JVM and JS | Java 8+ |
| Coroutines | built in | built in | with jda-ktx |
| Command framework | built in: annotations or DSL | with Kord Extensions | builders and listeners |
| Dependency injection and config | built in | — | — |
| Test kit with a fake Discord | built in | — | — |
| Voice | `kiwi-voice`, Java 22+ | experimental | with a DAVE library |
| Music queue | built in, or `kiwi-lavalink` | — | third-party libraries |
| Hidden (obfuscated) channels | yes | snapshot builds | yes, since 6.7.0 |
| Message search | yes | — | yes, since 6.5.0 |
| Track record | new | established | the longest and widest |

"—" means the project does not list it as its own feature; a separate library may cover it.

**Pick something else when** you need Java 8 to 20 or years of production use and answers online (JDA), or Kotlin on JavaScript and close access to the raw API (Kord). kiwi is young, has a small community, has not been proven on very large bots, and runs its shards in one process.
