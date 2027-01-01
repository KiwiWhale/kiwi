# kiwi가 동작하는 방식

네 가지만 알면 kiwi 봇 코드는 다 읽을 수 있습니다. 이 사이트의 나머지는 전부 이 위에 있습니다.

## 1. 클래스를 쓰면 kiwi가 만듭니다

클래스에 `@Component`를 붙이면 kiwi가 시작할 때 하나를 만듭니다. 생성자를 직접 부르지 않고, 클래스 목록을 어디에
적어 둘 필요도 없습니다. `@KiwiApplication` 클래스가 있는 패키지를 kiwi가 훑습니다.

```kotlin
@KiwiApplication
class MyBot

fun main() = kiwi<MyBot>()

@Component
class Greetings {
    @Command("hello", "인사하기")
    fun hello() = "안녕하세요!"
}
```

## 2. 필요한 것은 생성자에 적습니다

생성자에 적으면 kiwi가 넣어 줍니다. 여기서 "의존성 주입"은 그게 전부입니다.

```kotlin
@Component
class Points(private val store: Store, private val client: DiscordClient)
```

`Store`, `DiscordClient`, `DiscordBot`, `CoroutineScope`, 직접 만든 컴포넌트를 모두 이렇게 받습니다.
[애플리케이션과 의존성 주입](application)에서 자세히 설명합니다.

## 3. 어노테이션이 "언제 부를지"를 정합니다

| 이렇게 쓰면 | 이럴 때 함수가 불립니다 |
|---|---|
| `@Command("ping")` | 누가 `/ping`을 입력했을 때 |
| `@Button("vote:{id}")` | 그 버튼을 눌렀을 때 |
| `@Modal("report")` | 그 입력창을 보냈을 때 |
| `@Subscribe` | 파라미터에 적은 이벤트를 디스코드가 알렸을 때 |
| `@Every("10m")` | 10분이 지날 때마다 |

함수의 파라미터가 "무엇을 받을지"입니다. `fun order(drink: String, size: Size?)`는 옵션 두 개짜리 명령어가
됩니다. 함수가 돌려주는 값이 곧 답장입니다.

## 4. 핸들러는 코루틴입니다

핸들러는 `suspend`일 수 있어서, DB나 웹 요청, 버튼 입력을 기다려도 아무것도 막히지 않습니다. 2초가 넘게 걸리면
kiwi가 디스코드에 "잠시만"을 대신 보냅니다. [코루틴](coroutines)을 참고하세요.

## 시작할 때 일어나는 일

1. 환경 변수, `.env`, `kiwi.properties`에서 설정을 읽습니다.
2. 컴포넌트를 찾아 만듭니다.
3. 핸들러를 검사합니다. 디스코드가 거절할 명령어는 여기서 이유와 함께 시작이 멈춥니다.
4. 봇이 연결되고, 바뀐 명령어만 등록하고, `@OnStart` 함수를 실행합니다.
