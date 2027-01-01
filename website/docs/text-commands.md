# Chat commands

Commands typed as an ordinary message, such as `!ping`. Slash commands are usually the better choice; use these for
quick admin tools or when you are moving an older bot over.

```kotlin
@Component
class Chat {
    @TextCommand("ping")
    fun ping() = "pong"

    @TextCommand("add")
    fun add(a: Int, b: Int = 1) = "${a + b}"

    @TextCommand("tag add")
    fun tag(context: TextContext, name: String, body: String) = "${context.user.username} saved $name"
}
```

:::caution
Turn on **Message Content Intent** for your bot in the Discord developer portal (Bot → Privileged Gateway Intents).
Without it the bot cannot connect once it has a text command.
:::

## Arguments

Words after the name fill the parameters in order.

| Message | Function | Values |
|---|---|---|
| `!add 2 3` | `add(a: Int, b: Int = 1)` | `2`, `3` |
| `!warn @kim being loud` | `warn(target: User, reason: String?)` | the user, `"being loud"` |
| `!tag add "two words" hi` | `tag(name: String, body: String)` | `"two words"`, `"hi"` |

- A last `String` takes the rest of the message.
- `String`, `Int`, `Long`, `Double`, `Boolean`, `Duration`, enums and `User` work. A user is given as a mention or an id.
- Parameters with a default or a nullable type can be left out.
- When the words don't fit, the bot answers with the usage, such as `Usage: !add <a> [b]`.

Add a `TextContext` parameter to read `message`, `user`, `member` or to call `reply`.

## Asking back

`context.choose`, `confirm`, `paginate`, `awaitComponent` and `@Confirm` work in text commands as in slash commands.
A chat message cannot open a modal, so forms need a slash command or a button.

## Prefix

```properties
discord.prefix=?
```

The default is `!`. Guards such as `@GuildOnly`, `@RequireRole`, `@RequirePermission` and `@Cooldown` work here too.
`@Ephemeral` does not, because a chat message cannot be private. Text commands also work in direct messages.
