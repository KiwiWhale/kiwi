package io.github.kiwiwhale.kiwi

import io.github.kiwiwhale.kiwi.annotation.EventListener
import io.github.kiwiwhale.kiwi.annotation.HandlerAnnotation
import io.github.kiwiwhale.kiwi.annotation.OnStart
import io.github.kiwiwhale.kiwi.annotation.OnStop
import io.github.kiwiwhale.kiwi.annotation.Profile
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.di.Container
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.di.scan
import io.github.kiwiwhale.kiwi.di.scanComponents
import io.github.kiwiwhale.kiwi.event.EventPublisher
import io.github.kiwiwhale.kiwi.i18n.Translations
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.plugin.AutoConfiguration
import io.github.kiwiwhale.kiwi.plugin.Plugin
import io.github.kiwiwhale.kiwi.plugin.PluginInstance
import io.github.kiwiwhale.kiwi.store.Store
import kotlinx.coroutines.*
import kotlinx.coroutines.CompletableDeferred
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

    /** Completes once every plugin and `@OnStart` function has run. */
    internal val ready = CompletableDeferred<Unit>()
    val container = Container(configuration)
    val events = EventPublisher()
    val translations = Translations(root.java.classLoader, configuration["kiwi.language"] ?: "en")

    init {
        container.provide(configuration)
        container.provide(this)
        container.provide(Store(Path.of(configuration["kiwi.store"] ?: "data/store.properties")))
        container.provide(events)
        container.provide(translations)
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
        ServiceLoader.load(AutoConfiguration::class.java, root.java.classLoader).forEach { it.configure(this) }
        val active = scanComponents(root).filter { type ->
            type.findAnnotation<Profile>()?.let { configuration.matches(*it.value) } != false
        }
        container.register(*active.toTypedArray())
        val components = container.createAll()
        val handlers = findHandlers(components)

        val supported = plugins.keys.flatMap { it.handles }.toSet() +
            OnStart::class + OnStop::class + EventListener::class
        handlers.firstOrNull { it.annotation.annotationClass !in supported }?.let {
            throw KiwiException("Install a plugin for @${it.annotation.annotationClass.simpleName} used by ${it.name}")
        }
        handlers.filter { it.annotation is OnStart || it.annotation is OnStop }.forEach {
            if (it.parameters.isNotEmpty()) throw KiwiException("${it.name} must not take parameters")
        }
        stopHandlers = handlers.filter { it.annotation is OnStop }
        events.register(handlers.filter { it.annotation is EventListener })

        plugins.values.forEach { it.prepare() }
        plugins.forEach { (plugin, instance) ->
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

    suspend fun stopSuspending() {
        if (!stopped.compareAndSet(false, true)) return
        stopHandlers.forEach { safely(it.name) { it.call() } }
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
