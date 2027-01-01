# 글 속의 변수

글에 `{coins}`라고 쓰면 보는 사람의 값으로 바뀝니다. 코드로 만들지 않는 글, 즉 폼의 힌트, 언어 파일, 관리자가 적은
안내문에 편리합니다. `@Variable`로 직접 만듭니다.

```kotlin
@Component
class Economy(private val store: Store) {
    @Variable("coins")
    fun coins(user: User) = store.getInt("coins.${user.id}")
}
```

```kotlin
data class Bet(
    @Default("{coins}") val amount: Int,
    @Placeholder("{name}, {coins}") val memo: String?,
)
```

| 기본 제공 | 값 |
|---|---|
| `{name}` | 서버에서의 이름 |
| `{username}` | 계정 이름 |
| `{id}` | 사용자 ID |
| `{server}` | 서버 이름 |

`@Variable` 함수는 `User`와 `Member?`를 받을 수 있고 `suspend`여도 됩니다.

## 채워지는 곳

- `@Placeholder`, `@Default`, 폼 제목
- 직접 채우는 글과 `translate`로 읽는 lang 파일

```kotlin
context.reply(context.fill("{name}: {coins}"))
context.reply(context.translate("wallet"))
```

패널에는 사용자가 없습니다. `Variables`를 주입받아 `variables.fill(text, guildId = guildId)`를 부르세요.

:::caution

직접 쓴 글만 채우세요. 값은 한 번만 넣고 다시 채우지 않지만, 사용자가 입력한 메시지를 채우면 변수 값을 엿볼 수 있게 됩니다.

:::

폼은 3초 안에 열려야 하므로 이 함수는 빠르게 끝나야 합니다.

## 속도

Discord는 폼이 3초 안에 열려야 받아 줍니다. 약 1.5초가 지나도 끝나지 않는 `@Variable`, `@Options` 함수는 기다리지
않습니다. 글자는 비워 두고 메뉴는 선택지가 없는 것으로 보며, 함수 이름을 담은 경고를 남깁니다. 오래 걸리는 값은
캐시하세요. `context.fill`처럼 다른 곳에서는 끝날 때까지 기다립니다.
