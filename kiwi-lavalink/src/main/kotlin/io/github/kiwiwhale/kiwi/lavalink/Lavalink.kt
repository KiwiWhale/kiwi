package io.github.kiwiwhale.kiwi.lavalink

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.AutoConfiguration
import io.github.kiwiwhale.kiwi.Handler
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.Log
import io.github.kiwiwhale.kiwi.Plugin
import io.github.kiwiwhale.kiwi.PluginInstance
import io.github.kiwiwhale.kiwi.discord.Discord
import io.github.kiwiwhale.kiwi.discord.DiscordBot
import io.github.kiwiwhale.kiwi.discord.InteractionContext
import io.github.kiwiwhale.kiwi.discord.Ready
import io.github.kiwiwhale.kiwi.discord.VoiceServerUpdate
import io.github.kiwiwhale.kiwi.discord.VoiceStateUpdate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.util.concurrent.ConcurrentHashMap

class LavalinkConfig {
    /** Such as `http://localhost:2333`. */
    var url: String = "http://localhost:2333"
    var password: String? = null
}

/**
 * Plays music through a Lavalink server, which fetches and encodes the audio. Inject it into a
 * component. Use either this or kiwi-voice in one server, not both.
 */
class Lavalink internal constructor(
    application: Application,
    private val bot: DiscordBot,
    url: String,
    password: String,
) : PluginInstance {
    private val log = Log("kiwi.lavalink")
    private val scope = CoroutineScope(
        application.scope.coroutineContext + SupervisorJob(application.scope.coroutineContext[Job]),
    )
    private val players = ConcurrentHashMap<String, LavalinkPlayer>()
    private val sessions = ConcurrentHashMap<String, Pair<String, String>>()
    private val servers = ConcurrentHashMap<String, Pair<String, String>>()
    private val node = Node(url, password, ::receive)

    @Volatile
    private var connection: Job? = null

    init {
        bot.subscribe<Ready> { connect(it.user.id) }
        bot.subscribe<VoiceStateUpdate> { stateChanged(it) }
        bot.subscribe<VoiceServerUpdate> { serverChanged(it) }
    }

    @Synchronized
    private fun connect(userId: String) {
        if (connection == null) connection = scope.launch { node.run(userId) }
    }

    /**
     * A link, or a search such as `ytsearch:lofi` or `scsearch:lofi` when the server has that
     * source. Don't pass a user's text straight on if the server can read its own files or network.
     */
    suspend fun load(identifier: String): LoadResult = node.load(identifier)

    fun player(guildId: String): LavalinkPlayer = players.getOrPut(guildId) {
        LavalinkPlayer(guildId) { node.update(sessionId(), guildId, it) }
    }

    /** Joins a voice channel and returns that server's player. */
    suspend fun join(guildId: String, channelId: String): LavalinkPlayer {
        sessionId()
        bot.updateVoiceState(guildId, channelId, deaf = true)
        return player(guildId)
    }

    /** Joins the channel of whoever ran the command, or returns null if they aren't in one. */
    suspend fun join(context: InteractionContext): LavalinkPlayer? {
        val guildId = context.guildId ?: return null
        return join(guildId, bot.cache.voiceState(guildId, context.user.id)?.channelId ?: return null)
    }

    suspend fun leave(guildId: String) {
        bot.updateVoiceState(guildId, null)
        discard(guildId)
    }

    private suspend fun discard(guildId: String) {
        sessions.remove(guildId)
        servers.remove(guildId)
        if (players.remove(guildId) != null) {
            runCatching { node.destroy(sessionId(), guildId) }.onFailure { log.warn("${it.message}") }
        }
    }

    private suspend fun sessionId(): String = withTimeoutOrNull(10_000) { node.session.await() }
        ?: throw KiwiException("Not connected to Lavalink. Check kiwi.lavalink.url and that the server is running")

    private suspend fun stateChanged(event: VoiceStateUpdate) {
        val guildId = event.guildId ?: return
        if (event.userId != bot.cache.self?.id) return
        val channelId = event.channelId
        if (channelId == null) return discard(guildId)
        sessions[guildId] = event.sessionId to channelId
        sendVoice(guildId)
    }

    private suspend fun serverChanged(event: VoiceServerUpdate) {
        servers[event.guildId] = event.token to (event.endpoint ?: return)
        sendVoice(event.guildId)
    }

    // Lavalink makes the voice connection, with the two halves Discord gave the bot.
    private suspend fun sendVoice(guildId: String) {
        val (session, channel) = sessions[guildId] ?: return
        val (token, endpoint) = servers[guildId] ?: return
        player(guildId)
        node.update(sessionId(), guildId, buildJsonObject {
            putJsonObject("voice") {
                put("token", token)
                put("endpoint", endpoint)
                put("sessionId", session)
                put("channelId", channel)
            }
        })
    }

    private fun receive(message: JsonObject) {
        val guildId = message.text("guildId")
        when (message.text("op")) {
            "ready" -> {
                val id = message.text("sessionId")!!
                // A new session knows nothing of the players the old one had.
                if (message.raw("resumed") != "true") players.clear()
                scope.launch { runCatching { node.keepSession(id) }.onFailure { log.warn("${it.message}") } }
            }
            "playerUpdate" -> players[guildId]?.let { player -> message.child("state")?.let(player::report) }
            "event" -> {
                val player = players[guildId] ?: return
                val encoded = message.child("track")?.text("encoded").orEmpty()
                when (message.text("type")) {
                    "TrackEndEvent" -> {
                        val reason = message.text("reason")
                        val failure = if (reason == "loadFailed") "Lavalink could not load it" else null
                        val next = reason == "finished" || reason == "loadFailed"
                        scope.launch { player.finished(encoded, next, failure) }
                    }
                    "TrackStuckEvent" -> scope.launch { player.finished(encoded, true, "The track got stuck") }
                    "TrackExceptionEvent" ->
                        log.warn("Track failed: ${message.child("exception")?.text("message")}")
                    "WebSocketClosedEvent" ->
                        log.warn("Lavalink lost the voice connection (${message.raw("code")} ${message.text("reason")})")
                }
            }
        }
    }

    override suspend fun start(handlers: List<Handler>) {}

    override suspend fun stop() {
        players.keys.toList().forEach { runCatching { leave(it) } }
        scope.cancel()
    }
}

object LavalinkSupport : Plugin<LavalinkConfig, Lavalink> {
    override fun create(application: Application, configure: LavalinkConfig.() -> Unit): Lavalink {
        val settings = application.configuration
        val config = LavalinkConfig().apply {
            settings["kiwi.lavalink.url"]?.let { url = it }
            password = settings["kiwi.lavalink.password"]
            configure()
        }
        val password = config.password ?: settings.require("kiwi.lavalink.password")
        return Lavalink(application, application.plugin(Discord), config.url, password)
    }
}

/** Makes [Lavalink] injectable when kiwi-lavalink is on the classpath and a password is set. */
class LavalinkAutoConfiguration : AutoConfiguration {
    override suspend fun configure(application: Application) {
        if (!application.isInstalled(Discord) || application.isInstalled(LavalinkSupport)) return
        if (application.configuration["kiwi.lavalink.password"] == null) return
        application.provide(application.install(LavalinkSupport))
    }
}
