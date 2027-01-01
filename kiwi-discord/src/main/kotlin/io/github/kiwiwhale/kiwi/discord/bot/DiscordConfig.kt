package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.discord.cache.CacheConfig
import io.github.kiwiwhale.kiwi.discord.entity.Intent
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.event.VoiceEmpty
import io.github.kiwiwhale.kiwi.discord.message.KiwiDsl
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

@KiwiDsl
class DiscordConfig {
    var token: String? = null

    /** Tokens of extra bots that join voice channels for this one. See [Workers]. */
    val workers: MutableList<String> = ArrayList()

    /** Registers commands to one server, where updates apply immediately. */
    var devGuild: String? = null
    var registerCommands: Boolean = true

    /** Skips registering commands that haven't changed. Needs a store that is kept between runs. */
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

    /**
     * The shards this process runs, when a bot is split over several. Empty runs all of them.
     * Also `discord.shardIds`, such as `0,1` or `4-7`. Needs [shards] to be the total.
     */
    val shardIds: MutableSet<Int> = sortedSetOf()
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

    /** Leaves a voice channel once only bots are left in it. Also `discord.leaveWhenAlone`. */
    var leaveWhenAlone: Boolean = false

    /** How long the bot has to be alone before [VoiceEmpty] and [leaveWhenAlone]. Also `discord.aloneAfter`. */
    var aloneAfter: Duration = 2.seconds

    /** The shortest time between two edits of a reply that a handler returned as a `Flow`. */
    var streamInterval: Duration = 1.seconds

    /** Has Discord compress the gateway connection. */
    var compress: Boolean = true

    /** Talks to the gateway in Erlang's binary format, which is smaller than JSON. Also `discord.etf`. */
    var etf: Boolean = false
    var apiUrl: String = "https://discord.com/api/v10"
    var gatewayUrl: String? = null
    val messages: BotMessages = BotMessages()

    internal val commandList = ArrayList<DiscordBot.() -> Unit>()
    internal val moduleList = ArrayList<Application.() -> Unit>()

    val commandBlocks: List<DiscordBot.() -> Unit> get() = commandList
    val moduleBlocks: List<Application.() -> Unit> get() = moduleList

    /** Logged errors are copied to this channel. Also `discord.errorChannel`. Keep it private. */
    var errorChannel: String? = null

    /** Commands, components and events written with the DSL. */
    fun commands(block: DiscordBot.() -> Unit) {
        commandList.add(block)
    }

    /** Access to the application, for example to install your own plugins. */
    fun modules(block: Application.() -> Unit) {
        moduleList.add(block)
    }
}

/** A worker only sits in voice channels: no commands, no messages. */
internal fun DiscordConfig.forWorker() = DiscordConfig().also { worker ->
    worker.registerCommands = false
    worker.intents.clear()
    worker.intents.addAll(listOf(Intent.GUILDS, Intent.GUILD_VOICE_STATES))
    worker.invitePermissions.addAll(listOf(Permission.CONNECT, Permission.SPEAK))
    worker.activity = activity
    worker.activityType = activityType
    worker.status = status
    worker.shards = shards
    worker.compress = compress
    worker.etf = etf
    worker.messageCacheSize = 0
    worker.apiUrl = apiUrl
    worker.gatewayUrl = gatewayUrl
}
