# 플러그인 만들기

```kotlin
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Banner

object Banners : Plugin<BannerConfig, BannerPlugin> {
    override val handles = setOf(Banner::class)

    override fun create(application: Application, configure: BannerConfig.() -> Unit) =
        BannerPlugin(BannerConfig().apply(configure))
}

class BannerConfig {
    var line: String = "----"
}

class BannerPlugin(private val config: BannerConfig) : PluginInstance {
    override suspend fun start(handlers: List<Handler>) {
        handlers.forEach {
            println(config.line)
            it.call()
        }
    }
}

fun main() = kiwi<MyBot> {
    modules { install(Banners) }
}
```

실수가 바로 드러나도록 `start`에서 모든 핸들러를 검증하세요. 오래 걸리는 작업은 `application.scope`에서 실행하고
`stop`에서 자원을 정리합니다.
