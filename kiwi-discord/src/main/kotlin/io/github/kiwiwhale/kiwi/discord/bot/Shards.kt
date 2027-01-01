package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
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
import java.util.concurrent.ConcurrentSkipListMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.nanoseconds

/** The bot's gateway connections, one for each shard. */
internal class Shards(
    private val application: Application,
    private val config: DiscordConfig,
    private val token: String,
    private val rest: RestClient,
    private val log: Log,
    private val label: String = "",
) {
    private val gateways = ConcurrentSkipListMap<Int, Gateway>()
    private val connections = ArrayList<Job>()

    val isEmpty: Boolean get() = gateways.isEmpty()

    val latency: Duration?
        get() = gateways.values.firstNotNullOfOrNull { it.latencyNanos }?.nanoseconds

    @Volatile
    private var total = config.shards

    /** Whether this process runs the shard that carries a server's events. */
    fun holds(guildId: String): Boolean = config.shardIds.isEmpty() || shardOf(guildId, config.shards) in config.shardIds

    /** Whether this process runs shard 0, where direct messages arrive. */
    val primary: Boolean get() = config.shardIds.isEmpty() || 0 in config.shardIds

    private fun shardOf(guildId: String, total: Int): Int = ((guildId.toLong() shr 22) % total).toInt()

    /** The connection that carries a server's events. */
    fun of(guildId: String): Gateway = gateways[shardOf(guildId, total)]
        ?: throw KiwiException("Server $guildId belongs to a shard that another process runs")

    suspend fun presence(activity: String, type: ActivityType, status: Status) {
        val json = presenceJson(activity, type, status)
        gateways.values.forEach { it.updatePresence(json) }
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
        total = shards
        for (shard in config.shardIds.ifEmpty { 0 until shards }) {
            val identity = Identity(token, intents, shard, shards)
            val presence = if (config.activity == null && config.status == Status.ONLINE) null
            else presenceJson(config.activity, config.activityType, config.status)
            val gateway = Gateway(url, identity, presence, receive, config.compress, gate, etf = config.etf)
            gateways[shard] = gateway
            application.metrics.gauge("kiwi_gateway_latency_seconds", "shard" to "$label$shard") {
                gateway.latencyNanos?.let { it / 1e9 }
            }
            application.metrics.check("${label}shard $shard") { gateway.connected }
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
            withTimeout(60_000.milliseconds) { gateway.ready.await() }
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
