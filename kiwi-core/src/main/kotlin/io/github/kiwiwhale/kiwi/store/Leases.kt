package io.github.kiwiwhale.kiwi.store

import io.github.kiwiwhale.kiwi.time.KiwiTime
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds

/** Keys that stay taken for a while. Cooldowns and `@Lock` are kept here. */
interface Leases {
    /** Takes [key] for [duration]. Zero when it was taken, otherwise how long it still is someone else's. */
    suspend fun take(key: String, duration: Duration): Duration

    suspend fun release(key: String)
}

/** Kept in memory: gone after a restart and not shared between processes. */
class MemoryLeases(private val time: () -> KiwiTime = { KiwiTime.System }) : Leases {
    private val until = ConcurrentHashMap<String, Long>()

    override suspend fun take(key: String, duration: Duration): Duration {
        val now = time().nanos()
        var left = 0L
        until.compute(key) { _, current ->
            if (current != null && current > now) {
                left = current - now
                current
            } else now + duration.inWholeNanoseconds
        }
        if (until.size > 10_000) until.values.removeIf { it <= now }
        return left.nanoseconds
    }

    override suspend fun release(key: String) {
        val _ = until.remove(key)
    }
}
