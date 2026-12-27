package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.gateway.Gateway
import io.github.kiwiwhale.kiwi.discord.gateway.IdentifyGate
import io.github.kiwiwhale.kiwi.discord.gateway.Identity
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.log.Log
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import java.util.*
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

/** The bot's gateway connections, one for each shard. */
internal class Shards(
    private val application: Application,
    private val config: DiscordConfig,
    private val token: String,
    private val rest: RestClient,
    private val log: Log,
) {
    private val gateways = CopyOnWriteArrayList<Gateway>()
    private val connections = ArrayList<Job>()

    val isEmpty: Boolean get() = gateways.isEmpty()

    val latency: Duration?
        get() = gateways.firstNotNullOfOrNull { it.latencyNanos }?.nanoseconds

    /** The connection that carries a server's events. */
    fun of(guildId: String): Gateway = gateways[((guildId.toLong() shr 22) % gateways.size).toInt()]

    suspend fun presence(activity: String, type: ActivityType, status: Status) {
        val json = presenceJson(activity, type, status)
        gateways.forEach { it.updatePresence(json) }
    }

    suspend fun connect(receive: (String, JsonObject) -> Unit, stopApplicationOnFailure: Boolean) {
        val gatewayUrl = config.gatewayUrl
        val info = if (gatewayUrl != null && config.shards > 0) null
        else rest.request("GET", "/gateway/bot") as JsonObject
        val url = gatewayUrl ?: info!!.string("url")
        val shards = if (config.shards > 0) config.shards else info?.int("shards") ?: 1
        // Shards in the same bucket may identify together, one bucket every five seconds.
        val concurrency = info?.obj("session_start_limit")?.int("max_concurrency") ?: 1
        val intents = config.intents.fold(0) { all, intent -> all or intent.bit }
        val gate = IdentifyGate(concurrency)
        for (shard in 0 until shards) {
            val identity = Identity(token, intents, shard, shards)
            val presence = if (config.activity == null && config.status == Status.ONLINE) null
            else presenceJson(config.activity, config.activityType, config.status)
            val gateway = Gateway(url, identity, presence, receive, config.compress, gate)
            gateways += gateway
            connections += application.scope.launch {
                try {
                    gateway.run()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    log.error("Gateway stopped: ${e.message}")
                    if (gateway.ready.isCompleted && stopApplicationOnFailure) {
                        application.scope.launch { application.stopSuspending() }
                    }
                }
            }
            withTimeout(60_000) { gateway.ready.await() }
        }
    }

    suspend fun close() {
        connections.forEach { it.cancel() }
        connections.joinAll()
    }

    private fun presenceJson(activity: String?, type: ActivityType, status: Status) = buildJsonObject {
        put("since", JsonNull)
        put("afk", false)
        put("status", status.value)
        putJsonArray("activities") {
            if (activity != null) addJsonObject {
                put("type", type.code)
                if (type == ActivityType.CUSTOM) {
                    put("name", "Custom Status")
                    put("state", activity)
                } else {
                    put("name", activity)
                }
            }
        }
    }
}
