# Permissions, cooldowns and errors

```kotlin
@Component
class Admin {
    @GuildOnly
    @Cooldown(10)
    @RequirePermission(Permission.MANAGE_MESSAGES)
    @Command("announce", "Post an announcement")
    fun announce(text: String) = text
}
```

`@RequirePermission` checks the member's permissions and hides the command from others by default. Administrators
always pass. Guards also work on button, select and modal handlers. Cooldowns are per user and kept in memory.

## Interceptors and errors

```kotlin
fun DiscordConfig.logging() {
    commands {
        intercept { context, proceed ->
            println("${context.user.username} used the bot")
            proceed()
        }
        onError { _, error -> println("Report this: $error") }
    }
}
```

If a handler throws, the details are logged and the user sees only a general message.

## Localising the messages

```kotlin
kiwi<MyBot> {
    messages.error = "문제가 생겼어요."
    messages.missingPermission = "권한이 없어요."
    messages.cooldown = { "${it}초 뒤에 다시 시도하세요." }
}
```

## Bot permissions and owners

`@RequireBotPermission` stops the handler early when the bot lacks a permission, and the printed invite link asks for
it. `@OwnerOnly` allows only the ids in `discord.owners` (comma separated) or `owners.add(id)`.
