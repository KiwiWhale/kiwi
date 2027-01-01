# Slash commands

What people type after `/`. Write a function, annotate it with `@Command`, and its parameters become the options
Discord shows, with their types checked by Discord.

## With annotations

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
- Types: `String`, `Int`, `Long`, `Double`, `Boolean`, `User`, `Member`, `Role`, `Channel`, `Mentionable`, `Attachment`, enums.
- `Duration` is typed as `10m`, `1h 30m` or `2d`. Text that isn't a time is answered with `kiwi.invalidField`.
- A `value class` around a `String`, number or `Boolean` works too, and its `init` checks run before your function:

  ```kotlin
  @JvmInline
  value class Coins(val amount: Int) {
      init { require(amount > 0) }
  }

  @Command("pay", "Pay coins")
  fun pay(amount: Coins) = "Paid ${amount.amount}"
  ```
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

## Option rules

```kotlin
@Command("tag", "Create a tag")
fun tag(
    @Length(min = 2, max = 30) name: String,
    @Range(min = 1, max = 10) priority: Int = 1,
    @Choices("public", "private") visibility: String = "public",
) = "$name $priority $visibility"
```

In the DSL use `.range(1, 10)`, `.length(2, 30)` and `.choices(...)`.

## Help

Set `helpCommand = true` in `kiwi<MyBot> { }` to add a `/help` that lists your slash commands.

## Translations, user apps and channel filters

```kotlin
@Component
class Weather {
    @Command("weather", "Show the weather")
    @Localized("ko", "날씨", "날씨를 보여줍니다")
    @UserInstall
    fun weather(
        @Localized("ko", "도시") city: String,
        @ChannelTypes(ChannelType.TEXT) channel: Channel? = null,
    ) = "$city ${channel?.mention.orEmpty()}"
}
```

- `@Localized` renames a command or option for users of that Discord language. Repeat it for more languages.
- `@UserInstall` also lets people add the command to their account. It applies to global commands, so leave
  `discord.devGuild` empty, and enable user installs in the Developer Portal.
- `@ChannelTypes` limits the channels a `Channel` option offers.

## Restarts

Commands are sent to Discord only when they differ from the last run, which kiwi remembers in its store. For
`discord.devGuild` it also asks Discord whether they are still there, since removing the bot deletes them. Set
`registerOnlyChanges = false` to send them every time, for example after another program changed them.

## A reply that changes

Return a `Flow` to edit the reply as work goes on. See [Coroutines](coroutines#reply-with-a-flow).
