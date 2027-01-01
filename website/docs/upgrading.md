# Upgrading

Within 3.x the public API only grows, and the build checks it: a newer 3.x version does not break bot code.

## New in 3.2

No code changes are needed. New: [emojis from resources](messages.md#emojis), `Flow` replies, `@Timeout`, `@Lock` and
`quietly` ([coroutines](coroutines)), `@SameVoice` and `VoiceEmpty` ([voice](voice)),
[live messages](panels#live-messages), `deleteAfter`, `updateOrReply`, `store.save` / `load`, an injected
`CoroutineScope`, `editBanner` and [resuming music](voice.md#music) after a restart.

## To 3.0

Bot code written for 2.x compiles unchanged: set the version to `3.0.0` and rebuild.

- Tests can move to [kiwi-check](testing) by changing the imports from `kotlin.test.` to `io.github.kiwiwhale.kiwi.check.`
  (`Test` is in `check.annotation`). kotlin.test keeps working if you keep its dependency.
- `choose`, `confirm`, `paginate`, `awaitComponent` and `@Confirm` work in `!` commands too
- `form`, `showModal` and `editSettings` now live in `FormContext`, shared by slash commands and components

## To 2.0

2.0 sorts every class into a package by what it does. Behaviour and method names are the same, so only imports change.

Delete the old `io.github.kiwiwhale.kiwi` imports and let your IDE add them again (Alt+Enter, or Option+Return on a Mac).

### Where things are

| Package (after `io.github.kiwiwhale.`) | What is in it |
|---|---|
| `kiwi.annotation` | `@KiwiApplication` `@Component` `@Config` `@Bean` `@OnStart` `@EventListener` `@Every` `@Cron` |
| `kiwi.discord.annotation` | `@Command` `@Button` `@Modal` `@Subscribe` `@Option` `@GuildOnly` `@TextCommand` |
| `kiwi.discord.context` | `CommandContext` `ComponentContext` `ModalContext` `TextContext` `Choice` |
| `kiwi.discord.entity` | `Message` `Member` `User` `Channel` `Guild` `Role` `Permission` `Intent` |
| `kiwi.discord.message` | `message` `embed` `modal` `Colors` `ButtonStyle` `Markdown` |
| `kiwi.discord.channel` | `TextChannel` `VoiceChannel` `ThreadChannel` `ForumChannel` |
| `kiwi.discord.event` | `MessageCreate` `MemberJoin` `ReactionAdd` |
| `kiwi.discord.action` | `reply` `send` `kick` `addRole` |
| `kiwi.discord.bot` | `discord` `Discord` `DiscordBot` `Interceptor` `ActivityType` |
| `kiwi.discord.client` | `DiscordClient` `MessageSearch` `ChannelMove` |
| `kiwi.discord.guard` | `GuardCheck` |
| `kiwi.discord.settings` | `GuildSettings` |
| `kiwi.store` | `Store` |
| `kiwi.config` | `Configuration` |
| `kiwi.scheduling` | `Scheduler` `CronExpression` |
| `kiwi.plugin` | `Plugin` `AutoConfiguration` |
| `kiwi.log` | `Log` |
| `kiwi.di` | `Container` |
| `kiwi.event` | `EventPublisher` |
| `kiwi.i18n` | `Translations` |
| `kiwi.exposed.table` | `ExposedTable` `SnowflakeTable` `snowflake` |
| `kiwi.exposed.entity` | `SnowflakeEntity` `MemberEntity` |
| `kiwi.voice.player` | `MusicPlayer` `Track` |
| `kiwi.voice.connection` | `VoiceConnection` `Recording` |
| `kiwi.voice.audio` | `AudioSource` |

`start`, `kiwi`, `Application`, `KiwiException`, `kiwiTest`, `TestUser`, `Database` (kiwi-data) and `ExposedDatabase` stay where they were.

### Also changed

- Wildcard imports such as `discord.*` no longer reach the subpackages.
- The REST methods of `DiscordClient` are grouped into interfaces (`MessageApi`, `ChannelApi`, `MemberApi` and others), which replace `ServerApi` and `ManageApi`. Calls such as `client.send(...)` are unchanged.
- Code compiled against 1.x has to be compiled again.
