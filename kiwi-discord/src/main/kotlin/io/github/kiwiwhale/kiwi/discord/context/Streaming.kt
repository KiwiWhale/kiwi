package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.splitMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlin.time.Duration

/**
 * Posts the first value of [values] and edits that message with the ones after it. Values that arrive
 * faster than [interval] are skipped, except that the last one is always shown. A text that grows past
 * one message goes on in the next.
 */
internal suspend fun ChatContext.stream(values: Flow<*>, interval: Duration, started: suspend () -> Unit = {}) {
    val changes = ArrayList<suspend (OutgoingMessage) -> Unit>()
    val shown = ArrayList<Any>()
    values.conflate().collect { value ->
        val messages = toMessages(value)
        // What each message holds, so that a full one isn't edited again.
        val parts: List<Any> = if (value is String) splitMessage(value) else messages
        messages.forEachIndexed { index, message ->
            if (index == changes.size) {
                if (index == 0) started()
                changes += post(message)
                shown += parts[index]
            } else if (shown[index] != parts[index]) {
                changes[index](message)
                shown[index] = parts[index]
            }
        }
        if (messages.isNotEmpty()) delay(interval)
    }
}
