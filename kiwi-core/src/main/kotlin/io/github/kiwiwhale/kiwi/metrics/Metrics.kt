package io.github.kiwiwhale.kiwi.metrics

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.LongAdder
import kotlin.time.Duration

/** Counters, timings and health checks of the application, injectable into any component. */
class Metrics {
    private val counters = ConcurrentHashMap<String, LongAdder>()
    private val timings = ConcurrentHashMap<String, Timing>()
    private val gauges = ConcurrentHashMap<String, () -> Number?>()
    private val checks = ConcurrentHashMap<String, () -> Boolean>()

    private class Timing {
        val count = LongAdder()
        val nanos = LongAdder()
    }

    fun count(name: String, vararg labels: Pair<String, String>, by: Long = 1) =
        counters.computeIfAbsent(series(name, labels)) { LongAdder() }.add(by)

    /** Reported as `<name>_count` and `<name>_sum` in seconds. */
    fun time(name: String, duration: Duration, vararg labels: Pair<String, String>) {
        val timing = timings.computeIfAbsent(series(name, labels)) { Timing() }
        timing.count.increment()
        timing.nanos.add(duration.inWholeNanoseconds)
    }

    /** A value read whenever the metrics are. Nothing is reported while it returns null. */
    fun gauge(name: String, vararg labels: Pair<String, String>, read: () -> Number?) {
        gauges[series(name, labels)] = read
    }

    /** `/health` fails while [healthy] returns false or throws. */
    fun check(name: String, healthy: () -> Boolean) {
        checks[name] = healthy
    }

    /** Each check by name, and whether it passes. */
    fun health(): Map<String, Boolean> =
        checks.toSortedMap().mapValues { runCatching { it.value() }.getOrDefault(false) }

    /** Everything in the Prometheus text format. */
    fun render(): String = buildString {
        counters.toSortedMap().forEach { appendLine("${it.key} ${it.value.sum()}") }
        timings.toSortedMap().forEach {
            val name = it.key.substringBefore('{')
            val labels = it.key.removePrefix(name)
            appendLine("${name}_count$labels ${it.value.count.sum()}")
            appendLine("${name}_sum$labels ${it.value.nanos.sum() / 1e9}")
        }
        gauges.toSortedMap().forEach { entry ->
            runCatching { entry.value() }.getOrNull()?.let { appendLine("${entry.key} $it") }
        }
    }

    private fun series(name: String, labels: Array<out Pair<String, String>>): String =
        if (labels.isEmpty()) name
        else labels.joinToString(",", "$name{", "}") { "${it.first}=\"${escape(it.second)}\"" }

    private fun escape(value: String) = value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
}
