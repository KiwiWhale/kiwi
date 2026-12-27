package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.parseMessage
import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.time.Duration.Companion.milliseconds

private const val INDEX_NOT_READY = "110000"

/** Message search. */
sealed interface SearchApi : DiscordApi {
    /**
     * Searches a server's messages. Needs READ_MESSAGE_HISTORY, and the MESSAGE_CONTENT intent
     * enabled for the application. Waits while Discord builds its index.
     */
    suspend fun searchMessages(
        guildId: String, limit: Int = 25, offset: Int = 0, block: MessageSearch.() -> Unit,
    ): SearchResult {
        if (limit !in 1..25) throw KiwiException("A search page is 1-25 messages")
        if (offset !in 0..9975) throw KiwiException("Search can skip 9975 messages at most")
        val parameters = buildList {
            addAll(MessageSearch().apply(block).parameters())
            add("limit" to limit)
            add("offset" to offset)
        }
        val path = "/guilds/$guildId/messages/search" + query(*parameters.toTypedArray())
        repeat(5) {
            val reply = get(path)
            if (reply.stringOrNull("code") != INDEX_NOT_READY) {
                val found = (reply["messages"] as? kotlinx.serialization.json.JsonArray).orEmpty()
                    .mapNotNull { (it as? kotlinx.serialization.json.JsonArray)?.firstOrNull() as? JsonObject }
                    .map { parseMessage(JsonObject(it + ("guild_id" to JsonPrimitive(guildId)))) }
                return SearchResult(
                    reply.int("total_results") ?: found.size, found, reply.flag("doing_deep_historical_index"),
                )
            }
            val wait = (reply["retry_after"] as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull() ?: 0.0
            delay((wait.coerceIn(1.0, 30.0) * 1000).toLong().milliseconds)
        }
        throw KiwiException("Discord is still indexing this server, try the search again later")
    }

    /** Every match, page by page, up to the 10,000 Discord can reach. */
    fun searchMessagesFlow(guildId: String, block: MessageSearch.() -> Unit): Flow<Message> = paged("0") { cursor ->
        val offset = cursor!!.toInt()
        val page = searchMessages(guildId, 25, offset, block)
        // A page can be a little short, so the total decides whether to go on.
        val next = offset + 25
        page.messages to next.toString().takeIf { next < page.total && next <= 9975 }
    }
}
