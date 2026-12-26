package io.github.kiwiwhale.kiwi.discord.gateway

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/** Spaces identifies out: one per bucket every [spacingMillis], shared by all shards, reconnects included. */
internal class IdentifyGate(private val concurrency: Int = 1, private val spacingMillis: Long = 5_000) {
    private class Bucket {
        val mutex = Mutex()
        var last: Long? = null
    }

    private val buckets = ConcurrentHashMap<Int, Bucket>()

    suspend fun pass(shard: Int) {
        val bucket = buckets.getOrPut(shard % concurrency.coerceAtLeast(1)) { Bucket() }
        bucket.mutex.withLock {
            bucket.last?.let {
                val wait = it + spacingMillis - System.nanoTime() / 1_000_000
                if (wait > 0) delay(wait)
            }
            bucket.last = System.nanoTime() / 1_000_000
        }
    }
}

/** How long the gateway waits. Only tests change these. */
internal data class GatewayTiming(
    val helloTimeoutMillis: Long = 30_000,
    val backoffMillis: Long = 1_000,
    val maxBackoffMillis: Long = 60_000,
    val invalidSessionMillis: LongRange = 1_000L..5_000L,
)
