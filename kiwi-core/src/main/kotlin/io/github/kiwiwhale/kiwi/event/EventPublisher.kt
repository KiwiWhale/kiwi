package io.github.kiwiwhale.kiwi.event

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.annotation.EventListener
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.log.Log
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/** Lets components talk without depending on each other. Inject it and publish any object. */
class EventPublisher internal constructor() {
    private val log = Log("kiwi.events")

    @Volatile
    private var listeners = emptyList<Pair<KClass<*>, Handler>>()

    internal fun register(handlers: List<Handler>) {
        listeners = handlers.map { handler ->
            val type = handler.parameters.singleOrNull()?.type?.classifier as? KClass<*>
                ?: throw KiwiException("${handler.name}: @EventListener needs one parameter")
            type to handler
        }
    }

    /** Runs every listener for [event] at once and returns when they have finished. */
    suspend fun publish(event: Any): Unit = coroutineScope {
        for ((type, handler) in listeners) {
            if (!type.isInstance(event)) continue
            launch {
                try {
                    handler.call(mapOf(handler.parameters.single() to event))
                } catch (e: Exception) {
                    currentCoroutineContext().ensureActive()
                    log.error("${handler.name} failed", e)
                }
            }
        }
    }
}
