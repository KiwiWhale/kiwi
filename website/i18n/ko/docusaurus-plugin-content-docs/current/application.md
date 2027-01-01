# 애플리케이션과 의존성 주입

내 클래스가 어떻게 만들어지고 서로 전달되는지 설명합니다. 컴포넌트가 다른 컴포넌트를 써야 할 때, 사이에 인터페이스를
두고 싶을 때, 어노테이션을 붙일 수 없는 라이브러리 객체가 필요할 때 읽으세요.

요약하면, 클래스에 `@Component`를 붙이고 필요한 것을 생성자에 적으면 됩니다.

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

## 빈

직접 만들지 않은 클래스에는 `@Component`를 붙일 수 없습니다. 대신 `@Bean` 함수에서 만드세요.

```kotlin
@Component
class HttpSetup {
    @Bean
    fun http(): HttpClient = HttpClient.newHttpClient()
}

@Component
class Weather(private val http: HttpClient)
```

빈 함수의 매개변수는 생성자 매개변수처럼 주입됩니다. `@Primary`와 `@Profile`도 붙일 수 있습니다.
핸들러 어노테이션은 빈이 반환한 객체가 아니라 `@Component` 클래스에 둡니다.

## 이벤트

`EventPublisher`를 주입받으면 서로 의존하지 않고도 다른 컴포넌트에게 일이 생겼다고 알릴 수 있습니다.

```kotlin
data class LevelUp(val userId: String, val level: Int)

@Component
class Levels(private val events: EventPublisher) {
    suspend fun gain(userId: String) = events.publish(LevelUp(userId, 2))
}

@Component
class Rewards(private val store: Store) {
    @EventListener
    fun reward(event: LevelUp) {
        store.increment("coins.${event.userId}", 100)
    }
}
```

리스너는 매개변수 타입으로 정해집니다. `publish`는 리스너를 함께 실행하고 모두 끝나면 돌아옵니다. 실패한 리스너는
로그에 남고 나머지는 계속 실행됩니다.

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
