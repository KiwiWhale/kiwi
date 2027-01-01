# 객체 다루기

메시지에 바로 답장하고, 멤버를 바로 내보내고, 채널에 바로 보낼 수 있습니다. 객체를 이미 가지고 있다면 id와 client를
넘겨 가며 쓸 필요가 없습니다. 지금 코루틴이 어느 봇의 것인지 kiwi가 알고 있습니다.

## 가지고 있는 객체에서 바로 하기

메시지, 채널, 멤버, 유저에서 바로 동작을 부를 수 있습니다. 지금 코루틴이 어느 봇의 것인지 kiwi가 알고 있습니다.

```kotlin
import io.github.kiwiwhale.kiwi.discord.action.*

@Component
class Greeter {
    @Subscribe
    suspend fun greet(event: MessageCreate) {
        val message = event.message
        if (message.content != "hi") return
        message.react("👋")
        message.reply("hello")
    }
}
```

| 대상 | 함수 |
|---|---|
| `Message` | `reply` `edit` `delete` `react` `unreact` `pin` `unpin` `startThread` `refresh` |
| `Channel` | `send` `message` `history` `purge` `delete` |
| `Member` | `timeout` `removeTimeout` `kick` `ban` `addRole` `removeRole` `setNickname` `moveTo` |
| `User` | `directMessage` |

`io.github.kiwiwhale.kiwi.discord.action`의 확장 함수라서 IDE가 import를 넣어 줍니다.
한 프로세스에서 봇을 여러 개 실행하면서 코루틴을 직접 시작했다면, 원하는 봇의 `DiscordClient`를 사용하세요.

## 메시지에 담긴 정보

`type`, `embeds`, `components`(`allComponents()`는 줄을 펼쳐 줍니다), `stickers`, 답장한 원문인
`referencedMessage`, 전달된 메시지인 `forwarded`가 있습니다. 다른 사람 메시지의 글, 임베드, 버튼은
Message Content 인텐트가 있어야 읽을 수 있습니다.

## 채널 종류

`TextChannel`, `VoiceChannel`, `ThreadChannel`, `ForumChannel`, `CategoryChannel`, 그리고 채팅이 있는 모든
채널인 `MessageChannel`이 있습니다. 명령어 매개변수로 쓰면 디스코드가 그 종류의 채널만 보여 줍니다.

```kotlin
@Command("room", "Describe a voice channel")
fun room(room: VoiceChannel) = "${room.name}: up to ${room.userLimit} people"

@Command("ask", "Open a post in the forum")
suspend fun ask(forum: ForumChannel, title: String): String {
    val post = forum.post(title, "Tell us more here.", "question")
    return "Opened ${post.mention}"
}
```

다른 곳에서는 `channel.typed`나 `channel.asKind<VoiceChannel>()`을 사용합니다. 기존의 `Channel`도 그대로 쓸 수 있습니다.

디스코드는 명령어에 채널 정보의 일부만 보냅니다. 나머지는 kiwi가 [캐시](cache.md)에서 채우므로, 인원 제한이나
포럼 태그를 읽으려면 `GUILDS` 인텐트와 채널 캐시가 필요합니다.

## 채널 순서 바꾸기

```kotlin
client.moveChannels(
    guildId,
    listOf(
        ChannelMove(rulesId, position = 0),
        ChannelMove(chatId, parentId = categoryId, syncPermissions = true),
    ),
)
```

## 사용자에게 물어보기

`choose`는 버튼을 보여 주고, 선택지가 다섯 개를 넘으면 메뉴를 보여 줍니다. `awaitModal`은 `@Modal` 함수 없이
동작합니다. 돌려받은 객체로 응답하고, 명령어 함수는 아무것도 반환하지 않으면 됩니다.

```kotlin
@Command("report", "Report something")
suspend fun report(context: CommandContext) {
    val kind = context.choose("What is it?", "Bug", "Idea") ?: return
    context.followUp { content = "Thanks for the $kind" }
}

@Command("feedback", "Send feedback")
suspend fun feedback(context: CommandContext) {
    val form = context.awaitModal("Feedback") { short("title", "Title") } ?: return
    form.reply("Got: ${form.field("title")}")
}
```

## 권한

`member.can(Permission.SEND_MESSAGES, channel)`과 `member.canModerate(other)`는 [캐시](cache.md)를 보고 답합니다.

## 서버와 그 밖의 객체

`Guild`에서 `createChannel`, `createRole`, `members()`, `ban`, `invites()`, `createEmoji`, `createEvent` 등을 바로
부릅니다. 채널에는 `edit`, `setPermissions`, `createInvite`, `createWebhook`, 메시지에는 `forward`, `publish`,
`clearReactions`, 멤버에는 `mute`, `deafen`, `setRoles`가 있습니다.
