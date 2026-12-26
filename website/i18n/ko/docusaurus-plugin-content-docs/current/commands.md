# 명령어

## 어노테이션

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
- 지원 타입: `String`, `Int`, `Long`, `Double`, `Boolean`, `User`, `Member`, `Role`, `Channel`, `Attachment`, enum.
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
