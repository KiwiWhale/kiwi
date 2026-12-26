# Testing

`kiwiTest` starts your application with a fake Discord. No token or network is needed.

```kotlin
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
