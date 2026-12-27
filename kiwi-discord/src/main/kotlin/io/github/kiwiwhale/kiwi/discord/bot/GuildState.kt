package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.discord.cache.Cache
import io.github.kiwiwhale.kiwi.discord.event.GuildJoin
import io.github.kiwiwhale.kiwi.discord.gateway.Gateway
import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.objects
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.log.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration

/** Follows which servers the bot is in, keeps the cache current and collects requested members. */
internal class GuildState(private val cache: Cache, private val log: Log) {
    class Tracked(val join: GuildJoin?, val previous: Any?)

    private val guilds = ConcurrentHashMap.newKeySet<String>()
    private val memberRequests = ConcurrentHashMap<String, CompletableDeferred<Unit>>()

    val count: Int get() = guilds.size

    operator fun contains(guildId: String): Boolean = guildId in guilds

    fun track(name: String, data: JsonObject): Tracked {
        // A broken cache update must not stop the event from reaching subscribers.
        val previous = runCatching { cache.apply(name, data) }
            .onFailure { log.error("Could not cache $name", it) }
            .getOrNull()
        if (name == "GUILD_MEMBERS_CHUNK" && data.int("chunk_index") == (data.int("chunk_count") ?: 1) - 1) {
            memberRequests[data.string("nonce")]?.complete(Unit)
        }
        return Tracked(trackGuilds(name, data), previous)
    }

    /** Sends the request for every member of a server and waits for the last chunk. */
    suspend fun requestMembers(guildId: String, gateway: Gateway, timeout: Duration) {
        val nonce = UUID.randomUUID().toString().replace("-", "")
        val done = CompletableDeferred<Unit>()
        memberRequests[nonce] = done
        try {
            gateway.send(8, buildJsonObject {
                put("guild_id", guildId)
                put("query", "")
                put("limit", 0)
                put("nonce", nonce)
            })
            withTimeoutOrNull(timeout) { done.await() }
        } finally {
            memberRequests.remove(nonce)
        }
    }

    // READY lists the servers the bot is already in, so any other GUILD_CREATE is a new one.
    private fun trackGuilds(name: String, data: JsonObject): GuildJoin? {
        when (name) {
            "READY" -> guilds.addAll(data.objects("guilds").map { it.string("id") })
            "GUILD_CREATE" -> if (guilds.add(data.string("id"))) return GuildJoin(data.string("id"), data.string("name"))
            "GUILD_DELETE" -> if (!data.flag("unavailable")) guilds.remove(data.string("id"))
        }
        return null
    }
}
