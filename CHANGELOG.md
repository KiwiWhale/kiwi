# Changelog

## 0.1.0 (unreleased)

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
