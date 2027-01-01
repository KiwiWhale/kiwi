package io.github.kiwiwhale.kiwi

import io.github.kiwiwhale.kiwi.annotation.*
import io.github.kiwiwhale.kiwi.annotation.EventListener
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.di.Container
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.di.scan
import io.github.kiwiwhale.kiwi.di.scanComponents
import io.github.kiwiwhale.kiwi.event.EventPublisher
import io.github.kiwiwhale.kiwi.i18n.Translations
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.log.useDebugLog
import io.github.kiwiwhale.kiwi.metrics.Metrics
import io.github.kiwiwhale.kiwi.metrics.MetricsServer
import io.github.kiwiwhale.kiwi.plugin.AutoConfiguration
import io.github.kiwiwhale.kiwi.plugin.Plugin
import io.github.kiwiwhale.kiwi.plugin.PluginInstance
import io.github.kiwiwhale.kiwi.store.Store
import io.github.kiwiwhale.kiwi.store.StoreProvider
import io.github.kiwiwhale.kiwi.time.KiwiTime
import kotlinx.coroutines.*
import java.nio.file.Path
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.reflect.KClass
import kotlin.reflect.KVisibility
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.hasAnnotation
import kotlin.reflect.full.memberFunctions

class Application(val root: KClass<*>, val configuration: Configuration = Configuration.load()) {
    private val log = Log("kiwi")
    private val plugins = LinkedHashMap<Plugin<*, *>, PluginInstance>()
    private val started = ArrayList<PluginInstance>()
    private var stopHandlers: List<Handler> = emptyList()
    private val stopped = AtomicBoolean()
    private val resources = ArrayList<AutoCloseable>()

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // What components get when they ask for a CoroutineScope.
    private val componentScope = CoroutineScope(
        scope.coroutineContext + SupervisorJob(scope.coroutineContext.job) +
            CoroutineExceptionHandler { _, failure -> log.error("A background task failed", failure) },
    )

    /** Completes once every plugin and `@OnStart` function has run. */
    internal val ready = CompletableDeferred<Unit>()
    val container = Container(configuration)
    val events = EventPublisher()

    /** The clock for schedules, cooldowns and timeouts. Replace it before starting. */
    var time: KiwiTime = KiwiTime.System
    val metrics = Metrics()

    /** Where `/health` and `/metrics` are served, or null while `kiwi.metrics.port` is not set. */
    var metricsPort: Int? = null
        private set
    val translations = Translations(root.java.classLoader, configuration["kiwi.language"] ?: "en")

    init {
        container.provide(configuration)
        container.provide(this)
        container.provide(componentScope)
        val store = openStore()
        container.provide(store)
        resources.add(store)
        container.provide(events)
        container.provide(metrics)
        container.provide(translations)
    }

    /**
     * Tells apart processes that share one store, so that each runs only its own `@Task`s.
     * `kiwi.instance`, or set by the Discord plugin for a process that doesn't hold shard 0.
     */
    var instance: String = configuration["kiwi.instance"].orEmpty()

    // `kiwi.store` is the name of a backend such as `database`, or the path of the file.
    private fun openStore(): Store {
        val wanted = configuration["kiwi.store"] ?: "data/store.properties"
        val provider = ServiceLoader.load(StoreProvider::class.java, root.java.classLoader).firstOrNull { it.name == wanted }
        if (provider != null) return Store(provider.create(configuration))
        if (wanted == "database") throw KiwiException("kiwi.store=database needs the kiwi-data module")
        return Store(Path.of(wanted))
    }

    fun <C : Any, P : PluginInstance> install(plugin: Plugin<C, P>, configure: C.() -> Unit = {}): P {
        if (plugin in plugins) throw KiwiException("${plugin::class.simpleName} is already installed")
        return plugin.create(this, configure).also { plugins[plugin] = it }
    }

    fun isInstalled(plugin: Plugin<*, *>): Boolean = plugin in plugins

    /** Closes [resource] after every plugin has stopped, so running handlers can still use it. */
    fun closeOnStop(resource: AutoCloseable) {
        resources.add(resource)
    }

    @Suppress("UNCHECKED_CAST")
    fun <C : Any, P : PluginInstance> plugin(plugin: Plugin<C, P>): P =
        plugins[plugin] as P? ?: throw KiwiException("Install ${plugin::class.simpleName} first")

    /** Classes under the application's package that carry [annotation] and match the profile. */
    fun annotated(annotation: KClass<out Annotation>): List<KClass<*>> =
        scan(root) { it.isAnnotationPresent(annotation.java) }
            .filter { type -> type.findAnnotation<Profile>()?.let { configuration.matches(*it.value) } != false }

    fun provide(instance: Any) = container.provide(instance)

    suspend fun startSuspending() {
        val began = System.nanoTime()
        serveMetrics()
        ServiceLoader.load(AutoConfiguration::class.java, root.java.classLoader).forEach { it.configure(this) }
        val active = scanComponents(root).filter { type ->
            type.findAnnotation<Profile>()?.let { configuration.matches(*it.value) } != false
        }
        container.register(*active.toTypedArray())
        val components = container.createAll()
        val handlers = findHandlers(components)

        useDebugLog(configuration["kiwi.debug"] == "true")
        val supported = buildSet {
            addAll(this@Application.plugins.keys.flatMap { it.handles }.toSet())
            add(OnStart::class)
            add(OnStop::class)
            add(EventListener::class)
        }
        handlers.firstOrNull { it.annotation.annotationClass !in supported }?.let {
            throw KiwiException("Install a plugin for @${it.annotation.annotationClass.simpleName} used by ${it.name}")
        }
        handlers.filter { it.annotation is OnStart || it.annotation is OnStop }.forEach {
            if (it.parameters.isNotEmpty()) throw KiwiException("${it.name} must not take parameters")
        }
        stopHandlers = handlers.filter { it.annotation is OnStop }
        events.register(handlers.filter { it.annotation is EventListener })

        plugins.values.forEach { it.prepare() }
        plugins.forEach { [plugin, instance] ->
            started.add(instance)
            instance.start(handlers.filter { it.annotation.annotationClass in plugin.handles })
        }
        handlers.filter { it.annotation is OnStart }.forEach { it.call() }
        ready.complete(Unit)
        val millis = (System.nanoTime() - began) / 1_000_000
        if (configuration.profiles.isNotEmpty()) log.info("Profile: ${configuration.profiles.joinToString()}")
        val noun = if (components.size == 1) "component" else "components"
        log.info("${root.simpleName} started in $millis ms (${components.size} $noun)")
    }

    // Loopback unless said otherwise, since neither address asks who is reading.
    private fun serveMetrics() {
        val port = configuration["kiwi.metrics.port"]?.ifBlank { null } ?: return
        val number = port.toIntOrNull() ?: throw KiwiException("kiwi.metrics.port must be a number: $port")
        val host = configuration["kiwi.metrics.host"] ?: "127.0.0.1"
        val server = MetricsServer(metrics, host, number) { ready.isCompleted && !stopped.get() }
        resources.add(server)
        metricsPort = server.port
        log.info("Serving /health and /metrics on $host:${server.port}")
    }

    suspend fun stopSuspending() {
        if (!stopped.compareAndSet(false, true)) return
        stopHandlers.forEach { safely(it.name) { it.call() } }
        // Before the plugins, so nothing of the application's own still uses them.
        componentScope.coroutineContext.job.cancelAndJoin()
        started.asReversed().forEach { safely("plugin") { it.stop() } }
        resources.asReversed().forEach { safely("resource") { it.close() } }
        scope.cancel()
    }

    fun stop() = runBlocking { stopSuspending() }

    fun await() = runBlocking { scope.coroutineContext.job.join() }

    private suspend fun safely(name: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            if (e is CancellationException) {
                currentCoroutineContext().ensureActive()
            }
            log.error("Failed to stop $name", e)
        }
    }

    private fun findHandlers(components: List<Any>): List<Handler> =
        components.flatMap { instance ->
            instance::class.memberFunctions.sortedBy { it.name }.flatMap { function ->
                function.annotations
                    .filter { it.annotationClass.hasAnnotation<HandlerAnnotation>() }
                    .map { annotation ->
                        if (function.visibility != KVisibility.PUBLIC) {
                            throw KiwiException("${instance::class.simpleName}.${function.name} must be public")
                        }
                        Handler(instance, function, annotation)
                    }
            }
        }
}
