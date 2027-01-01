package io.github.kiwiwhale.kiwi.discord.message

import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException
import io.github.kiwiwhale.kiwi.store.Store
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private const val DISCORD_EPOCH = 1_420_070_400_000L

/**
 * One message for each key, such as `music:$guildId`, that is edited rather than posted again.
 * It is remembered over restarts, and posted anew when someone deleted it.
 */
class LiveMessages internal constructor(private val client: DiscordClient, private val store: () -> Store) {
    private val locks = ConcurrentHashMap<String, Mutex>()

    /**
     * Shows [message] as the message of [key] and returns its id. It moves to [channelId] if it was
     * elsewhere. With [repostAfter], one older than that is posted again instead of edited: Discord
     * slows down edits of a message over an hour old.
     */
    suspend fun show(key: String, channelId: String, message: OutgoingMessage, repostAfter: Duration? = null): String =
        locked(key) {
            val old = read(key)
            if (old != null && old.first == channelId && !(repostAfter != null && age(old.second) > repostAfter)) {
                try {
                    client.edit(channelId, old.second, message)
                    return@locked old.second
                } catch (e: DiscordHttpException) {
                    if (e.status != 404) throw e
                }
            }
            val id = client.send(channelId, message).id
            store()[storeKey(key)] = "$channelId:$id"
            // After the new one, so the channel is never empty.
            if (old != null) discard(old)
            id
        }

    /** Deletes the message of [key], if there is one. */
    suspend fun remove(key: String): Unit = locked(key) {
        read(key)?.let { discard(it) }
        val _ = store().remove(storeKey(key))
    }

    /** Where the message of [key] is: the channel's id and the message's. */
    fun find(key: String): Pair<String, String>? = read(key)

    // Not cancellable: a message that was sent but whose id got lost could never be removed.
    private suspend fun <T> locked(key: String, block: suspend () -> T): T = withContext(NonCancellable) {
        locks.getOrPut(key) { Mutex() }.withLock { block() }
    }

    private suspend fun discard(old: Pair<String, String>) {
        try {
            client.delete(old.first, old.second)
        } catch (e: DiscordHttpException) {
            if (e.status != 404 && e.status != 403) throw e
        }
    }

    private fun storeKey(key: String) = "kiwi.live.$key"

    private fun read(key: String): Pair<String, String>? =
        store()[storeKey(key)]?.split(':')?.takeIf { it.size == 2 }?.let { it[0] to it[1] }

    private fun age(messageId: String): Duration =
        (System.currentTimeMillis() - (((messageId.toLongOrNull() ?: 0) shr 22) + DISCORD_EPOCH)).milliseconds
}
