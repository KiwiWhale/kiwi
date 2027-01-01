package io.github.kiwiwhale.kiwi.test

import io.github.kiwiwhale.kiwi.time.KiwiTime
import kotlinx.coroutines.*
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.toJavaDuration

/** A clock that only moves when [advance] is called. */
class ManualTime(start: Instant = Instant.now()) : KiwiTime {
    private class Sleeper(val until: Instant, val wake: CompletableDeferred<Unit> = CompletableDeferred())

    private val sleepers = ArrayList<Sleeper>()
    private val origin = start

    @Volatile
    private var current = start

    override fun now(): Instant = current

    override fun nanos(): Long = java.time.Duration.between(origin, current).toNanos()

    override suspend fun sleep(duration: Duration) {
        if (!duration.isPositive()) return yield()
        val sleeper = synchronized(sleepers) { Sleeper(current.plus(duration.toJavaDuration())).also(sleepers::add) }
        try {
            sleeper.wake.await()
        } finally {
            synchronized(sleepers) { sleepers.remove(sleeper) }
        }
    }

    override suspend fun within(limit: Duration, block: suspend () -> Unit): Boolean = coroutineScope {
        var expired = false
        val work = async { block() }
        val alarm = launch {
            sleep(limit)
            expired = true
            work.cancel()
        }
        try {
            work.await()
        } catch (e: CancellationException) {
            if (!expired) throw e
        }
        alarm.cancel()
        !expired
    }

    /** Moves the clock on by [duration], waking whatever falls due on the way, in order. */
    suspend fun advance(duration: Duration) {
        val target = current.plus(duration.toJavaDuration())
        settle()
        while (true) {
            val next = synchronized(sleepers) {
                sleepers.filter { !it.wake.isCompleted && !it.until.isAfter(target) }.minByOrNull { it.until }
            } ?: break
            current = next.until
            next.wake.complete(Unit)
            settle()
        }
        current = target
        settle()
    }

    // Gives the woken coroutines real time to run and to go back to sleep.
    private suspend fun settle() = delay(20.milliseconds)
}
