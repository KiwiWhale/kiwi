# 누가 실행할 수 있나

핸들러 앞에 세우는 규칙입니다. 어떤 권한이 필요한지, 얼마나 자주 쓸 수 있는지, 서버나 음성 채널에 있어야 하는지를
정합니다. 어노테이션을 붙이면 kiwi가 함수를 실행하기 전에 확인하고, 안 되는 이유를 사용자에게 알려 줍니다.

```kotlin
@Component
class Admin {
    @GuildOnly
    @Cooldown(10)
    @RequirePermission(Permission.MANAGE_MESSAGES)
    @Command("announce", "Post an announcement")
    fun announce(text: String) = text
}
```

`@RequirePermission`은 멤버 권한을 검사하고, 기본적으로 권한이 없는 사람에게는 명령어를 숨깁니다. 관리자는 항상
통과합니다. 버튼, 선택 메뉴, 모달 핸들러에도 쓸 수 있습니다. 쿨다운은 사용자별이며 메모리에 저장됩니다.

## 인터셉터와 오류

```kotlin
fun DiscordConfig.logging() {
    commands {
        intercept { context, proceed ->
            println("${context.user.username} used the bot")
            proceed()
        }
        onError { _, error -> println("Report this: $error") }
    }
}
```

핸들러가 예외를 던지면 자세한 내용은 로그에만 남고 사용자에게는 일반 메시지만 보입니다.

## 안내 문구 바꾸기

```kotlin
kiwi<MyBot> {
    messages.error = "문제가 생겼어요."
    messages.missingPermission = "권한이 없어요."
    messages.cooldown = { "${it}초 뒤에 다시 시도하세요." }
}
```

## 봇 권한과 소유자

`@RequireBotPermission`은 봇에게 권한이 없으면 핸들러를 실행하지 않고 알려 주며, 시작할 때 출력하는 초대 링크에도
그 권한이 들어갑니다. `@OwnerOnly`는 `discord.owners`(쉼표 구분)나 `owners.add(id)`에 있는 사용자만 허용합니다.

## 역할

```kotlin
@Component
class Staff {
    @RequireRole("Moderator", "123456789012345678")
    @Command("lock", "채널 잠그기")
    fun lock() = "잠갔어요."
}
```

`@RequireRole`에는 역할 이름이나 ID를 적습니다. 하나만 있으면 통과하고, 관리자는 항상 통과합니다.

## 직접 만드는 검사

```kotlin
@Target(AnnotationTarget.FUNCTION)
@Guard(PremiumCheck::class)
annotation class Premium

@Component
class PremiumCheck(private val store: Store) : GuardCheck<Premium> {
    override suspend fun refuse(context: CallContext, annotation: Premium): String? =
        if (store["premium.${context.user.id}"] != null) null else "프리미엄 전용이에요."
}

@Component
class Extras {
    @Premium
    @Command("gold", "프리미엄 전용")
    fun gold() = "반짝!"
}
```

보여 줄 문구를 돌려주면 막고, `null`이면 통과합니다. 어노테이션에 값을 넣으면 검사에서 `annotation`으로 읽습니다.

## 실행 전에 묻기

```kotlin
@Command("wipe", "전부 삭제")
@Confirm("정말 전부 삭제할까요?", yes = "삭제", no = "취소")
fun wipe() = "삭제했습니다."
```

다른 검사를 먼저 합니다. 명령어를 실행한 사람만 답할 수 있고, 동의해야 함수가 실행됩니다. 1분 동안 답이 없으면
실행하지 않습니다. 슬래시·유저·메시지 명령어에서 동작합니다.

## 같은 음성 채널

```kotlin
@SameVoice
@Command("skip", "이 곡 건너뛰기")
fun skip(context: CommandContext) = player(context).skip()
```

호출한 사람이 음성 채널에 있어야 하고, 봇이 어느 채널에 있다면 같은 채널이어야 합니다. 안내 문구는
`messages.voiceChannel`이나 `kiwi.voiceChannel`로 바꿉니다.

## 시간 제한과 중복 실행 막기

`@Timeout("10s")`은 너무 오래 걸리는 핸들러를 멈추고, `@Lock`은 첫 실행이 끝나기 전의 두 번째 실행을 거절합니다.
[코루틴](coroutines)을 참고하세요. 안내 문구는 `messages.timeout`, `messages.busy`입니다.

## 재시작해도 쿨다운 유지

쿨다운과 `@Lock`은 메모리에 있습니다. `kiwi-data`와 `database.url`이 있으면 `kiwi.leases=database`로 DB에 둘 수
있습니다. 재시작해도 남고, 봇의 모든 프로세스가 함께 셉니다.
