# 폼

팝업 창 하나로 값을 여러 개 받습니다. 원하는 것을 data class로 적으면 kiwi가 입력 칸을 그리고, 입력값을 검사하고, 객체로
돌려줍니다. id도, 파싱도 없습니다. 생성자 프로퍼티 하나가 입력 칸 하나입니다.

```kotlin
enum class Reason { SPAM, ABUSE, OTHER }

data class Report(
    val title: String,
    @Field("What happened", long = true) val detail: String?,
    val reason: Reason = Reason.OTHER,
)

@Command("report", "Report something")
suspend fun report(context: CommandContext) {
    val report = context.form<Report>("Report") ?: return
    context.reply("Got ${report.title} (${report.reason})", ephemeral = true)
}
```

| 프로퍼티 | 입력 칸 |
|---|---|
| `String`, `Int`, `Long`, `Double` | 텍스트 칸, `long = true`면 여러 줄 |
| `Duration` | 텍스트 칸, `10m`이나 `1h 30m`처럼 입력 |
| 글자, 숫자, 시간, enum의 `List`와 `Set` | 텍스트 칸, 쉼표로 구분 |
| `Boolean` | 체크박스 |
| enum | 10개까지는 라디오, 25개까지는 메뉴 |
| `User`, `Role`, `Channel` | 선택 메뉴 |
| `Attachment` | 파일 올리기 |
| `Color` | Discord 색상 선택기. 임베드에는 `color.rgb`를 쓰고, `@Default("#9BD33F")`로 미리 고를 수 있습니다 |

- nullable이거나 기본값이 있는 프로퍼티는 비워 둘 수 있습니다.
- `@Range`와 `@Length`로 입력값을 검사합니다. 맞지 않으면 사용자에게 알리고 `form`은 null을 돌려줍니다. 문구는 lang 파일의 `kiwi.invalidField`로 바꿉니다.
- `context.form("Edit", report)`는 기존 객체의 값을 채워서 보여 줍니다.
- 프로퍼티는 1~25개입니다. 모달 하나에는 5개까지라, 더 길면 다음 모달로 이어집니다(아래 참고).
- 첫 응답이어야 하므로 답장, defer, 오래 걸리는 작업보다 먼저 호출하고, `@Confirm`과 함께 쓰지 않습니다.

## 긴 폼

프로퍼티가 5개를 넘으면 적은 순서대로 5개씩 묻습니다. Discord는 모달에서 바로 다음 모달을 열 수 없어서, 본인에게만
보이는 **계속** 버튼을 거치며 제목에는 `(1/2)`가 붙습니다.

- 마지막 페이지를 보내기 전에는 아무것도 반환하거나 기억하지 않습니다.
- 실수로 닫은 모달은 같은 버튼으로 다시 열 수 있습니다.
- 버튼 글자는 [번역](translations) 파일의 `kiwi.next`입니다.

## 테스트에서 폼 검사하기

폼 클래스는 누군가 열 때 처음 읽힙니다. `checkForm`은 그 전에 읽어서, 물어볼 수 없는 타입이나 대응하는 함수가 없는
`@Options`, `{이름}`이 있으면 실패합니다.

```kotlin
@Test
fun formsCanBeShown() = kiwiTest<MyBot> {
    bot.checkForm<Order>()
}
```

## 실행 중에 정하는 선택지와 기억

```kotlin
@Component
class Shop {
    @Options("fruits")
    fun fruits() = listOf("kiwi", "mango")
}

@Remember
data class Order(
    @Options("fruits") val fruit: String,
    val memo: String?,
)
```

- `@Options`는 같은 이름의 함수가 돌려준 목록을 메뉴로 보여 줍니다(최대 25개). 함수는 `User`, `Member?`를 받을 수 있고 `suspend`여도 됩니다.
- `@Remember`는 지난번에 보낸 값을 다시 채웁니다. 클래스에 붙이면 전부, 프로퍼티에 붙이면 그 칸만입니다. 사용자별로 [저장소](store)에 남고 `context.forgetForm<Order>()`로 지웁니다.
- 채우는 순서는 넘긴 객체, 기억한 값, `@Default`입니다.
- 선택 메뉴(User, Role, Channel, `@Options`, enum)에도 `@Placeholder`를 쓸 수 있습니다.
- 글 안의 `{coins}` 같은 값은 [변수](variables)를 보세요.

## 미리 채우기

```kotlin
data class Profile(
    @Default("{name}") val nickname: String,
    @Default("AAA") val code: String?,
)
```

창이 열릴 때 칸에 미리 적혀 있는 글입니다. `{name}`은 서버에서의 이름, `{username}`은 계정 이름, `{id}`는 사용자 ID입니다. 텍스트와 숫자 칸에만 쓸 수 있고, `context.form("Edit", profile)`처럼 객체를 넘기면 그 값이 우선합니다.

## 힌트 문구

```kotlin
data class Profile(
    @Placeholder("이름을 입력해주세요.") val name: String,
    val bio: String?,
)
```

빈 칸에 회색으로 보이는 글입니다. 적지 않으면 kiwi가 라벨로 만들어 줍니다. 필수가 아닌 칸(nullable이거나 기본값이 있는 칸)에는 `(선택)`이 붙습니다. 자동 문구는 lang 파일의 `kiwi.placeholder`, `kiwi.placeholderOptional`(`{field}`)로 바꿉니다.

## 사람과 파일 고르기

```kotlin
data class Punish(
    val target: User,
    val role: Role?,
    @ChannelTypes(ChannelType.TEXT) val channel: Channel?,
    val proof: Attachment?,
)

val punish = context.form<Punish>("Punish") ?: return
```

선택 메뉴와 파일 칸은 기존 객체를 넘겨도 빈 상태로 시작합니다.
