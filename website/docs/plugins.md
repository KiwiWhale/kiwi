# Writing a plugin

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

Validate every handler in `start` so that mistakes show up immediately. Launch long-running work in
`application.scope` and release resources in `stop`.
