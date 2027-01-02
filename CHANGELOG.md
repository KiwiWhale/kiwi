# Changelog

## 3.3.1

Code that worked with 3.3.0 works unchanged.

### Added

- `embed.audio` for the preview of a link to an audio file
- `role.colors` and `client.setRoleColors` for gradient and holographic roles
- `user.serverTag`
- `client.memberPermissions`, `memberPermissionsIn`, `rolePermissions` and `rolePermissionsIn`, computed by Discord
- `client.addInviteUsers` and `removeInviteUsers`

## 3.3.0

Code that worked with 3.2 works unchanged.

### Added

- `kiwiTimeTest` and `advance`: test schedules, tasks, cooldowns and timeouts without waiting
- `context.ask(question)`, also with a parser and retries
- Voice messages: `message { voiceMessage(ogg) }`
- `kiwi-dashboard`: server managers edit `@Dashboard` settings in a browser
- `kiwi.leases=database`: cooldowns and `@Lock` that survive restarts and are shared between processes
- `discord.etf` for the gateway
- `VoiceConnection.recordAll`
- `splitMessage`
- A guide for people coming from JDA
- API reference generated with Dokka
- Recipes: welcome messages, tickets, levels, daily rewards, giveaways and role buttons
- Docs: a first-bot tutorial and a module overview; related pages are merged, and old addresses redirect

### Changed

- A returned text or `Flow` longer than 2000 characters is sent as several messages instead of failing

## 3.2.0 (2027-01-01)

Less code for the things every bot ends up writing, and more of what coroutines make possible. Code that worked
with 3.1 works unchanged.

### Coroutines

- A handler may return a `Flow`: the first value is the reply and the later ones edit it
- `@Timeout("10s")` cancels a handler that takes too long
- `@Lock` allows one run at a time for each user
- Components can ask for a `CoroutineScope` that is cancelled when the bot stops
- `quietly { }` for work that may fail

### Writing bots

- Images in `resources/emojis` become the bot's emojis: `Emojis`
- `LiveMessages`: one message for a key, edited, moved or posted again as needed
- `message.deleteAfter(6.seconds)`
- `context.updateOrReply(view)`
- `store.save(key, value)` and `store.load<T>(key)` for data classes
- `client.editBanner(image)`

### Voice and music

- `@SameVoice`: the caller has to be in the bot's voice channel
- `VoiceEmpty` and `discord.leaveWhenAlone`
- `kiwi.lavalink.restore=true` plays on after a restart, and `PlayerRestored` hands you the player
- `player.note` is kept with the queue

### Documentation

- The guide is sorted by what you want to do, and every page starts by saying what it is for
- New pages: How kiwi works, Coroutines, Emojis

## 3.1.0 (2026-12-30)

Discord's December components. Code that worked with 3.0 works unchanged.

### Added

- `collapsible` blocks and `overflow` menus; a menu item reaches `@Button` functions, and tests click it with `pick`
- A color picker: `color()` in modals, `context.color(id)`, and a `Color` property in a form
- `thumbnailSize` on `section`
- `ImageFormat`, with AVIF, for avatar, icon and banner URLs
- `Message.actor`: who added a bot

### Reliability

- From now on the build fails when the public API of 3.x loses or changes something
- A test that loses the gateway connection over and over and checks that nothing piles up

## 3.0.0 (2026-12-30)

Discord bots, made simple: now with a test library of its own and restarts while you work.

Bot code written for 2.x compiles unchanged. See [Upgrading](https://kiwiwhale.github.io/kiwi/docs/upgrading).

### Testing

- `kiwi-check`: `@Test`, `@Setup`, `@Cleanup`, `@Skip`, test blocks, checks and a runner, with no other test framework
- `botTests<MyBot>` and `shouldReply` for tests of a bot; `kiwiTest` still works under kotlin.test
- Tests print nothing unless they fail

### Developing

- [Kiwi Bot Framework](https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework), the IntelliJ plugin (`kiwi-intellij`): run single tests, navigation, a tool window, checks with quick fixes,
  completion and file templates
- `kiwi-devtools` restarts the bot when the build changes
- `kiwi.debug=true` prints events, requests and interactions
- A refused token or a `discord.devGuild` the bot isn't in is explained in words, without a stack trace
- A token pasted with quotes or `Bot ` in front is accepted

### Writing bots

- `choose`, `confirm`, `paginate`, `awaitComponent` and `@Confirm` work in `!` commands
- `FormContext` holds what slash commands and components share
- `context.editSettings<T>()` edits server settings in a form
- `button(data, label)` and a `@Button` that takes the data class
- `customId(data)` for menus and tests
- `context.choose<MyEnum>(question)`
- `Duration` options, `value class` parameters, and forms that take `Duration`, `List` and `Set`
- `duration(name)` in the DSL, and a value a `value class` refuses is answered like any other wrong input
- `Colors.hex`, `Colors.rgb` and more named colors
- The template has a `Dockerfile`

### Discord

- A `Guild` has methods of its own, and channels, messages, members, events and invites have more
- Events for integrations, subscriptions, thread sync, command permissions, soundboards and voice channel status
- `client.addMember` for users who signed in with OAuth2
- `cache.channelsNamed`, `rolesNamed` and `membersNamed`

## 2.1.0 (2026-12-27)

Forms that fill themselves in, your own variables, a written philosophy, and what a bigger bot needs.

- Forms take up to 25 properties, five to a modal, with a button from one to the next
- `bot.checkForm<T>()` finds a broken form in a test
- A `@Variable` or `@Options` function that is too slow no longer keeps a form from opening
- `kiwi.store=database` keeps the store in the database, and `StoreBackend` allows other storage
- `discord.shardIds` splits the shards over several processes, with `bot.isPrimary`
- Commands are registered while the gateway connects, so the bot starts sooner
- Unchanged commands are no longer sent again to `discord.devGuild` either, which ran into rate limits
- `/health` and `/metrics` through `kiwi.metrics.port`, and `Metrics` for your own numbers

- `@Variable`: your own `{name}` values, with `fill`, `translate` and `Variables`
- `@Options`: a menu whose choices are read when the form opens
- `@Remember`: fill in what the user sent last time, and `forgetForm`
- `@Placeholder` works on menus too
- `@Placeholder` for the grey text of a form input, written from the label when there is none
- `@Default` to fill a form input, with `{name}`, `{username}` and `{id}`

## 2.0.0 (2026-12-27)

Forms, panels and tasks, and every module sorted into packages.

Breaking: imports changed. See [Upgrading to 2.0](https://kiwiwhale.github.io/kiwi/docs/upgrading).

- `context.form<T>()`: a data class becomes a modal and comes back filled in, with `@Field`
- Forms also take `User`, `Role`, `Channel` and `Attachment`
- `discord.errorChannel` copies logged errors to a channel
- `@Panel`: a message that is posted once and kept up to date, through `Panels`
- `@Task`: run something later, kept across restarts, through `Tasks`
- Every module is split into packages by role, with the annotations in an `annotation` package
- `DiscordBot` is split into smaller internal classes
- The REST methods of `DiscordClient` are grouped by area (`MessageApi`, `ChannelApi` and others) in place of `ServerApi` and `ManageApi`

## 1.1.0 (2026-12-27)

- Forums: `@Post` for new posts, tags, close, pin and listing posts
- `context.choose` and `context.awaitModal`, `member.can` and `member.canModerate`
- Act on objects: `message.reply()`, `channel.send()`, `member.kick()` and more
- Channel kinds (`VoiceChannel`, `ForumChannel` and others), also as command parameters
- `moveChannels` to reorder channels and move them between categories
- More on messages (type, embeds, buttons, stickers, replied and forwarded messages), channels, members, roles and servers
- Embeds can be read, not only built
- `.env` files, and a message that says where to put a missing setting
- The example and the template build one runnable jar (`shadowJar`)
- Startup check that names the privileged intent switches that are off
- `@Confirm` on commands
- Unchanged global commands are not registered again (`registerOnlyChanges`)
- Music: queue player in `kiwi-voice`, and the new `kiwi-lavalink` module
- Message search, thread search and `Flow` versions of long lists, `purge` beyond 100 messages
- `bot.events<E>()`, `awaitMessage`, `awaitReaction`
- Cache settings with `MemberCachePolicy`, `loadMembersAtStartup`
- Hidden channels are kept apart (`hiddenChannels`, `Channel.isHidden`)
- More of the REST API: application commands, emojis, stickers, entitlements, webhooks and more
- Shared rate limit buckets, the global limit, the gateway command limit and identify spacing for shards
- `AudioSource.file` and `url` take a start position and volume
- `DiscordClient.fetchMessage` is deprecated in favour of `message`
- `User`, `Member`, `Channel`, `Role`, `Guild` and `Message` have new properties: recompile code built against 1.0.0

## 1.0.0 (2026-12-27)

- `@Table`: `kiwi-exposed` creates missing tables at startup.
- Worker bots: `discord.workers` runs extra bots from the same jar, one per voice channel (`Workers`, `voice.of(worker)`, `joinVoice` in the test kit).

- `@TextCommand` chat commands with a configurable prefix
- Direct messages: `dm`, `askDm`, `awaitDirectMessage`, `directHistory`
- Per-server settings with `context.settings<T>()`
- `@RequireRole` and your own guards with `@Guard`
- Exposed module (`kiwi-exposed`): DSL and DAO, HikariCP, SQLite, PostgreSQL, MySQL, MariaDB and H2
- Starter project in `template/`
- `say`, roles and direct messages in the test kit
- `@Cron` schedules with time zones
- `@Bean` factory functions, `@Profile` and per-profile property files
- `EventPublisher` and `@EventListener` between components
- `@ExceptionHandler` for errors in commands, components and modals
- Translations from `lang/*.properties`, including kiwi's own messages
- Published to Maven Central as `io.github.kiwiwhale.kiwi`
- Voice (`kiwi-voice`): join, play, queue and record with Discord's end-to-end encryption
- Database (`kiwi-data`): queries, transactions and migrations
- Sticker uploads, soundboard, templates, onboarding, welcome screen, widget and linked roles
- Message cache with previous content on edits and deletes, `Mentionable` options
- Gateway compression
- A banner that reads KIWI
- Entity cache, member loading and permission calculation
- Typed events for nearly every gateway dispatch, with previous values on updates
- Server API: emojis, stickers, scheduled events, AutoMod, invites, stages, audit log, forum posts and more
- Polls, component emojis, selects, files and checkboxes in modals
- Command translations, user-installable commands, channel type filters, automatic sharding
- English log levels on every system language
- Core: dependency injection, configuration binding, lifecycle hooks, scheduling
- Discord: own gateway and REST client with resume and rate limit handling
- Slash, user and message commands, buttons, select menus, modals, autocomplete
- Events, embeds, Markdown helpers, permissions, cooldowns, interceptors
- File uploads in replies, updates and `DiscordClient`
- `@InvokerOnly` for buttons and select menus
- `confirm`, `paginate`, `awaitComponent` and `awaitEvent`
- `@Range`, `@Length`, `@Choices`, `@RequireBotPermission`, `@OwnerOnly`
- REST helpers for messages, channels, threads, roles and moderation, with audit log reasons
- More events, including `GuildJoin`
- `Store`, built-in `/help`, presence updates, invite link and startup banner
- Components V2 layouts and webhooks
- Test module
- Built jars in `target/`
