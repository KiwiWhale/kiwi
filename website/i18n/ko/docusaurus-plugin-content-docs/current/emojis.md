# 이모지

`src/main/resources/emojis/`에 그림을 넣으면 봇 전용 이모지가 됩니다. 서버의 이모지 칸을 쓰지 않고 모든 서버에서
쓸 수 있고, 개발자 포털에 손으로 올릴 필요도 없습니다.

```text
src/main/resources/emojis/
  play.png
  pause.png
```

시작할 때 파일 이름(`play`, `pause`)으로 한 번만 올립니다. 그다음 `Emojis`를 받아 씁니다.

```kotlin
@Component
class Player(private val emojis: Emojis) {
    @Command("player", "플레이어 보기")
    fun player() = message {
        content = "${emojis.of("play")} 준비 완료"
        row {
            button("play", "", emoji = emojis.of("play"))
            button("pause", "일시정지", emoji = emojis.of("pause"))
        }
    }
}
```

| 호출 | 돌려주는 것 |
|---|---|
| `emojis.of("play")` | 메시지, 버튼, 메뉴에 넣는 `<:play:id>` 글자. 없으면 null |
| `emojis["play"]` | id가 담긴 `Emoji`. 없으면 null |

- 이름은 영문, 숫자, `_`로 2~32자입니다. png, jpg, gif, webp 파일이며 256 KiB까지입니다.
- 이미 있는 이모지는 다시 올리지 않습니다. 그림을 바꾸려면 파일 이름을 바꾸세요.
- 애플리케이션에 원래 있던 이모지도 찾을 수 있습니다.
