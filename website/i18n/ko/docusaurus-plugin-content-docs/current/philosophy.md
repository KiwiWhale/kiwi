# 철학

**타입과 함수만 쓰면, 연결은 kiwi가 합니다.** kiwi에 무엇을 넣고 어떤 모양으로 만들지는 이 여섯 가지로 정합니다.

## 1. 함수가 곧 기능

함수에 어노테이션을 붙이면 명령어, 버튼, 패널, 예약 작업이 됩니다. 따로 등록하지 않습니다.

```kotlin
@Command("ping", "Check that the bot is alive")
fun ping() = "pong"
```

## 2. 타입이 곧 화면

매개변수는 옵션이 되고 data class는 모달이 됩니다. Discord JSON이 아니라 데이터를 적습니다.

```kotlin
data class Report(val title: String, val detail: String?)

val report = context.form<Report>("Report") ?: return
```

## 3. 이름은 명사 하나

`@Command`, `@Panel`, `@Task`, `@Variable`. 무엇인지 말할 수 있으면 이름도 짐작할 수 있습니다.

## 4. 껐다 켜도 이어진다

예약 작업, 패널, 서버 설정, 기억한 폼 입력은 따로 저장하지 않아도 남습니다.

```kotlin
@Remember
data class Profile(val nickname: String, val bio: String?)
```

## 5. 일찍, 말로 실패한다

잘못 적은 선언이나 꺼진 인텐트는 알아챌 수 있는 가장 이른 때에 무엇을 고칠지 알려 줍니다.

## 6. 따로 말하지 않으면 안전하게

실수로 멘션하지 않고, 예외 내용은 로그에만 남고, 사용자가 입력한 글에는 변수를 채우지 않습니다.

## kiwi가 넣지 않는 것

- **따라갈 수 없는 마법.** 프록시나 바이트코드 생성 없이 `kotlin-reflect`만 씁니다.
- **쓰지 않는 무게.** 코어는 작게 두고, 데이터베이스·음성·음악은 따로 모듈로 둡니다.
- **같은 일을 하는 두 번째 방법.** 첫 번째 방법으로 안 될 때만 추가합니다.

`@ExceptionHandler`, `@ChannelTypes`처럼 명사 하나가 아닌 예전 이름도 있습니다. 기존 코드가 계속 컴파일되도록 그대로 두고, 이 원칙은 새 이름에 적용합니다.
