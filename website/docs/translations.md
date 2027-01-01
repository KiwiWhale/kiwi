# Translations

One bot, every language: Korean users see Korean, English users see English, decided by the language of their
Discord app. You write the texts in files and ask for them by key.

```properties title="lang/en.properties"
greet=Hello, {name}!
```

```properties title="lang/ko.properties"
greet={name}님, 안녕하세요!
```

```kotlin
@Command("greet", "Say hello")
fun greet(context: CommandContext) = context.t("greet", "name" to context.user.username)
```

`en-GB` falls back to `en`, then to the default language (`kiwi.language`, `en` if unset). A missing key shows the key
itself and is logged once. Files in `./lang` next to the bot override the packaged ones, so texts can change without
a rebuild. Outside a handler, inject `Translations`.

## Built-in messages

These keys replace what kiwi itself says, per language: `kiwi.error`, `kiwi.cooldown` (`{seconds}`),
`kiwi.missingPermission`, `kiwi.missingBotPermission` (`{permissions}`), `kiwi.guildOnly`, `kiwi.notOwner`,
`kiwi.notInvoker` and `kiwi.unknown`.

Command names and descriptions are translated with `@Localized`, see [Commands](commands.md).
