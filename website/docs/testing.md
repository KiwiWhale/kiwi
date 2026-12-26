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
        val response = click("kick:2:1", user = admin)
        assertEquals("Done.", response.content)
    }
}
```

The second test assumes a `kick:{target}:{owner}` button like the one in the example module.

Actions: `slash`, `autocomplete`, `userCommand`, `messageCommand`, `click`, `select`, `submit`, `emit`.

A `Response` has `content`, `embeds`, `componentIds`, `modalId`, `choices`, `ephemeral`, `deferred` and the raw
`calls`. `discord.calls` holds every REST request, and `component<T>()` returns a component.

`Response.files` lists attached file names. To test `@InvokerOnly`, pass who ran the command:
`click("page:2", user = other, invoker = owner)`.
