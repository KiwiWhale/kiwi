package io.github.kiwiwhale.kiwi.time

import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import kotlin.time.Duration

/** The clock behind schedules, cooldowns and timeouts. A test swaps it to move time by hand. */
interface KiwiTime {
    fun now(): Instant

    /** For measuring how long something took. Only differences mean anything. */
    fun nanos(): Long

    suspend fun sleep(duration: Duration)

    /** Runs [block], cancelling it after [limit]. False when it was cancelled for that. */
    suspend fun within(limit: Duration, block: suspend () -> Unit): Boolean

    object System : KiwiTime {
        override fun now(): Instant = Instant.now()

        override fun nanos(): Long = java.lang.System.nanoTime()

        override suspend fun sleep(duration: Duration) = delay(duration)

        override suspend fun within(limit: Duration, block: suspend () -> Unit): Boolean =
            withTimeoutOrNull(limit) {
                block()
                true
            } ?: false
    }
}
