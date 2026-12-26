# Commands

## Annotations

```kotlin
enum class Size { SMALL, LARGE }

@Component
class Orders {
    @Command("order", "Order a drink")
    fun order(
        @Option("What to drink") drink: String,
        size: Size = Size.SMALL,
        @Option("Extra note") note: String?,
    ) = "One ${size.name.lowercase()} $drink."

    @Command("tag add", "Create a tag")
    fun addTag(name: String) = "Added $name."

    @UserCommand("Say hi")
    fun hi(user: User) = "Hi, ${user.displayName}!"

    @MessageCommand("Count letters")
    fun count(message: Message) = "${message.content.length} characters"

    @Autocomplete("order", "drink")
    fun drinks(input: String) = listOf("coffee", "tea").filter { it.startsWith(input) }
}
```

- Parameter names become option names (`userName` becomes `user_name`). Override with `@Option(name = "...")`.
- A parameter is optional when it is nullable or has a default.
- Types: `String`, `Int`, `Long`, `Double`, `Boolean`, `User`, `Member`, `Role`, `Channel`, `Attachment`, enums.
- Add a `CommandContext` parameter to reach the caller, the server and reply functions.

## DSL

```kotlin
fun main() = kiwi<MyBot> {
    commands {
        slash("roll", "Roll a dice") {
            val sides = integer("sides", "Number of sides").optional()
            cooldown = 3.seconds
            execute { "You rolled ${(1..(this[sides] ?: 6)).random()}." }
        }
    }
}
```

## Replies

Return a `String`, `OutgoingMessage` or `Embed`, or call `context.reply`. If a handler takes longer than
`autoDeferAfter` (2 seconds), kiwi defers for you. Add `@Ephemeral` to make replies and the defer visible only to the
caller. A handler that returns nothing answers with a private ✅.

## Registration

Commands are registered at startup, replacing the existing list. With no commands declared, nothing is changed.
