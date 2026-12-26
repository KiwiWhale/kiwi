# 권한, 쿨다운, 오류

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
