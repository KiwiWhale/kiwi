# Who may run it

Rules in front of a handler: which permission is needed, how often it may be used, whether it needs a server or a
voice channel. Add an annotation; kiwi checks it before your function runs and tells the user why not.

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

## Roles

```kotlin
@Component
class Staff {
    @RequireRole("Moderator", "123456789012345678")
    @Command("lock", "Lock the channel")
    fun lock() = "Locked."
}
```

`@RequireRole` takes role names or ids. One of them is enough, and administrators always pass.

## Your own check

```kotlin
@Target(AnnotationTarget.FUNCTION)
@Guard(PremiumCheck::class)
annotation class Premium

@Component
class PremiumCheck(private val store: Store) : GuardCheck<Premium> {
    override suspend fun refuse(context: CallContext, annotation: Premium): String? =
        if (store["premium.${context.user.id}"] != null) null else "This is a premium command."
}

@Component
class Extras {
    @Premium
    @Command("gold", "Premium only")
    fun gold() = "Shiny."
}
```

Return the message to show, or `null` to let the call through. Your annotation can have values, which the check reads
from `annotation`.

## Asking before it runs

```kotlin
@Command("wipe", "Delete everything")
@Confirm("Really delete everything?", yes = "Delete")
fun wipe() = "Gone."
```

The other checks run first. Only the caller can answer, and the function runs only if they agree; after a minute with
no answer it does not. It works on slash, user and message commands.

## Same voice channel

```kotlin
@SameVoice
@Command("skip", "Skip this song")
fun skip(context: CommandContext) = player(context).skip()
```

The caller has to be in a voice channel, and in the bot's one if the bot is in one. Change the text with
`messages.voiceChannel` or `kiwi.voiceChannel`.

## Time limit and one at a time

`@Timeout("10s")` stops a handler that takes too long, and `@Lock` refuses a second run while the first is going.
See [Coroutines](coroutines#stop-what-takes-too-long). Their texts are `messages.timeout` and `messages.busy`.

## Keeping cooldowns across restarts

Cooldowns and `@Lock` live in memory. With `kiwi-data` and `database.url`, set `kiwi.leases=database` to keep them
in the database, where they survive restarts and count across every process of the bot.
