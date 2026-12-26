package io.github.kiwiwhale.kiwi.voice

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.AutoConfiguration
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.Log
import io.github.kiwiwhale.kiwi.Plugin
import io.github.kiwiwhale.kiwi.PluginInstance
import io.github.kiwiwhale.kiwi.discord.Discord
import io.github.kiwiwhale.kiwi.discord.DiscordBot
import io.github.kiwiwhale.kiwi.discord.InteractionContext
import io.github.kiwiwhale.kiwi.discord.VoiceServerUpdate
import io.github.kiwiwhale.kiwi.discord.VoiceStateUpdate
import io.github.kiwiwhale.kiwi.discord.Worker
import io.github.kiwiwhale.kiwi.discord.Workers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * Joins voice channels, plays audio and records. Inject it into a component. Needs Java 22 or
 * newer and Discord's libdave library (`kiwi.voice.libdave`, or `./lib`).
 */
class Voice internal constructor(
    private val application: Application,
    private val libraryPath: String?,
    private val bot: DiscordBot,
) : PluginInstance {
    private val log = Log("kiwi.voice")
    private val workerVoices = HashMap<DiscordBot, Voice>()

    /** Set when this bot is a worker, so leaving a channel frees it. */
    private var worker: Worker? = null
    private val connections = ConcurrentHashMap<String, VoiceConnection>()
    private val locks = ConcurrentHashMap<String, Mutex>()

    // The two halves Discord sends for a connection, per server.
    private val sessions = ConcurrentHashMap<String, String>()
    private val servers = ConcurrentHashMap<String, Pair<String, String>>()

    init {
        bot.subscribe<VoiceStateUpdate> { stateChanged(it) }
        bot.subscribe<VoiceServerUpdate> { serverChanged(it) }
    }

    internal fun attach(workers: Workers) {
        for (each in workers.all) {
            val voice = if (each.bot === bot) this else Voice(application, libraryPath, each.bot)
            voice.worker = each
            if (voice !== this) workerVoices[each.bot] = voice
        }
    }

    /** The same controls for one of the [Workers]. */
    fun of(worker: Worker): Voice = if (worker.bot === bot) this
    else workerVoices[worker.bot] ?: throw KiwiException("Unknown worker")

    fun connection(guildId: String): VoiceConnection? = connections[guildId]

    /** The voice channel someone is in. */
    fun channelOf(guildId: String, userId: String): String? = bot.cache.voiceState(guildId, userId)?.channelId

    /**
     * Joins, or moves to, a voice channel and waits until audio can flow. Joining deaf saves
     * bandwidth. Pass `deaf = false` to receive audio.
     */
    suspend fun join(guildId: String, channelId: String, deaf: Boolean = true): VoiceConnection =
        locks.getOrPut(guildId) { Mutex() }.withLock {
            try {
                connect(guildId, channelId, deaf)
            } catch (e: Throwable) {
                if (connections[guildId] == null) worker?.release(guildId)
                throw e
            }
        }

    private suspend fun connect(guildId: String, channelId: String, deaf: Boolean): VoiceConnection {
        // Fails here, with a clear message, rather than after joining.
        val lib = LibDave.load(libraryPath)
        val existing = connections[guildId]
        if (existing != null && !existing.isClosed && existing.deaf == deaf) {
            if (existing.channelId != channelId) {
                existing.channelId = channelId
                bot.updateVoiceState(guildId, channelId, deaf = deaf)
            }
            return existing
        }
        existing?.let { close(it) }
        val selfId = bot.cache.self?.id ?: throw KiwiException("Voice needs a gateway connection")
        val connection = VoiceConnection(guildId, channelId, this, application.scope, selfId, lib, deaf)
        connections[guildId] = connection
        sessions.remove(guildId)
        servers.remove(guildId)
        var joined = false
        try {
            bot.updateVoiceState(guildId, channelId, deaf = deaf)
            withTimeoutOrNull(15_000) { connection.connected.await() }
                ?: throw KiwiException("Could not join voice. Check the bot's Connect permission for that channel")
            joined = true
        } finally {
            if (!joined) kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { close(connection) }
        }
        log.info("Joined voice channel $channelId")
        return connection
    }

    /** Joins the channel of whoever ran the command, or returns null if they aren't in one. */
    suspend fun join(context: InteractionContext, deaf: Boolean = true): VoiceConnection? {
        val guildId = context.guildId ?: return null
        return join(guildId, channelOf(guildId, context.user.id) ?: return null, deaf)
    }

    suspend fun leave(guildId: String) {
        val connection = connections[guildId] ?: return
        close(connection)
        worker?.release(guildId)
    }

    private suspend fun close(connection: VoiceConnection) {
        if (!connections.remove(connection.guildId, connection)) return
        connection.markClosed()
        runCatching { bot.updateVoiceState(connection.guildId, null) }
        // Not waited for here: the caller may be the connection's own coroutine.
        application.scope.launch { connection.shutdown() }
    }

    /** The server already dropped the bot, so there is nothing to tell it. */
    internal fun forget(connection: VoiceConnection) {
        if (connections.remove(connection.guildId, connection)) {
            connection.markClosed()
            worker?.release(connection.guildId)
            application.scope.launch { connection.shutdown() }
        }
    }

    internal suspend fun rejoin(connection: VoiceConnection) {
        sessions.remove(connection.guildId)
        servers.remove(connection.guildId)
        bot.updateVoiceState(connection.guildId, null)
        bot.updateVoiceState(connection.guildId, connection.channelId, deaf = connection.deaf)
    }

    private fun stateChanged(event: VoiceStateUpdate) {
        val guildId = event.guildId ?: return
        if (event.userId != bot.cache.self?.id) return
        val connection = connections[guildId] ?: return
        val channelId = event.channelId
        if (channelId == null) {
            // The cache is current, events can overtake each other.
            if (!connection.restarting && channelOf(guildId, event.userId) == null && connection.connected.isCompleted) {
                forget(connection)
            }
            return
        }
        connection.channelId = channelId
        sessions[guildId] = event.sessionId
        publish(connection)
    }

    private fun serverChanged(event: VoiceServerUpdate) {
        val connection = connections[event.guildId] ?: return
        servers[event.guildId] = (event.endpoint ?: return) to event.token
        publish(connection)
    }

    private fun publish(connection: VoiceConnection) {
        val session = sessions[connection.guildId] ?: return
        val (endpoint, token) = servers[connection.guildId] ?: return
        connection.serverChanged(VoiceServer(endpoint, token, session))
    }

    override suspend fun stop() {
        workerVoices.values.forEach { it.stop() }
        connections.values.toList().forEach {
            connections.remove(it.guildId)
            runCatching { bot.updateVoiceState(it.guildId, null) }
            it.shutdown()
        }
    }
}

object VoiceConfig

object VoiceSupport : Plugin<VoiceConfig, Voice> {
    override fun create(application: Application, configure: VoiceConfig.() -> Unit): Voice =
        Voice(application, application.configuration["kiwi.voice.libdave"], application.plugin(Discord))
            .also { it.attach(application.container.get<Workers>()) }
}

/** Makes [Voice] injectable when kiwi-voice is on the classpath. */
class VoiceAutoConfiguration : AutoConfiguration {
    override suspend fun configure(application: Application) {
        if (!application.isInstalled(Discord) || application.isInstalled(VoiceSupport)) return
        application.provide(application.install(VoiceSupport))
    }
}
