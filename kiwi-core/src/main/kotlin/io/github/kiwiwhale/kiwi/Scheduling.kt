package io.github.kiwiwhale.kiwi

import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toKotlinDuration

/** Runs repeatedly, waiting [interval] after each run. Examples: "30s", "5m", "1h". */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Every(val interval: String, val initialDelay: String = "0s")

/**
 * Runs on a calendar schedule. `@Cron("0 9 * * MON-FRI", zone = "Asia/Seoul")` is 9 am on weekdays.
 * Without a [zone] the machine's time zone is used.
 */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Cron(val value: String, val zone: String = "")

object Scheduling : Plugin<Unit, Scheduler> {
    override val handles = setOf(Every::class, Cron::class)

    override fun create(application: Application, configure: Unit.() -> Unit) = Scheduler(application)
}

class Scheduler internal constructor(private val application: Application) : PluginInstance {
    private val log = Log("kiwi.scheduling")
    private val jobs = ArrayList<Job>()

    override suspend fun start(handlers: List<Handler>) {
        // Everything is checked before anything runs.
        val tasks = handlers.map { handler ->
            if (handler.parameters.isNotEmpty()) throw KiwiException("${handler.name} must not take parameters")
            when (val annotation = handler.annotation) {
                is Cron -> cron(handler, annotation)
                else -> every(handler, annotation as Every)
            }
        }
        tasks.forEach { task -> jobs += application.scope.launch { task() } }
    }

    private fun every(handler: Handler, every: Every): suspend () -> Unit {
        val interval = Duration.parse(every.interval)
        if (!interval.isPositive()) throw KiwiException("${handler.name}: interval must be positive")
        val initialDelay = Duration.parse(every.initialDelay)
        return {
            delay(initialDelay)
            while (true) {
                run(handler)
                delay(interval)
            }
        }
    }

    private fun cron(handler: Handler, cron: Cron): suspend () -> Unit {
        val expression = CronExpression(cron.value)
        val zone = if (cron.zone.isEmpty()) ZoneId.systemDefault() else runCatching { ZoneId.of(cron.zone) }
            .getOrElse { throw KiwiException("${handler.name}: unknown time zone '${cron.zone}'") }
        val first = expression.next(ZonedDateTime.now(zone))
            ?: throw KiwiException("${handler.name}: '${cron.value}' never happens")
        return {
            var next: ZonedDateTime? = first
            while (next != null) {
                waitUntil(next)
                run(handler)
                val now = ZonedDateTime.now(zone)
                next = expression.next(if (now.isAfter(next)) now else next)
            }
        }
    }

    // Short steps against the wall clock, so a computer that slept still fires close to on time.
    private suspend fun waitUntil(time: ZonedDateTime) {
        while (true) {
            val left = java.time.Duration.between(ZonedDateTime.now(time.zone), time).toKotlinDuration()
            if (!left.isPositive()) return
            delay(minOf(left, 1.minutes))
        }
    }

    private suspend fun run(handler: Handler) {
        try {
            handler.call()
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            log.error("${handler.name} failed", e)
        }
    }

    override suspend fun stop() {
        jobs.forEach { it.cancel() }
    }
}
