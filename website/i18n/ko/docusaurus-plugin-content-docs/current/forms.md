# 폼

클래스가 곧 입력창입니다. 생성자 프로퍼티가 모달의 입력 칸이 되고, 결과는 객체로 돌아옵니다.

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
| `Boolean` | 체크박스 |
| enum | 10개까지는 라디오, 25개까지는 메뉴 |
| `User`, `Role`, `Channel` | 선택 메뉴 |
| `Attachment` | 파일 올리기 |

- nullable이거나 기본값이 있는 프로퍼티는 비워 둘 수 있습니다.
- `@Range`와 `@Length`로 입력값을 검사합니다. 맞지 않으면 사용자에게 알리고 `form`은 null을 돌려줍니다. 문구는 lang 파일의 `kiwi.invalidField`로 바꿉니다.
- `context.form("Edit", report)`는 기존 객체의 값을 채워서 보여 줍니다.
- 프로퍼티는 1~5개입니다. Discord 모달의 제한입니다.
- 첫 응답이어야 하므로 답장, defer, 오래 걸리는 작업보다 먼저 호출하고, `@Confirm`과 함께 쓰지 않습니다.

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
