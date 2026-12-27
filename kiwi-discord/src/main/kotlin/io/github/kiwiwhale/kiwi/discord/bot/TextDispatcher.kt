package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.action.reply
import io.github.kiwiwhale.kiwi.discord.annotation.TextCommand
import io.github.kiwiwhale.kiwi.discord.cache.Cache
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.command.guards
import io.github.kiwiwhale.kiwi.discord.context.TextContext
import io.github.kiwiwhale.kiwi.discord.context.toMessage
import io.github.kiwiwhale.kiwi.discord.entity.parseMember
import io.github.kiwiwhale.kiwi.discord.entity.parseMessage
import io.github.kiwiwhale.kiwi.discord.guard.Gatekeeper
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.start
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import java.util.*

/** Runs `@TextCommand` functions for the messages that start with the prefix. */
internal class TextDispatcher(
    private val application: Application,
    private val config: DiscordConfig,
    private val client: DiscordClient,
    private val cache: Cache,
    private val registry: HandlerRegistry,
    private val gatekeeper: Gatekeeper,
    private val recovery: Recovery,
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
        val context = TextContext(message, member, client, application.translations)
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
            toMessage(definition.handler.call(arguments))?.let { context.reply(it) }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            recovery.recover(context, e)
        }
    }
}
