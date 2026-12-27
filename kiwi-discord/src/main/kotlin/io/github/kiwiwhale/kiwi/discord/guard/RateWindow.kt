package io.github.kiwiwhale.kiwi.discord.guard

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.milliseconds

/** At most [permits] acquisitions in any [windowMillis]. */
internal class RateWindow(private val permits: Int = 110, private val windowMillis: Long = 60_000) {
    private val mutex = Mutex()
    private val sent = ArrayDeque<Long>()

    suspend fun acquire() = mutex.withLock {
        while (true) {
            val now = System.nanoTime() / 1_000_000
            while (sent.isNotEmpty() && now - sent.first() >= windowMillis) sent.removeFirst()
            if (sent.size < permits) {
                sent.addLast(now)
                break
            }
            delay((windowMillis - (now - sent.first())).milliseconds)
        }
    }
}
