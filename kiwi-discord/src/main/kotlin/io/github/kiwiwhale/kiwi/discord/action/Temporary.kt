package io.github.kiwiwhale.kiwi.discord.action

import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.quietly
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration

/**
 * Deletes this message after [time], without making the caller wait. Use it inside a handler,
 * or give the [client].
 */
suspend fun Message.deleteAfter(time: Duration, client: DiscordClient? = null): Message {
    val using = client ?: currentClient()
    val message = this
    using.later.launch {
        delay(time)
        quietly("Deleting a message") { using.delete(message.channelId, message.id) }
    }
    return this
}
