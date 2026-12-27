package io.github.kiwiwhale.kiwi.discord.panel

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.discord.action.CurrentClient
import io.github.kiwiwhale.kiwi.discord.annotation.Panel
import io.github.kiwiwhale.kiwi.discord.cache.Cache
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.context.toMessage
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.store.Store
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val PREFIX = "kiwi.panel."

/**
 * Posts `@Panel` messages and keeps them up to date. Inject it into any component.
 * Where each panel is gets saved, so it carries on after a restart.
 */
class Panels internal constructor(private val client: DiscordClient, private val cache: Cache) {
    private class Definition(val handler: Handler, val every: Duration?)
    private class Posted(val messageId: String, val guildId: String?, val digest: String)

    private val log = Log("kiwi.discord")
    private val definitions = LinkedHashMap<String, Definition>()
    private var mine: (String?) -> Boolean = { true }
    private val mutex = Mutex()
    private val loops = ArrayList<Job>()
    private lateinit var store: Store

    internal fun register(handler: Handler) {
        val panel = handler.annotation as Panel
        if (!panel.name.matches(Regex("[\\w-]+"))) {
            throw KiwiException("${handler.name}: a panel's name is letters, digits, - or _")
        }
        if (handler.parameters.any { it.type.classifier != PanelContext::class }) {
            throw KiwiException("${handler.name}: @Panel can only take a PanelContext")
        }
        val every = if (panel.every.isEmpty()) null else Duration.parse(panel.every)
        if (every != null && every < 5.seconds) throw KiwiException("${handler.name}: a panel is redrawn every 5s at most")
        if (definitions.put(panel.name, Definition(handler, every)) != null) {
            throw KiwiException("Two @Panel functions named '${panel.name}'")
        }
    }

    /** Draws every panel once, then those with an interval again and again. */
    internal fun start(scope: CoroutineScope, saved: Store, mine: (String?) -> Boolean = { true }) {
        this.mine = mine
        store = saved
        for ([name, definition] in definitions) {
            loops += scope.launch(CurrentClient(client)) {
                do {
                    refresh(name)
                    definition.every?.let { delay(it) }
                } while (definition.every != null)
            }
        }
    }

    internal fun stop() {
        loops.forEach { it.cancel() }
        loops.clear()
    }

    /** Posts the panel in a channel. One that is already there is replaced, so it moves to the bottom. */
    suspend fun show(name: String, channelId: String): Message = mutex.withLock {
        val definition = definition(name)
        val old = read(name, channelId)
        val guildId = old?.guildId ?: cache.channel(channelId)?.guildId ?: client.channel(channelId).guildId
        val message = draw(definition, channelId, guildId)
            ?: throw KiwiException("Panel '$name' returned nothing to show")
        val sent = client.send(channelId, message)
        save(name, channelId, Posted(sent.id, guildId, digest(message)))
        if (old != null) {
            try {
                client.delete(channelId, old.messageId)
            } catch (e: DiscordHttpException) {
                log.warn("Could not delete the old '$name' panel: ${e.message}")
            }
        }
        sent
    }

    /** Draws the panel again wherever it is. Nothing is sent where it looks the same. */
    suspend fun refresh(name: String) {
        val definition = definition(name)
        for (channelId in channels(name)) {
            try {
                mutex.withLock { update(name, definition, channelId) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.error("Could not update the '$name' panel in $channelId", e)
            }
        }
    }

    /** Stops updating the panel in a channel and deletes its message. */
    suspend fun remove(name: String, channelId: String): Boolean = mutex.withLock {
        val posted = read(name, channelId) ?: return false
        store.remove(key(name, channelId))
        try {
            client.delete(channelId, posted.messageId)
        } catch (e: DiscordHttpException) {
            if (e.status != 404) throw e
        }
        true
    }

    /** The channels a panel is in. */
    fun channels(name: String): List<String> = store.keys("$PREFIX$name.").map { it.removePrefix("$PREFIX$name.") }

    private suspend fun update(name: String, definition: Definition, channelId: String) {
        val posted = read(name, channelId) ?: return
        // Another process has this server, its cache and its panels.
        if (!mine(posted.guildId)) return
        val message = draw(definition, channelId, posted.guildId) ?: return
        val digest = digest(message)
        if (digest == posted.digest) return
        try {
            client.edit(channelId, posted.messageId, message)
            save(name, channelId, Posted(posted.messageId, posted.guildId, digest))
        } catch (e: DiscordHttpException) {
            if (e.status != 404) throw e
            // Someone deleted it, or the channel.
            store.remove(key(name, channelId))
        }
    }

    private suspend fun draw(definition: Definition, channelId: String, guildId: String?): OutgoingMessage? {
        val context = PanelContext(channelId, guildId)
        return toMessage(definition.handler.call(definition.handler.parameters.associateWith { context }))
    }

    private fun definition(name: String): Definition {
        if (!::store.isInitialized) throw KiwiException("Panels can be used once the bot has started")
        return definitions[name] ?: throw KiwiException("No @Panel named '$name'")
    }

    private fun key(name: String, channelId: String) = "$PREFIX$name.$channelId"

    private fun read(name: String, channelId: String): Posted? {
        val parts = store[key(name, channelId)]?.split(' ') ?: return null
        if (parts.size != 3) return null
        return Posted(parts[0], parts[1].ifEmpty { null }, parts[2])
    }

    private fun save(name: String, channelId: String, posted: Posted) {
        store[key(name, channelId)] = "${posted.messageId} ${posted.guildId.orEmpty()} ${posted.digest}"
    }

    private fun digest(message: OutgoingMessage): String = MessageDigest.getInstance("SHA-256")
        .digest(message.editJson.toString().toByteArray()).joinToString("") { "%02x".format(it) }
}
