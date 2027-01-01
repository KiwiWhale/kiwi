# 서버별 설정

서버마다 다른 값입니다. 환영 문구, 로그 채널, 기능 켜고 끄기 같은 것입니다. 모든 속성에 기본값이 있는 data class로
만들면, 지금 서버의 값을 kiwi가 읽고 저장합니다.

```kotlin
data class WelcomeSettings(val message: String = "환영해요!", val channel: String? = null)

@Component
class Welcome {
    @Command("welcome", "환영 문구 보기")
    fun show(context: CommandContext) = context.settings<WelcomeSettings>().message

    @GuildOnly
    @RequirePermission(Permission.MANAGE_GUILD)
    @Command("set-welcome", "환영 문구 바꾸기")
    fun set(context: CommandContext, message: String): String {
        context.updateSettings<WelcomeSettings> { it.copy(message = message) }
        return "저장했어요."
    }
}
```

- `settings`는 저장한 값이 없거나 DM이면 기본값을 돌려줍니다.
- `updateSettings`는 읽기, 변경, 저장을 한 번에 합니다. 서버 안에서만 쓸 수 있습니다.
- 핸들러 밖에서는 `GuildSettings`를 주입받아 서버 ID로 `get`, `update`, `reset`을 호출합니다.
- 속성에는 `String`, `Int`, `Long`, `Double`, `Boolean`, `Duration`, enum과 이들의 `List`, `Set`을 쓸 수 있습니다.

설정은 [Store](store.md)에 저장됩니다. 데이터가 많거나 검색해야 하면 [데이터베이스](exposed.md)를 쓰세요.

## 폼으로 바꾸기

`editSettings`는 저장된 값이 채워진 모달을 열고, 보낸 내용을 저장합니다. 값마다 명령어를 만들 필요가 없습니다.

```kotlin
@GuildOnly
@RequirePermission(Permission.MANAGE_GUILD)
@Command("setup", "설정 바꾸기")
suspend fun setup(context: CommandContext) {
    context.editSettings<WelcomeSettings>("환영 인사") ?: return
    context.reply("저장했습니다.", ephemeral = true)
}
```

[폼](forms.md)의 규칙을 그대로 따릅니다. 프로퍼티는 25개까지이고, 첫 응답이어야 합니다. 비워 둔 칸은 기본값으로
돌아갑니다. 목록은 쉼표로 나누므로 값 안에는 쉼표를 넣을 수 없습니다.
