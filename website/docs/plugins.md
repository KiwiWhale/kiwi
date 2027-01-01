# Writing a plugin

A plugin adds a new kind of annotation to kiwi. Write one when you want to say "call every function marked like
this, at this moment" and reuse that in more than one bot. `@Every` and `@Panel` work this way.

You don't need a plugin to share code between your own components: a normal `@Component` is enough.

## What you write

| Piece | What it is |
|---|---|
| An annotation | What people put on their functions |
| A `Plugin` object | The name they install, and which annotations it takes care of |
| A `PluginInstance` | Runs while the bot runs: receives the marked functions in `start`, cleans up in `stop` |

## Example: run functions when the bot starts, with a line above each

```kotlin
// 1. The annotation
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Banner

// 2. The plugin
object Banners : Plugin<BannerConfig, BannerPlugin> {
    override val handles = setOf(Banner::class)

    override fun create(application: Application, configure: BannerConfig.() -> Unit) =
        BannerPlugin(BannerConfig().apply(configure))
}

class BannerConfig {
    var line: String = "----"
}

// 3. What runs
class BannerPlugin(private val config: BannerConfig) : PluginInstance {
    override suspend fun start(handlers: List<Handler>) {
        handlers.forEach {
            println(config.line)
            it.call()
        }
    }
}
```

## Using it

Install it, then mark functions of any component.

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

## Advice

- Check every handler in `start` and throw with its `name`, so a mistake shows up at startup and not later.
- Launch long-running work in `application.scope`.
- Release what you opened in `stop`.

To have a library install itself when it is on the classpath, as `kiwi-lavalink` does, implement
`AutoConfiguration` and list it in `META-INF/services/io.github.kiwiwhale.kiwi.plugin.AutoConfiguration`.
