# Kiwi for IntelliJ

Support for [kiwi](https://github.com/KiwiWhale/kiwi) in IntelliJ IDEA 2025.1 and newer.

- ▶ beside `@Test` functions, test classes and test blocks: run or debug only that
- Gutter icons from components to where they are injected, and between commands, autocomplete, buttons, modals and events
- Inspections for command names, missing translation keys, buttons without a handler and handlers kiwi cannot call
- Completion of configuration keys in `kiwi*.properties`, `.env` and `configuration["..."]`
- Live templates `kbot`, `kcomponent`, `kcmd`, `kflow`, `kbtn`, `kevent`, `ktest`
- File | New Kiwi Bot…, and New | Kiwi File for a component, command or test
- The Kiwi tool window: every command, button, event, schedule and component
- Quick fixes, checks for `@Every` and `@Cron`, completion and folding of translation keys
- Emojis in `resources/emojis`: the picture beside the name (click it to open the file), also in completion, completion and a warning for unknown names
- Go to Declaration on a translation key opens it in the lang files
- Checks for `@Timeout`, `@Panel` intervals and `@Autocomplete` targets
- Functions that only kiwi calls are not greyed out as unused

## Install

From the [JetBrains Marketplace](https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework): search for
`Kiwi Bot Framework` under **Settings → Plugins**. To build it yourself:

```bash
./gradlew buildPlugin   # ../target/kiwi-intellij-*.zip
```

In IntelliJ: Settings | Plugins | ⚙ | Install Plugin from Disk…, choose the zip and restart.

## Publish

Run `./gradlew verifyPlugin`. The first version is uploaded by hand at https://plugins.jetbrains.com. Later ones:
`PUBLISH_TOKEN=... ./gradlew publishPlugin`. Keep the token and the signing key out of the repository.
