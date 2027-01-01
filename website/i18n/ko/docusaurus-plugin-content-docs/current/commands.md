# 슬래시 명령어

사람들이 `/` 뒤에 치는 명령어입니다. 함수를 만들고 `@Command`를 붙이면, 파라미터가 디스코드에 보이는 옵션이 되고 타입
검사도 디스코드가 합니다.

## 어노테이션으로 만들기

```kotlin
enum class Size { SMALL, LARGE }

@Component
class Orders {
    @Command("order", "Order a drink")
    fun order(
        @Option("What to drink") drink: String,
        size: Size = Size.SMALL,
        @Option("Extra note") note: String?,
    ) = "One ${size.name.lowercase()} $drink."

    @Command("tag add", "Create a tag")
    fun addTag(name: String) = "Added $name."

    @UserCommand("Say hi")
    fun hi(user: User) = "Hi, ${user.displayName}!"

    @MessageCommand("Count letters")
    fun count(message: Message) = "${message.content.length} characters"

    @Autocomplete("order", "drink")
    fun drinks(input: String) = listOf("coffee", "tea").filter { it.startsWith(input) }
}
```

- 파라미터 이름이 옵션 이름이 됩니다(`userName`은 `user_name`). `@Option(name = "...")`으로 바꿀 수 있습니다.
- nullable이거나 기본값이 있으면 선택 옵션입니다.
- 지원 타입: `String`, `Int`, `Long`, `Double`, `Boolean`, `User`, `Member`, `Role`, `Channel`, `Mentionable`, `Attachment`, enum.
- `Duration`은 `10m`, `1h 30m`, `2d`처럼 입력합니다. 시간이 아닌 글에는 `kiwi.invalidField`로 답합니다.
- `String`, 숫자, `Boolean`을 감싼 `value class`도 됩니다. `init`의 검사가 함수보다 먼저 실행됩니다.

  ```kotlin
  @JvmInline
  value class Coins(val amount: Int) {
      init { require(amount > 0) }
  }

  @Command("pay", "코인 내기")
  fun pay(amount: Coins) = "${amount.amount}개를 냈습니다"
  ```
- `CommandContext` 파라미터를 추가하면 호출자, 서버, 답장 함수를 쓸 수 있습니다.

## DSL

```kotlin
fun main() = kiwi<MyBot> {
    commands {
        slash("roll", "Roll a dice") {
            val sides = integer("sides", "Number of sides").optional()
            cooldown = 3.seconds
            execute { "You rolled ${(1..(this[sides] ?: 6)).random()}." }
        }
    }
}
```

## 응답

`String`, `OutgoingMessage`, `Embed`를 반환하거나 `context.reply`를 호출합니다. 핸들러가 `autoDeferAfter`(2초)보다
오래 걸리면 kiwi가 대신 defer합니다. `@Ephemeral`을 붙이면 답장과 defer가 호출자에게만 보입니다. 아무것도 반환하지
않으면 본인만 보이는 ✅로 응답합니다.

## 등록

명령어는 시작할 때 등록되며 기존 목록을 교체합니다. 선언된 명령어가 없으면 아무것도 바꾸지 않습니다.

## 옵션 규칙

```kotlin
@Command("tag", "태그 만들기")
fun tag(
    @Length(min = 2, max = 30) name: String,
    @Range(min = 1, max = 10) priority: Int = 1,
    @Choices("public", "private") visibility: String = "public",
) = "$name $priority $visibility"
```

DSL에서는 `.range(1, 10)`, `.length(2, 30)`, `.choices(...)`를 사용합니다.

## 도움말

`kiwi<MyBot> { }`에서 `helpCommand = true`로 설정하면 슬래시 명령 목록을 보여 주는 `/help`가 추가됩니다.

## 다국어, 사용자 설치, 채널 제한

```kotlin
@Component
class Weather {
    @Command("weather", "Show the weather")
    @Localized("ko", "날씨", "날씨를 보여줍니다")
    @UserInstall
    fun weather(
        @Localized("ko", "도시") city: String,
        @ChannelTypes(ChannelType.TEXT) channel: Channel? = null,
    ) = "$city ${channel?.mention.orEmpty()}"
}
```

- `@Localized`는 해당 언어 사용자에게 보이는 명령어와 옵션 이름을 바꿉니다. 여러 번 붙일 수 있습니다.
- `@UserInstall`은 사용자가 자기 계정에도 명령어를 설치할 수 있게 합니다. 전역 명령어에만 적용되므로
  `discord.devGuild`를 비우고, Developer Portal에서 사용자 설치를 켜세요.
- `@ChannelTypes`는 `Channel` 옵션에서 고를 수 있는 채널 종류를 제한합니다.

## 재시작

명령어는 저장소에 기억해 둔 지난 실행과 다를 때만 Discord에 보냅니다. `discord.devGuild`에서는 봇을 내보내면 명령어가
지워지므로, 아직 남아 있는지도 Discord에 물어봅니다. 다른 프로그램이 명령어를 바꿨다면 `registerOnlyChanges = false`로
매번 보낼 수 있습니다.

## 바뀌는 답장

`Flow`를 돌려주면 작업이 진행되는 대로 답장을 고칩니다. [코루틴](coroutines)을 참고하세요.
