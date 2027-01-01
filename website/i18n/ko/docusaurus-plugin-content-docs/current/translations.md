# 번역

봇 하나로 여러 언어를 씁니다. 디스코드 앱 언어에 따라 한국어 사용자에게는 한국어, 영어 사용자에게는 영어로
답합니다. 글은 파일에 쓰고 코드에서는 키로 부릅니다. `src/main/resources/lang/`에 언어마다 파일을 하나씩 두세요.

```properties title="lang/en.properties"
greet=Hello, {name}!
```

```properties title="lang/ko.properties"
greet={name}님, 안녕하세요!
```

```kotlin
@Command("greet", "Say hello")
fun greet(context: CommandContext) = context.t("greet", "name" to context.user.username)
```

`en-GB`는 `en`을, 그다음 기본 언어(`kiwi.language`, 없으면 `en`)를 찾습니다. 없는 키는 키 이름이 그대로 보이고 로그에
한 번 남습니다. 봇 옆의 `./lang` 파일이 패키지 안의 파일보다 우선하므로 다시 빌드하지 않고 문구를 바꿀 수 있습니다.
핸들러 밖에서는 `Translations`를 주입받으세요.

## 기본 메시지

다음 키로 kiwi가 직접 보내는 말을 언어별로 바꿉니다: `kiwi.error`, `kiwi.cooldown` (`{seconds}`),
`kiwi.missingPermission`, `kiwi.missingBotPermission` (`{permissions}`), `kiwi.guildOnly`, `kiwi.notOwner`,
`kiwi.notInvoker`, `kiwi.unknown`.

명령어 이름과 설명은 `@Localized`로 번역합니다. [명령어](commands.md)를 보세요.
