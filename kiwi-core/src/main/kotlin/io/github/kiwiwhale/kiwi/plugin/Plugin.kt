package io.github.kiwiwhale.kiwi.plugin

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.start
import kotlin.reflect.KClass

interface Plugin<C : Any, P : PluginInstance> {
    /** Function annotations this plugin is responsible for. */
    val handles: Set<KClass<out Annotation>> get() = emptySet()

    fun create(application: Application, configure: C.() -> Unit): P
}

interface PluginInstance {
    /** Runs once the components exist, before any plugin starts. */
    suspend fun prepare() {}

    suspend fun start(handlers: List<Handler>) {}

    suspend fun stop() {}
}
