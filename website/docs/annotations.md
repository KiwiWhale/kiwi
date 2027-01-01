# All annotations

Every annotation in one table, for looking something up. Annotations are in the `annotation` package of their
module, such as `io.github.kiwiwhale.kiwi.discord.annotation`.

## Application

| Annotation | On | What it does |
|---|---|---|
| `@KiwiApplication` | class | Marks the application class. Its package is scanned |
| `@Component` | class | Created by kiwi, with constructor injection |
| `@Table` | object | `kiwi-exposed` creates the table at startup |
| `@Primary` | class, function | Chosen when several components match one type |
| `@Bean` | function | Its result becomes injectable |
| `@Profile("dev")` | class, function | Loaded only under that profile, `"!dev"` for the others |
| `@Config("prefix")` | class | Binds `prefix.*` settings to the constructor |
| `@OnStart` `@OnStop` | function | Runs when the application starts or stops |
| `@Every("5m")` | function | Runs repeatedly |
| `@Cron("0 9 * * *")` | function | Runs on a calendar schedule |
| `@Task` | function | Runs later, once, and survives a restart |
| `@EventListener` | function | Receives published objects of its parameter's type |

## Handlers

| Annotation | What calls the function |
|---|---|
| `@Command("name")` | A slash command. Spaces make subcommands |
| `@TextCommand("name")` | A chat message such as `!name` |
| `@UserCommand` `@MessageCommand` | A context menu command |
| `@Autocomplete(command, option)` | Typing in an option |
| `@Button("id")` `@Select("id")` | A component. `{name}` parts of the ID become parameters. Without an ID, it takes a data class |
| `@Modal("id")` | A submitted modal |
| `@Panel("name")` | A message kiwi keeps up to date |
| `@Subscribe` | A gateway event, chosen by the parameter type |
| `@ExceptionHandler` | A command, component or modal that threw |
| `@Variable("name")` | a text with `{name}` is filled in |
| `@Options("name")` | a form with that menu opens |

## Options

| Annotation | What it does |
|---|---|
| `@Option(description, name)` | Describes or renames an option |
| `@Range(min, max)` | Bounds of a number |
| `@Length(min, max)` | Length of a string |
| `@Choices("a", "b")` | The values a user can pick |
| `@ChannelTypes(...)` | Which channels are offered |
| `@Localized(locale, ...)` | Name and description in another language |

## Rules for a handler

| Annotation | What it does |
|---|---|
| `@RequirePermission(...)` | The user needs these permissions |
| `@RequireBotPermission(...)` | The bot needs these permissions |
| `@RequireRole("Mod")` | The user needs one of these roles |
| `@Guard(Check::class)` | Put on your own annotation to make it a rule |
| `@SameVoice` | The user must be in a voice channel, the bot's one if it is in one |
| `@Timeout("10s")` | Cancels a handler that runs longer |
| `@Lock` | One run at a time for each user |
| `@GuildOnly` | Not usable in direct messages |
| `@OwnerOnly` | Only the users in `discord.owners` |
| `@Cooldown(seconds)` | Per user |
| `@InvokerOnly` | Only the person who caused the message may use the component |
| `@Ephemeral` | The reply is visible only to the caller |
| `@UserInstall` | People can add the command to their own account |

## Forms

| Annotation | Purpose |
|---|---|
| `@Field(label, placeholder, description, long)` | how an input looks |
| `@Placeholder("...")` | grey text in an empty input |
| `@Default("...")` | what is already written |
| `@Options("name")` | choices read at runtime |
| `@Remember` | fill in last time's answer |
