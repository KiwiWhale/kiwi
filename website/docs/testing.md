# Testing

Check your bot without Discord. `kiwiTest` starts the real application with a fake Discord, you act as a user
(`slash`, `click`, `submit`), and you check what the bot answered. No token or network is needed.

Tests run on `kiwi-check`, kiwi's own test library, which comes with `kiwi-test`. It needs no other test framework.

## Annotations

```kotlin
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals

class BotTest {
    @Test
    fun ping() = kiwiTest<MyBot> {
        assertEquals("pong", slash("ping").content)
    }

    @Test
    fun moderation() = kiwiTest<MyBot> {
        val admin = TestUser(id = "1", permissions = setOf(Permission.KICK_MEMBERS))
        val response = click("kick:2", user = admin)
        assertEquals("Done.", response.content)
    }
}
```

`@Setup` and `@Cleanup` run around each test, `@Skip` leaves one out, and a test may be `suspend`.

## Blocks

```kotlin
val pingTests = botTests<MyBot>("ping") {
    test("answers pong") { slash("ping") shouldReply "pong" }
}
```

Each test gets a bot of its own. For code without a bot, use `tests("name") { test("adds") { 1 + 1 shouldBe 2 } }`.

## Checks

`assertEquals`, `assertNotEquals`, `assertSame`, `assertTrue`, `assertFalse`, `assertNull`, `assertNotNull`,
`assertContains`, `assertFailsWith`, `fail`, and `shouldBe`, `shouldNotBe`, `shouldContain`, `shouldReply`.

## Running

With the `kiwiTest` task from [Getting started](getting-started):

```bash
./gradlew test                    # everything
./gradlew test -Pfilter=ping      # names that contain "ping"
```

In IntelliJ, the [plugin](devtools.md#intellij) puts ▶ beside each test. Without it, press ▶ beside a `main` of your own: `fun main() = runTests(BotTest::class)`, or `runTests()` for all.

## kotlin.test

`kiwiTest { }` is a plain function, so it also works inside a `kotlin.test` `@Test`. Add
`testImplementation(kotlin("test"))` and use `useJUnitPlatform()` in `tasks.test`. That gives each test its own ▶.
To run both kinds, leave the `kiwiTest` task in place and do not disable `tasks.test`.

## Acting as a user

The second test assumes the `kick:{target}` button from the example module.

Actions: `slash`, `autocomplete`, `userCommand`, `messageCommand`, `click`, `select`, `submit`, `emit`.

A `Response` has `content`, `embeds`, `componentIds`, `modalId`, `choices`, `ephemeral`, `deferred` and the raw
`calls`. `discord.calls` holds every REST request, and `component<T>()` returns a component.

`Response.files` lists attached file names. To test `@InvokerOnly`, pass who ran the command:
`click("page:2", user = other, invoker = owner)`.

A command using `confirm` or `paginate` waits for clicks, so run it concurrently:

```kotlin
coroutineScope {
    val run = async { slash("reset") }
    click(awaitComponents().first())
    assertEquals("Done.", run.await().content)
}
```

Set `botPermissions` to change what the bot may do, and `discord.stub("GET", "/channels/300/messages", json)` to
answer REST reads.

`Response.texts` lists the text blocks of a Components V2 message.

## Chat messages, roles and direct messages

```kotlin
@Test
fun `checks roles`() = kiwiTest<MyBot> {
    val mod = TestUser(id = "1", roles = listOf(Role("5", "Moderator")))
    assertEquals("Locked.", say("!lock", mod))

    say("hello", TestUser(id = "2", guildId = null)) // a direct message
    val sent: List<String> = directMessages("2")
}
```

When a handler waits for a direct message, run it with `async`, wait with `awaitDirectMessage(userId)`, then answer
with `say(text, TestUser(id = userId, guildId = null))`.

## Logs

A passing test prints nothing. When one fails, what was logged during it is printed. `kiwiTest<MyBot>(showLogs = true)`
always prints.

## Moving time

`kiwiTimeTest` starts the bot with a clock that stands still. `advance` moves it, and whatever falls due runs:
`@Every`, `@Cron`, `@Task`, cooldowns, `@Timeout` and questions that wait for an answer.

```kotlin
@Test
fun oncePerHour() = kiwiTimeTest<MyBot> {
    val user = TestUser()
    slash("daily", user = user)
    advance(1.hours)
    assertEquals("Here you go!", slash("daily", user = user).content)
}
```
