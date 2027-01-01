package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.annotation.*
import io.github.kiwiwhale.kiwi.discord.entity.Intent
import io.github.kiwiwhale.kiwi.discord.http.HttpTransport
import io.github.kiwiwhale.kiwi.discord.http.JdkTransport
import io.github.kiwiwhale.kiwi.discord.settings.GuildSettings
import io.github.kiwiwhale.kiwi.plugin.Plugin
import io.github.kiwiwhale.kiwi.store.Store
import kotlin.time.Duration

/** Replaces the network. Provided by the test module. */
class DiscordBackend(val transport: HttpTransport, val connectGateway: Boolean)

object Discord : Plugin<DiscordConfig, DiscordBot> {
    override val handles = setOf(
        Command::class, UserCommand::class, MessageCommand::class, Button::class, Select::class,
        Modal::class, Autocomplete::class, Subscribe::class, Post::class, ExceptionHandler::class,
        TextCommand::class, Panel::class, Variable::class, Options::class,
    )

    override fun create(application: Application, configure: DiscordConfig.() -> Unit): DiscordBot {
        val settings = application.configuration
        val config = DiscordConfig().apply {
            token = settings["discord.token"]
            devGuild = settings["discord.devGuild"]
            settings["discord.prefix"]?.let { prefix = it }
            errorChannel = settings["discord.errorChannel"]?.ifBlank { null }
            settings["discord.workers"]?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
                ?.let(workers::addAll)
            settings["discord.shards"]?.ifBlank { null }?.let { shards = number(it, "discord.shards") }
            settings["discord.shardIds"]?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.forEach {
                val first = number(it.substringBefore('-'), "discord.shardIds")
                shardIds.addAll(first..number(it.substringAfter('-'), "discord.shardIds"))
            }
            settings["discord.owners"]?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
                ?.let(owners::addAll)
            settings["discord.leaveWhenAlone"]?.let { leaveWhenAlone = it.toBoolean() }
            settings["discord.etf"]?.let { etf = it.toBoolean() }
            settings["discord.aloneAfter"]?.ifBlank { null }?.let { aloneAfter = Duration.parse(it) }
            configure()
        }
        if (config.shardIds.isNotEmpty()) {
            if (config.shards <= 0 || config.shardIds.any { it !in 0 until config.shards }) {
                throw KiwiException("discord.shardIds need discord.shards, the total, and go from 0 to one less")
            }
            // Tasks added here are run here, not by the process that holds shard 0 as well.
            if (0 !in config.shardIds && application.instance.isEmpty()) {
                application.instance = "shard" + config.shardIds.min()
            }
        }
        val backend = application.container.find(DiscordBackend::class) as DiscordBackend?
        val token = if (backend != null) "test-token" else cleanToken(config.token.orEmpty()).ifEmpty { null }
            ?: cleanToken(settings.require("discord.token"))
        val transport = backend?.transport ?: JdkTransport(config.apiUrl, token)
        val workerTokens = config.workers.map(::cleanToken).filter { it.isNotEmpty() }
        if (workerTokens.toSet().size != workerTokens.size || (backend == null && token in workerTokens)) {
            throw KiwiException("Every bot in discord.token and discord.workers needs its own token")
        }
        val workerBots = workerTokens.mapIndexed { index, workerToken ->
            DiscordBot(
                application, config.forWorker(),
                if (backend != null) "test-token" else workerToken,
                backend?.transport ?: JdkTransport(config.apiUrl, workerToken),
                backend?.connectGateway ?: true,
                workerNumber = index + 1,
            )
        }
        if (workerBots.isNotEmpty()) config.intents.add(Intent.GUILD_VOICE_STATES)
        val bot = DiscordBot(application, config, token, transport, backend?.connectGateway ?: true, workerBots = workerBots)
        application.provide(Workers(bot))
        application.provide(bot)
        application.provide(bot.client)
        application.provide(bot.panels)
        application.provide(bot.variables)
        bot.client.variables = bot.variables
        bot.client.store = application.container.get<Store>()
        val guildSettings = GuildSettings(application.container.get<Store>())
        application.provide(bot.emojis)
        application.provide(bot.liveMessages)
        bot.client.guildSettings = guildSettings
        application.provide(guildSettings)
        return bot
    }
}

fun Application.discord(block: DiscordBot.() -> Unit) = plugin(Discord).block()

private fun number(text: String, key: String): Int =
    text.trim().toIntOrNull() ?: throw KiwiException("$key must be a number: $text")

// Pasting often brings quotes or the "Bot " of a header along.
internal fun cleanToken(pasted: String): String = pasted.trim().trim('"', '\'').removePrefix("Bot ").trim()
