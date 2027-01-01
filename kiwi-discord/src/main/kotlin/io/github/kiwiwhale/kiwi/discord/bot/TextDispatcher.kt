package io.github.kiwiwhale.kiwi.discord.bot

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.discord.cache.Cache
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.context.TextContext
import io.github.kiwiwhale.kiwi.discord.context.stream
import io.github.kiwiwhale.kiwi.discord.context.toMessages
import io.github.kiwiwhale.kiwi.discord.entity.parseMember
import io.github.kiwiwhale.kiwi.discord.entity.parseMessage
import io.github.kiwiwhale.kiwi.discord.guard.Gatekeeper
import io.github.kiwiwhale.kiwi.discord.interaction.Waiters
import io.github.kiwiwhale.kiwi.discord.internal.obj
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonObject

/** Runs `@TextCommand` functions for the messages that start with the prefix. */
internal class TextDispatcher(
    private val application: Application,
    private val config: DiscordConfig,
    private val client: DiscordClient,
    private val cache: Cache,
    private val registry: HandlerRegistry,
    private val gatekeeper: Gatekeeper,
    private val recovery: Recovery,
    private val clicks: Waiters<ComponentContext>,
) {
    suspend fun dispatch(data: JsonObject) {
        val message = parseMessage(data)
        val author = message.author ?: return
        if (author.bot || !message.content.startsWith(config.prefix)) return
        val body = message.content.removePrefix(config.prefix)
        if (body.isEmpty() || body.first().isWhitespace()) return
        val split = body.split(Regex("\\s+"))
        val definition = registry.textCommands.firstOrNull { it.matches(split) } ?: return
        val guildId = message.guildId
        // Messages carry no permissions, so they are worked out from the cached roles and channel.
        val member = data.obj("member")?.let { json ->
            val parsed = parseMember(json, data.obj("author"), guildId)
            val granted = guildId?.let { cache.permissions(it, parsed, message.channelId) }
            parsed.copy(permissions = granted.orEmpty().fold(0L) { all, p -> all or p.bit })
        }
        val context = TextContext(message, member, client, application.translations, clicks)
        var unlock: (suspend () -> Unit)? = null
        try {
            gatekeeper.refusal(context, "text:${definition.handler.name}", definition.guards)?.let {
                context.reply(it)
                return
            }
            val arguments = definition.arguments(body, context, cache)
            if (arguments == null) {
                val usage = config.prefix + definition.usage
                context.reply(application.translations.find("kiwi.usage", null, "usage" to usage)
                    ?: config.messages.usage(usage))
                return
            }
            unlock = gatekeeper.lock(context, "text:${definition.handler.name}", definition.guards)
            if (unlock == null) {
                context.reply(application.translations.find("kiwi.busy", null) ?: config.messages.busy)
                return
            }
            val confirm = definition.guards.confirm
            if (confirm != null && !context.confirm(confirm.question, confirm.yes, confirm.no)) return
            val inTime = within(application.time, definition.guards.timeout) {
                val result = definition.handler.call(arguments)
                if (result is Flow<*>) context.stream(result, config.streamInterval)
                else toMessages(result).forEach { context.reply(it) }
            }
            if (!inTime) context.reply(application.translations.find("kiwi.timeout", null) ?: config.messages.timeout)
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            recovery.recover(context, e)
        } finally {
            // Also when the bot is stopping, so that the lock isn't left behind.
            withContext(NonCancellable) { unlock?.invoke() }
        }
    }
}
