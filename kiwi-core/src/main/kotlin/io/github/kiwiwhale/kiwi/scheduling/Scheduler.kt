package io.github.kiwiwhale.kiwi.scheduling

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.annotation.Cron
import io.github.kiwiwhale.kiwi.annotation.Every
import io.github.kiwiwhale.kiwi.annotation.Task
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.plugin.PluginInstance
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toKotlinDuration

class Scheduler internal constructor(private val application: Application, private val tasks: Tasks) : PluginInstance {
    private val log = Log("kiwi.scheduling")
    private val jobs = ArrayList<Job>()

    override suspend fun start(handlers: List<Handler>) {
        // Everything is checked before anything runs.
        val repeating = handlers.filter { it.annotation !is Task }.map { handler ->
            if (handler.parameters.isNotEmpty()) throw KiwiException("${handler.name} must not take parameters")
            when (val annotation = handler.annotation) {
                is Cron -> cron(handler, annotation)
                else -> every(handler, annotation as Every)
            }
        }
        tasks.start(handlers.filter { it.annotation is Task })
        repeating.forEach { work -> jobs += application.scope.launch { work() } }
    }

    private fun every(handler: Handler, every: Every): suspend () -> Unit {
        val interval = Duration.parse(every.interval)
        if (!interval.isPositive()) throw KiwiException("${handler.name}: interval must be positive")
        val initialDelay = Duration.parse(every.initialDelay)
        return {
            application.time.sleep(initialDelay)
            while (true) {
                run(handler)
                application.time.sleep(interval)
            }
        }
    }

    private fun cron(handler: Handler, cron: Cron): suspend () -> Unit {
        val expression = CronExpression(cron.value)
        val zone = if (cron.zone.isEmpty()) ZoneId.systemDefault() else runCatching { ZoneId.of(cron.zone) }
            .getOrElse { throw KiwiException("${handler.name}: unknown time zone '${cron.zone}'") }
        val first = expression.next(ZonedDateTime.ofInstant(application.time.now(), zone))
            ?: throw KiwiException("${handler.name}: '${cron.value}' never happens")
        return {
            var next: ZonedDateTime? = first
            while (next != null) {
                waitUntil(next)
                run(handler)
                val now = ZonedDateTime.ofInstant(application.time.now(), zone)
                next = expression.next(if (now.isAfter(next)) now else next)
            }
        }
    }

    // Short steps against the wall clock, so a computer that slept still fires close to on time.
    private suspend fun waitUntil(time: ZonedDateTime) {
        while (true) {
            val left = java.time.Duration.between(application.time.now(), time.toInstant()).toKotlinDuration()
            if (!left.isPositive()) return
            application.time.sleep(minOf(left, 1.minutes))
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
        tasks.stop()
        jobs.forEach { it.cancel() }
    }
}
