# Developer tools

[Restart on change](#devtools) · [IntelliJ plugin](#intellij)

## Restart on change {#devtools}

Stop pressing stop and run. With `kiwi-devtools`, building your code restarts the bot by itself.

```kotlin title="build.gradle.kts"
runtimeOnly("io.github.kiwiwhale.kiwi:kiwi-devtools:3.3.1")
```

Start the bot, then build: in the IDE with ⌘F9 or Ctrl+F9, or by leaving `./gradlew -t classes` running in another
terminal. The bot stops, and the new classes start in the same process.

- A change that keeps the bot from starting is reported, and the next one is waited for.
- It does nothing when run from a jar.
- `kiwi.devtools=false` turns it off.

To see events, requests and interactions while you work, set `kiwi.debug=true`.

## IntelliJ plugin {#intellij}

Makes IntelliJ IDEA understand kiwi: run a test from the margin, jump from a button to the code that handles it,
and see mistakes while typing. Optional, and needs IntelliJ IDEA 2025.1 or newer.

### Install

In the IDE, open **Settings → Plugins → Marketplace**, search for `Kiwi Bot Framework`, install and restart.
It is also on the [JetBrains Marketplace](https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework) website.

#### Build it yourself

```bash
git clone https://github.com/KiwiWhale/kiwi.git
cd kiwi/kiwi-intellij
./gradlew buildPlugin
```

Then open **Settings → Plugins → ⚙ → Install Plugin from Disk…**, choose `kiwi/target/kiwi-intellij-*.zip` and restart.

### Running tests

A kiwi bird with ▶ stands beside `@Test` functions, test classes, `tests { }` and `botTests { }` blocks and each
`test` in them. It runs or debugs only that, with `./gradlew test -Pfilter=…`, so the project needs the `kiwiTest`
task from [Getting started](getting-started).

### Getting around

- A kiwi slice beside a component leads to the constructors it is injected into, and from a parameter back to what
  provides it.
- Beside handlers it connects commands with autocomplete, buttons and modals with the code that sends them, and
  event listeners with where the event is published.
- The **Kiwi** tool window lists commands, buttons, events, schedules and components. Search it, double-click to
  open, and use its buttons to run or debug the bot and build the jar.
- Functions that only kiwi calls are not greyed out as unused.

**Run Bot** runs `./gradlew run` in the folder of the open project, so it starts the module that applies the
`application` plugin, with the token that module reads. Stop it in the console it opens.

### Checks and fixes

| Finds | Quick fix (⌥⏎ or Alt+Enter) |
|---|---|
| a command name or description Discord refuses | make the name lower case |
| a command or id declared twice | |
| a button that no handler answers | write the `@Button` function |
| a translation key no lang file has | add it to every lang file |
| a wrong `@Every` interval, `@Cron` schedule or time zone | |
| a private handler, or one outside a `@Component` | |

### Settings

**Settings → Tools → Kiwi** switches off the icons, the test buttons or the folding. Each check has its own switch
under **Editor → Inspections → Kiwi**.

### Writing

- Configuration keys are completed in `kiwi*.properties`, `.env` and `configuration["…"]`, including those of your
  `@Config` classes.
- Translation keys are completed in `t("…")`, and a call is folded into its English text.
- Live templates: `kbot`, `kcomponent`, `kcmd`, `kbtn`, `kevent`, `ktest`.
- **New → Kiwi File** makes a component, command or test. **File → New Kiwi Bot…** writes a whole project.
