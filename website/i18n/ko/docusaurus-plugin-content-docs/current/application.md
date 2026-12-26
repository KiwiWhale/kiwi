# 애플리케이션과 의존성 주입

```kotlin
interface Greeter {
    fun greet(name: String): String
}

@Primary
@Component
class FriendlyGreeter : Greeter {
    override fun greet(name: String) = "Hello, $name!"
}

@Component
class Welcome(private val greeter: Greeter) {
    @OnStart
    fun ready() = println(greeter.greet("kiwi"))
}
```

## 규칙

- 모든 컴포넌트는 싱글톤이며 시작할 때 만들어집니다.
- 의존성은 주 생성자로 받습니다. 맞는 대상이 없으면 기본값이 있는 파라미터는 기본값을 씁니다.
- 구현이 여러 개면 하나에 `@Primary`를 붙입니다. 전부 받으려면 `List<Greeter>`를 요청합니다.
- 순환 의존성이 있으면 순환 경로를 보여주고 시작을 중단합니다.
- `application.provide(instance)`로 직접 만든 객체를 넣을 수 있고, 스캔한 클래스보다 우선합니다.
- `@OnStart`는 모든 플러그인이 시작된 뒤, `@OnStop`은 종료되기 전에 실행됩니다.

## 모듈 분리

설정을 확장 함수로 나눕니다.

```kotlin
fun DiscordConfig.moderation() {
    commands {
        slash("rules", "Show the rules") {
            execute { "Be kind." }
        }
    }
}

fun main() = kiwi<MyBot> {
    moderation()
}
```
