# 플러그인 만들기

플러그인은 kiwi에 **새 어노테이션**을 더합니다. "이 표시를 붙인 함수를 이런 때에 전부 불러 줘"를 만들어 여러 봇에서
다시 쓰고 싶을 때 작성합니다. `@Every`와 `@Panel`도 이런 방식입니다.

내 컴포넌트끼리 코드를 나눠 쓰는 데는 플러그인이 필요 없습니다. 보통 `@Component`면 충분합니다.

## 만들 것 세 가지

| 조각 | 하는 일 |
|---|---|
| 어노테이션 | 사용자가 함수에 붙이는 표시 |
| `Plugin` object | 설치할 때 적는 이름. 어떤 어노테이션을 맡는지 알려 줍니다 |
| `PluginInstance` | 봇이 켜져 있는 동안 동작. `start`에서 표시된 함수를 받고, `stop`에서 정리합니다 |

## 예제: 표시한 함수를 시작할 때 구분선과 함께 실행

```kotlin
// 1. 어노테이션
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Banner

// 2. 플러그인
object Banners : Plugin<BannerConfig, BannerPlugin> {
    override val handles = setOf(Banner::class)

    override fun create(application: Application, configure: BannerConfig.() -> Unit) =
        BannerPlugin(BannerConfig().apply(configure))
}

class BannerConfig {
    var line: String = "----"
}

// 3. 실제로 도는 부분
class BannerPlugin(private val config: BannerConfig) : PluginInstance {
    override suspend fun start(handlers: List<Handler>) {
        handlers.forEach {
            println(config.line)
            it.call()
        }
    }
}
```

## 사용하기

설치한 다음, 아무 컴포넌트의 함수에 붙입니다.

```kotlin
fun main() = kiwi<MyBot> {
    modules { install(Banners) { line = "====" } }
}

@Component
class Hello {
    @Banner
    fun greet() = println("hello")
}
```

## 알아 두면 좋은 것

- `start`에서 모든 핸들러를 검사하고 `name`을 넣어 예외를 던지세요. 실수가 나중이 아니라 시작할 때 드러납니다.
- 오래 도는 작업은 `application.scope`에서 실행합니다.
- 열어 둔 것은 `stop`에서 닫습니다.

`kiwi-lavalink`처럼 클래스패스에 있기만 하면 설치되게 하려면 `AutoConfiguration`을 구현하고
`META-INF/services/io.github.kiwiwhale.kiwi.plugin.AutoConfiguration`에 적으세요.
