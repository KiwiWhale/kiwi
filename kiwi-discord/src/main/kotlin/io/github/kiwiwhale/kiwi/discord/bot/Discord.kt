package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.annotation.Autocomplete
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.ExceptionHandler
import io.github.kiwiwhale.kiwi.discord.annotation.MessageCommand
import io.github.kiwiwhale.kiwi.discord.annotation.Modal
import io.github.kiwiwhale.kiwi.discord.annotation.Panel
import io.github.kiwiwhale.kiwi.discord.annotation.Post
import io.github.kiwiwhale.kiwi.discord.annotation.Select
import io.github.kiwiwhale.kiwi.discord.annotation.Subscribe
import io.github.kiwiwhale.kiwi.discord.annotation.TextCommand
import io.github.kiwiwhale.kiwi.discord.annotation.UserCommand
import io.github.kiwiwhale.kiwi.discord.entity.Intent
import io.github.kiwiwhale.kiwi.discord.http.HttpTransport
import io.github.kiwiwhale.kiwi.discord.http.JdkTransport
import io.github.kiwiwhale.kiwi.discord.settings.GuildSettings
import io.github.kiwiwhale.kiwi.plugin.Plugin
import io.github.kiwiwhale.kiwi.store.Store

/** Replaces the network. Provided by the test module. */
class DiscordBackend(val transport: HttpTransport, val connectGateway: Boolean)

object Discord : Plugin<DiscordConfig, DiscordBot> {
    override val handles = setOf(
        Command::class, UserCommand::class, MessageCommand::class, Button::class, Select::class,
        Modal::class, Autocomplete::class, Subscribe::class, Post::class, ExceptionHandler::class,
        TextCommand::class, Panel::class,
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
            settings["discord.owners"]?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
                ?.let(owners::addAll)
            configure()
        }
        val backend = application.container.find(DiscordBackend::class) as DiscordBackend?
        val token = if (backend != null) "test-token" else config.token?.trim()?.ifEmpty { null }
            ?: settings.require("discord.token")
        val transport = backend?.transport ?: JdkTransport(config.apiUrl, token)
        val workerTokens = config.workers.map { it.trim() }.filter { it.isNotEmpty() }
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
        val guildSettings = GuildSettings(application.container.get<Store>())
        bot.client.guildSettings = guildSettings
        application.provide(guildSettings)
        return bot
    }
}

fun Application.discord(block: DiscordBot.() -> Unit) = plugin(Discord).block()
