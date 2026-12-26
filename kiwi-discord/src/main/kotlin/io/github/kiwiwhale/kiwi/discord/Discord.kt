package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.Plugin
import io.github.kiwiwhale.kiwi.discord.http.HttpTransport
import io.github.kiwiwhale.kiwi.discord.http.JdkTransport
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Texts shown to users. Change them to localise the bot. */
class BotMessages {
    var error: String = "Something went wrong."
    var missingPermission: String = "You do not have permission to use this."
    var guildOnly: String = "This can only be used in a server."
    var cooldown: (secondsLeft: Long) -> String = { "Try again in ${it}s." }
    var unknown: String = "This action is no longer available."
    var notInvoker: String = "Only the person who ran the command can use this."
}

@KiwiDsl
class DiscordConfig {
    var token: String? = null

    /** Registers commands to one server, where updates apply immediately. */
    var devGuild: String? = null
    var registerCommands: Boolean = true
    val intents: MutableSet<Intent> = linkedSetOf(Intent.GUILDS)
    var activity: String? = null
    var shards: Int = 1
    var autoDeferAfter: Duration = 2.seconds
    var apiUrl: String = "https://discord.com/api/v10"
    var gatewayUrl: String? = null
    val messages: BotMessages = BotMessages()

    internal val commandList = ArrayList<DiscordBot.() -> Unit>()
    internal val moduleList = ArrayList<Application.() -> Unit>()

    val commandBlocks: List<DiscordBot.() -> Unit> get() = commandList
    val moduleBlocks: List<Application.() -> Unit> get() = moduleList

    /** Commands, components and events written with the DSL. */
    fun commands(block: DiscordBot.() -> Unit) {
        commandList.add(block)
    }

    /** Access to the application, for example to install your own plugins. */
    fun modules(block: Application.() -> Unit) {
        moduleList.add(block)
    }
}

/** Replaces the network. Provided by the test module. */
class DiscordBackend(val transport: HttpTransport, val connectGateway: Boolean)

object Discord : Plugin<DiscordConfig, DiscordBot> {
    override val handles = setOf(
        Command::class, UserCommand::class, MessageCommand::class, Button::class, Select::class,
        Modal::class, Autocomplete::class, Subscribe::class,
    )

    override fun create(application: Application, configure: DiscordConfig.() -> Unit): DiscordBot {
        val settings = application.configuration
        val config = DiscordConfig().apply {
            token = settings["discord.token"]
            devGuild = settings["discord.devGuild"]
            configure()
        }
        val backend = application.container.find(DiscordBackend::class) as DiscordBackend?
        val token = if (backend != null) "test-token" else config.token?.trim()?.ifEmpty { null }
            ?: settings.require("discord.token")
        val transport = backend?.transport ?: JdkTransport(config.apiUrl, token)
        val bot = DiscordBot(application, config, token, transport, backend?.connectGateway ?: true)
        application.provide(bot)
        application.provide(bot.client)
        return bot
    }
}

fun Application.discord(block: DiscordBot.() -> Unit) = plugin(Discord).block()
