# Server settings

Values that differ from server to server: a welcome text, a log channel, a switch for a feature. Describe them as
a data class with a default for every property, and kiwi loads and saves the copy of the server you are in.

```kotlin
data class WelcomeSettings(val message: String = "Welcome!", val channel: String? = null)

@Component
class Welcome {
    @Command("welcome", "Show the welcome message")
    fun show(context: CommandContext) = context.settings<WelcomeSettings>().message

    @GuildOnly
    @RequirePermission(Permission.MANAGE_GUILD)
    @Command("set-welcome", "Change the welcome message")
    fun set(context: CommandContext, message: String): String {
        context.updateSettings<WelcomeSettings> { it.copy(message = message) }
        return "Saved."
    }
}
```

- `settings` returns the defaults until something is saved, and in direct messages.
- `updateSettings` reads, changes and saves in one step. It needs a server.
- Outside a handler, inject `GuildSettings` and call `get`, `update` or `reset` with the server id.
- Properties can be `String`, `Int`, `Long`, `Double`, `Boolean`, `Duration`, enums, and a `List` or `Set` of these.

Settings are kept in the [Store](store.md). For a lot of data, or data you search through, use a
[database](exposed.md).

## Edit them in a form

`editSettings` opens a modal filled with what is saved, and saves what comes back. No command for each value.

```kotlin
@GuildOnly
@RequirePermission(Permission.MANAGE_GUILD)
@Command("setup", "Change the settings")
suspend fun setup(context: CommandContext) {
    context.editSettings<WelcomeSettings>("Welcome") ?: return
    context.reply("Saved.", ephemeral = true)
}
```

It follows the rules of [forms](forms.md): up to 25 properties, and it has to be the first response. An input left
empty goes back to the default. A comma separates the values of a list, so a value can't contain one.
