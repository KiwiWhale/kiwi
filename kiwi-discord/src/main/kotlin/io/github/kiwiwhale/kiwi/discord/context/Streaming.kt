package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlin.time.Duration

/**
 * Posts the first value of [values] and edits that message with the ones after it. Values that arrive
 * faster than [interval] are skipped, except that the last one is always shown.
 */
internal suspend fun ChatContext.stream(values: Flow<*>, interval: Duration, started: suspend () -> Unit = {}) {
    var change: (suspend (OutgoingMessage) -> Unit)? = null
    values.conflate().collect { value ->
        val message = toMessage(value) ?: return@collect
        val edit = change
        if (edit == null) {
            started()
            change = post(message)
        } else edit(message)
        delay(interval)
    }
}
