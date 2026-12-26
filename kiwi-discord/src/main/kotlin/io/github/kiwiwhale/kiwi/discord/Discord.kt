package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.Plugin
import io.github.kiwiwhale.kiwi.Store
import io.github.kiwiwhale.kiwi.discord.http.HttpTransport
import io.github.kiwiwhale.kiwi.discord.http.JdkTransport
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

enum class ActivityType(internal val code: Int) { PLAYING(0), LISTENING(2), WATCHING(3), CUSTOM(4), COMPETING(5) }

enum class Status(internal val value: String) { ONLINE("online"), IDLE("idle"), DO_NOT_DISTURB("dnd"), INVISIBLE("invisible") }

/** Texts shown to users. Change them to localise the bot. */
class BotMessages {
    var error: String = "Something went wrong."
    var missingPermission: String = "You do not have permission to use this."
    var guildOnly: String = "This can only be used in a server."
    var cooldown: (secondsLeft: Long) -> String = { "Try again in ${it}s." }
    var unknown: String = "This action is no longer available."
    var notInvoker: String = "Only the person who ran the command can use this."
    var notOwner: String = "Only the bot owner can use this."
    var missingBotPermission: (permissions: String) -> String = { "I need these permissions first: $it" }
    var usage: (usage: String) -> String = { "Usage: $it" }
}

@KiwiDsl
class DiscordConfig {
    var token: String? = null

    /** Tokens of extra bots that join voice channels for this one. See [Workers]. */
    val workers: MutableList<String> = ArrayList()

    /** Registers commands to one server, where updates apply immediately. */
    var devGuild: String? = null
    var registerCommands: Boolean = true

    /** Skips registering global commands that haven't changed. Needs a store that is kept between runs. */
    var registerOnlyChanges: Boolean = true

    /** What `@TextCommand` messages start with. */
    var prefix: String = "!"
    val intents: MutableSet<Intent> = linkedSetOf(Intent.GUILDS, Intent.DIRECT_MESSAGES)
    var activity: String? = null
    var activityType: ActivityType = ActivityType.PLAYING
    var status: Status = Status.ONLINE

    /** User ids allowed to use `@OwnerOnly` handlers. */
    val owners: MutableSet<String> = linkedSetOf()

    /** Adds a `/help` command that lists every slash command. */
    var helpCommand: Boolean = false

    /** Extra permissions for the invite link printed at startup. */
    val invitePermissions: MutableSet<Permission> = linkedSetOf()
    /** 0 uses the number Discord recommends. */
    var shards: Int = 0
    var autoDeferAfter: Duration = 2.seconds

    /** How many recent messages `bot.cache.message` remembers. 0 turns it off. */
    var messageCacheSize: Int
        get() = cacheSettings.messages
        set(value) {
            cacheSettings.messages = value
        }

    internal val cacheSettings = CacheConfig()

    /** Chooses what `bot.cache` keeps. */
    fun cache(block: CacheConfig.() -> Unit) {
        cacheSettings.block()
    }

    /** Fetches every member of each server after connecting. Needs the GUILD_MEMBERS intent. */
    var loadMembersAtStartup: Boolean = false

    /** Has Discord compress the gateway connection. */
    var compress: Boolean = true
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
        Modal::class, Autocomplete::class, Subscribe::class, Post::class, ExceptionHandler::class,
        TextCommand::class,
    )

    override fun create(application: Application, configure: DiscordConfig.() -> Unit): DiscordBot {
        val settings = application.configuration
        val config = DiscordConfig().apply {
            token = settings["discord.token"]
            devGuild = settings["discord.devGuild"]
            settings["discord.prefix"]?.let { prefix = it }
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
        val guildSettings = GuildSettings(application.container.get<Store>())
        bot.client.guildSettings = guildSettings
        application.provide(guildSettings)
        return bot
    }
}

/** A worker only sits in voice channels: no commands, no messages. */
private fun DiscordConfig.forWorker() = DiscordConfig().also { worker ->
    worker.registerCommands = false
    worker.intents.clear()
    worker.intents.addAll(listOf(Intent.GUILDS, Intent.GUILD_VOICE_STATES))
    worker.invitePermissions.addAll(listOf(Permission.CONNECT, Permission.SPEAK))
    worker.activity = activity
    worker.activityType = activityType
    worker.status = status
    worker.shards = shards
    worker.compress = compress
    worker.messageCacheSize = 0
    worker.apiUrl = apiUrl
    worker.gatewayUrl = gatewayUrl
}

fun Application.discord(block: DiscordBot.() -> Unit) = plugin(Discord).block()
