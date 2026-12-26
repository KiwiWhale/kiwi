package io.github.kiwiwhale.kiwi

import kotlin.reflect.KClass

interface Plugin<C : Any, P : PluginInstance> {
    /** Function annotations this plugin is responsible for. */
    val handles: Set<KClass<out Annotation>> get() = emptySet()

    fun create(application: Application, configure: C.() -> Unit): P
}

interface PluginInstance {
    suspend fun start(handlers: List<Handler>) {}

    suspend fun stop() {}
}
