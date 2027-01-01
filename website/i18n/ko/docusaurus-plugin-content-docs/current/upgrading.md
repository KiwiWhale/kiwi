# 업그레이드

3.x 안에서는 공개 API를 추가만 하고 빌드가 이를 검사합니다. 더 높은 3.x 버전으로 올려도 봇 코드는 깨지지 않습니다.

## 3.2에서 새로워진 것

코드를 고칠 필요는 없습니다. 추가된 것: [resources 이모지](messages.md#emojis), `Flow` 답변, `@Timeout`, `@Lock`,
`quietly`([코루틴](coroutines)), `@SameVoice`와 `VoiceEmpty`([음성](voice)), [라이브 메시지](panels),
`deleteAfter`, `updateOrReply`, `store.save` / `load`, `CoroutineScope` 주입, `editBanner`, 재시작 뒤
[음악 이어 재생](voice.md#music).

## 3.0으로

2.x용으로 쓴 봇 코드는 그대로 컴파일됩니다. 버전을 `3.0.0`으로 바꾸고 다시 빌드하세요.

- 테스트는 import의 `kotlin.test.`를 `io.github.kiwiwhale.kiwi.check.`로 바꾸면 [kiwi-check](testing)로 옮겨집니다
  (`Test`는 `check.annotation`에 있습니다). 의존성을 남기면 kotlin.test도 계속 됩니다.
- `choose`, `confirm`, `paginate`, `awaitComponent`, `@Confirm`을 `!` 명령어에서도 쓸 수 있습니다
- `form`, `showModal`, `editSettings`는 슬래시 명령어와 컴포넌트가 함께 쓰는 `FormContext`로 옮겼습니다

## 2.0으로

2.0은 모든 클래스를 역할별 패키지로 나눴습니다. 동작과 메서드 이름은 그대로라서 import만 바꾸면 됩니다.

기존 `io.github.kiwiwhale.kiwi` import를 지우고 IDE에서 다시 추가하세요(Alt+Enter, 맥은 Option+Return).

### 패키지 위치

| 패키지 (`io.github.kiwiwhale.` 뒤) | 들어 있는 것 |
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

`start`, `kiwi`, `Application`, `KiwiException`, `kiwiTest`, `TestUser`, `Database`(kiwi-data), `ExposedDatabase`는 위치가 같습니다.

### 그 밖에 바뀐 것

- `discord.*` 같은 와일드카드 import는 하위 패키지까지 가져오지 않습니다.
- `DiscordClient`의 REST 메서드는 `MessageApi`, `ChannelApi`, `MemberApi` 같은 인터페이스로 묶였고, `ServerApi`와 `ManageApi`는 없어졌습니다. `client.send(...)` 같은 호출은 그대로입니다.
- 1.x로 컴파일한 코드는 다시 컴파일해야 합니다.
