package io.github.kiwiwhale.kiwi.discord.interaction

import io.github.kiwiwhale.kiwi.time.KiwiTime
import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration

/** Coroutines suspended until a matching click or event arrives. */
internal class Waiters<T : Any>(private val time: () -> KiwiTime = { KiwiTime.System }) {
    inner class Pending(private val matches: (T) -> Boolean) {
        private val result = CompletableDeferred<T>()

        fun offer(value: T): Boolean {
            if (!matches(value) || !waiting.remove(this)) return false
            result.complete(value)
            return true
        }

        suspend fun await(timeout: Duration): T? = try {
            var found: T? = null
            time().within(timeout) { found = result.await() }
            found
        } finally {
            waiting.remove(this)
        }

        fun cancel() {
            waiting.remove(this)
        }
    }

    private val waiting = CopyOnWriteArrayList<Pending>()

    /** Register before sending whatever the user will react to. */
    fun expect(matches: (T) -> Boolean): Pending = Pending(matches).also { waiting.add(it) }

    /** True if someone took the value. */
    fun offer(value: T): Boolean = waiting.any { it.offer(value) }

    fun offerAll(value: T) {
        waiting.forEach { it.offer(value) }
    }
}
