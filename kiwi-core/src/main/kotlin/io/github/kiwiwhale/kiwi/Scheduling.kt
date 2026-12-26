package io.github.kiwiwhale.kiwi

import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.time.Duration

/** Runs repeatedly, waiting [interval] after each run. Examples: "30s", "5m", "1h". */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Every(val interval: String, val initialDelay: String = "0s")

object Scheduling : Plugin<Unit, Scheduler> {
    override val handles = setOf(Every::class)

    override fun create(application: Application, configure: Unit.() -> Unit) = Scheduler(application)
}

class Scheduler internal constructor(private val application: Application) : PluginInstance {
    private val log = Log("kiwi.scheduling")
    private val jobs = ArrayList<Job>()

    override suspend fun start(handlers: List<Handler>) {
        val schedules = handlers.map { handler ->
            val every = handler.annotation as Every
            if (handler.parameters.isNotEmpty()) throw KiwiException("${handler.name} must not take parameters")
            val interval = Duration.parse(every.interval)
            if (!interval.isPositive()) throw KiwiException("${handler.name}: interval must be positive")
            Triple(handler, interval, Duration.parse(every.initialDelay))
        }
        schedules.forEach { (handler, interval, initialDelay) ->
            jobs += application.scope.launch {
                delay(initialDelay)
                while (true) {
                    try {
                        handler.call()
                    } catch (e: Exception) {
                        currentCoroutineContext().ensureActive()
                        log.error("${handler.name} failed", e)
                    }
                    delay(interval)
                }
            }
        }
    }

    override suspend fun stop() {
        jobs.forEach { it.cancel() }
    }
}
