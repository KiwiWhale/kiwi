package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.store.Leases
import io.github.kiwiwhale.kiwi.store.MemoryLeases
import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.discord.action.CurrentClient
import io.github.kiwiwhale.kiwi.discord.action.runningClients
import io.github.kiwiwhale.kiwi.discord.cache.Cache
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.command.CommandBuilder
import io.github.kiwiwhale.kiwi.discord.command.Guards
import io.github.kiwiwhale.kiwi.discord.command.Interactive
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.context.InteractionContext
import io.github.kiwiwhale.kiwi.discord.context.ModalContext
import io.github.kiwiwhale.kiwi.discord.context.Replies
import io.github.kiwiwhale.kiwi.discord.entity.Intent
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.event.*
import io.github.kiwiwhale.kiwi.discord.form.FormSchema
import io.github.kiwiwhale.kiwi.discord.guard.Gatekeeper
import io.github.kiwiwhale.kiwi.discord.guard.GuardCheck
import io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException
import io.github.kiwiwhale.kiwi.discord.http.HttpTransport
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.emoji.Emojis
import io.github.kiwiwhale.kiwi.discord.message.LiveMessages
import io.github.kiwiwhale.kiwi.discord.panel.Panels
import io.github.kiwiwhale.kiwi.discord.variable.Variables
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.plugin.PluginInstance
import io.github.kiwiwhale.kiwi.store.Store
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.reflect.KClass
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class DiscordBot internal constructor(
    private val application: Application,
    private val config: DiscordConfig,
    token: String,
    transport: HttpTransport,
    private val connectGateway: Boolean,
    private val workerNumber: Int = 0,
    internal val workerBots: List<DiscordBot> = emptyList(),
) : PluginInstance {
    private val log = Log("kiwi.discord")
    private val rest = RestClient(transport)
    val client = DiscordClient(rest).also {
        it.translations = application.translations
        it.time = application.time
        it.intents = config.intents
    }

    /** Servers, channels, roles and members as last reported by the gateway. */
    val cache = Cache(config.cacheSettings).also { client.cache = it }

    private val checks = HashMap<KClass<out Annotation>, GuardCheck<Annotation>>()
    private val replies = Replies(application.translations, config.messages)
    private val memoryLeases = MemoryLeases { application.time }
    private val gatekeeper = Gatekeeper(config.owners, cache, replies, checks) {
        application.container.find(Leases::class) as Leases? ?: memoryLeases
    }
    private val recovery = Recovery(replies)
    val panels = Panels(client, cache)

    /** The emojis of `resources/emojis` and any the application already has. */
    val emojis = Emojis()

    /** Messages that are kept up to date, one for each key. */
    val liveMessages = LiveMessages(client) { application.container.get<Store>() }

    /** The `@Variable` and `@Options` functions. */
    val variables = Variables(cache)
    private val errors = config.errorChannel?.takeIf { workerNumber == 0 }?.let { ErrorReports(client, it, token) }
    private val hub = EventHub(client, cache, log) { application.time }
    private val registry = HandlerRegistry(application, hub, recovery, panels, variables, checks)
    private val interactions =
        InteractionDispatcher(application, config, client, rest, registry, gatekeeper, replies, recovery, log)
    private val texts = TextDispatcher(
        application, config, client, cache, registry, gatekeeper, recovery, interactions.clicks,
    )
    private val registrar = CommandRegistrar(application, config, rest, log)
    private val shards = Shards(
        application, config, token, rest, log, if (workerNumber == 0) "" else "worker $workerNumber ",
    )
    private val state = GuildState(cache, log)

    private val jobs = SupervisorJob(application.scope.coroutineContext[Job])
    private val work = CoroutineScope(application.scope.coroutineContext + jobs + CurrentClient(client))

    private val voiceWatch = VoiceWatch(cache, work, config.aloneAfter) { event ->
        publish(event)
        if (config.leaveWhenAlone) updateVoiceState(event.guildId, null)
    }

    @Volatile
    private var watchesVoice = false

    @Volatile
    private var applicationId = ""

    /** Servers the bot is in, as far as the gateway has reported. */
    val guildCount: Int get() = state.count

    /**
     * Whether this process runs shard 0, which is always true unless `discord.shardIds` splits the bot.
     * `@Every` and `@Cron` run in every process, so check it in those that should run once.
     */
    val isPrimary: Boolean get() = shards.primary

    /**
     * Fails for a form class that could not be shown: a type that can't be asked for, or an `@Options`
     * or `{name}` that no function answers to. Call it from a test, so users never find out first.
     */
    fun <T : Any> checkForm(type: KClass<T>) = FormSchema(type).check(variables)

    inline fun <reified T : Any> checkForm() = checkForm(T::class)

    /** Gateway round trip, or null right after connecting. */
    val latency: Duration? get() = shards.latency

    /**
     * Asks Discord for every member of a server and caches them. Needs the GUILD_MEMBERS intent.
     * Returns what is cached if Discord doesn't finish in [timeout].
     */
    suspend fun loadMembers(guildId: String, timeout: Duration = 30.seconds): List<Member> {
        if (Intent.GUILD_MEMBERS !in config.intents) throw KiwiException("loadMembers needs the GUILD_MEMBERS intent")
        if (shards.isEmpty) throw KiwiException("loadMembers needs a gateway connection")
        state.requestMembers(guildId, shards.of(guildId), timeout)
        return cache.members(guildId)
    }

    /**
     * Joins, moves to or (with a null [channelId]) leaves a voice channel.
     * The audio itself is the job of the kiwi-voice module.
     */
    suspend fun updateVoiceState(guildId: String, channelId: String?, mute: Boolean = false, deaf: Boolean = false) {
        if (shards.isEmpty) throw KiwiException("Voice needs a gateway connection")
        shards.of(guildId).send(4, buildJsonObject {
            put("guild_id", guildId)
            put("channel_id", channelId)
            put("self_mute", mute)
            put("self_deaf", deaf)
        })
    }

    /** Changes the status shown under the bot's name. Don't call it more than a few times a minute. */
    suspend fun presence(activity: String, type: ActivityType = ActivityType.PLAYING, status: Status = Status.ONLINE) =
        shards.presence(activity, type, status)

    /** The link that adds this bot to a server, asking for every permission the bot declares. */
    fun inviteUrl(): String {
        val wanted = buildSet {
            addAll(this@DiscordBot.config.invitePermissions)
            addAll(this@DiscordBot.registry.botPermissions)
            addAll(listOf(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGES, Permission.EMBED_LINKS))
        }
        val bits = wanted.fold(0L) { all, p -> all or p.bit }
        return "https://discord.com/oauth2/authorize?client_id=$applicationId" +
            "&scope=bot+applications.commands&permissions=$bits"
    }

    /**
     * Waits for the next matching event. Returns null on timeout.
     * The intents for it must be enabled, by a subscriber or in `intents`.
     */
    suspend fun <E : DiscordEvent> awaitEvent(
        type: KClass<E>, timeout: Duration = 1.minutes, predicate: (E) -> Boolean = { true },
    ): E? = hub.await(type, timeout, predicate)

    suspend inline fun <reified E : DiscordEvent> awaitEvent(
        timeout: Duration = 1.minutes, noinline predicate: (E) -> Boolean = { true },
    ): E? = awaitEvent(E::class, timeout, predicate)

    /**
     * Events of one type as they arrive, for as long as the flow is collected.
     * The intents for them must be enabled, by a subscriber or in `intents`.
     */
    fun <E : DiscordEvent> events(type: KClass<E>): Flow<E> = hub.flow(type)

    inline fun <reified E : DiscordEvent> events(): Flow<E> = events(E::class)

    /** The next message in a channel, optionally from one user, or null after [timeout]. */
    suspend fun awaitMessage(channelId: String, userId: String? = null, timeout: Duration = 1.minutes): Message? =
        awaitEvent<MessageCreate>(timeout) {
            it.message.channelId == channelId &&
                (if (userId == null) it.message.author?.bot != true else it.message.author?.id == userId)
        }?.message

    /** The next reaction added to a message, optionally by one user, or null after [timeout]. */
    suspend fun awaitReaction(messageId: String, userId: String? = null, timeout: Duration = 1.minutes): ReactionAdd? =
        awaitEvent<ReactionAdd>(timeout) {
            it.messageId == messageId && (if (userId == null) it.userId != cache.self?.id else it.userId == userId)
        }

    fun slash(name: String, description: String = "No description", block: CommandBuilder.() -> Unit) {
        registry.commands += CommandBuilder(name, description).apply(block).build()
    }

    fun button(id: String, block: suspend ComponentContext.() -> Any?) =
        registry.buttons.add(id, Interactive(Guards()) { it.block() })

    fun select(id: String, block: suspend ComponentContext.() -> Any?) =
        registry.selects.add(id, Interactive(Guards()) { it.block() })

    fun modal(id: String, block: suspend ModalContext.() -> Any?) =
        registry.modals.add(id, Interactive(Guards()) { it.block() })

    fun <E : DiscordEvent> subscribe(type: KClass<E>, block: suspend (E) -> Unit) = hub.subscribe(type, block)

    inline fun <reified E : DiscordEvent> subscribe(noinline block: suspend (E) -> Unit) = subscribe(E::class, block)

    /** Wraps every command, component and modal handler. */
    fun intercept(interceptor: Interceptor) {
        interactions.interceptors += interceptor
    }

    fun onError(listener: suspend (InteractionContext, Throwable) -> Unit) {
        recovery.listener = listener
    }

    override suspend fun start(handlers: List<Handler>) {
        registry.register(handlers)
        if (workerNumber == 0) runningClients += client
        if (config.helpCommand) registry.addHelp()
        hub.types.forEach { config.intents.addAll(intentsFor(it)) }
        watchesVoice = config.leaveWhenAlone || VoiceEmpty::class in hub.types
        if (config.leaveWhenAlone || registry.usesSameVoice) config.intents.add(Intent.GUILD_VOICE_STATES)
        if (registry.textCommands.isNotEmpty()) {
            config.intents.addAll(listOf(Intent.GUILD_MESSAGES, Intent.DIRECT_MESSAGES, Intent.MESSAGE_CONTENT))
        }
        if (config.loadMembersAtStartup) config.intents.add(Intent.GUILD_MEMBERS)
        val self = try {
            rest.request("GET", "/applications/@me") as? JsonObject
        } catch (e: DiscordHttpException) {
            if (e.status != 401) throw e
            val which = if (workerNumber == 0) "DISCORD_TOKEN" else "the token of worker $workerNumber"
            throw KiwiException(
                "Discord refused $which. Copy it again from https://discord.com/developers/applications" +
                    "  ->  your application  ->  Bot", e,
            )
        }
        applicationId = self?.stringOrNull("id") ?: throw KiwiException("Could not read the application id")
        // Said here in words, rather than as close code 4014 after connecting.
        val flags = self.int("flags")
        if (connectGateway && flags != null) {
            missingSwitches(applicationId, flags, config.intents)?.let { throw KiwiException(it) }
        }
        client.applicationId = applicationId
        client.later = work
        if (workerNumber == 0) emojis.sync(client, application.root.java.classLoader, upload = shards.primary)
        interactions.applicationId = applicationId
        // Printed first: registering to a server fails until the bot has been invited to it.
        val who = if (workerNumber == 0) "the bot" else "worker $workerNumber"
        if (connectGateway) log.info("Invite $who: ${inviteUrl()}")
        // Both wait on Discord and neither needs the other, so they go at the same time.
        coroutineScope {
            if (config.registerCommands && shards.primary) launch { registerCommands() }
            if (connectGateway) shards.connect(::receive, stopApplicationOnFailure = workerNumber == 0)
        }
        if (workerNumber == 0) application.metrics.gauge("kiwi_guilds") { guildCount }
        errors?.start(work)
        if (workerNumber == 0) panels.start(work, application.container.get<Store>()) { guildId ->
            if (guildId == null) shards.primary else shards.holds(guildId)
        }
        for (worker in workerBots) {
            try {
                worker.start(emptyList())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                workerBots.forEach { it.stop() }
                stop()
                throw KiwiException("Worker ${worker.workerNumber} could not start: ${e.message}", e)
            }
        }
    }

    private suspend fun registerCommands() {
        try {
            registrar.register(applicationId, registry.commands)
        } catch (e: DiscordHttpException) {
            val server = config.devGuild
            if (e.status != 403 || server.isNullOrBlank()) throw e
            throw KiwiException(
                "The bot is not in server $server (discord.devGuild), so it can't add commands there. " +
                    "Invite it: ${inviteUrl()}", e,
            )
        }
    }

    /** Without a gateway there is nothing to ask, so the answer is yes. */
    internal fun isIn(guildId: String): Boolean = !connectGateway || guildId in state

    override suspend fun stop() {
        runningClients -= client
        panels.stop()
        errors?.stop()
        workerBots.forEach { it.stop() }
        shards.close()
        withTimeoutOrNull(5000.milliseconds) { jobs.children.toList().joinAll() }
        work.cancel()
    }

    private fun loadMembersOnJoin(name: String, data: JsonObject) {
        if (!config.loadMembersAtStartup || name != "GUILD_CREATE") return
        val guildId = data.string("id")
        work.launch {
            try {
                loadMembers(guildId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.warn("Could not load the members of $guildId: ${e.message}")
            }
        }
    }

    private fun receive(name: String, data: JsonObject) {
        // Tracked here, in gateway order: a GUILD_CREATE handled before READY would look like a new server.
        val tracked = state.track(name, data)
        loadMembersOnJoin(name, data)
        work.launch {
            try {
                if (name == "INTERACTION_CREATE") handleInteraction(data) else deliver(name, data, tracked)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.error("Failed to handle $name", e)
            }
        }
    }

    /** Feeds a gateway dispatch to subscribers and returns when they have finished. */
    suspend fun publish(name: String, data: JsonObject) = deliver(name, data, state.track(name, data))

    suspend fun publish(event: DiscordEvent): Unit = hub.publish(event)

    /** Handles one INTERACTION_CREATE payload and returns when the handler has finished. */
    suspend fun handleInteraction(json: JsonObject) = interactions.dispatch(json)

    /** Updates [cache] from a gateway event without telling subscribers. The test module uses it. */
    fun seedCache(name: String, data: JsonObject) {
        cache.apply(name, data)
    }

    private suspend fun deliver(name: String, data: JsonObject, tracked: GuildState.Tracked) {
        if (name == "MESSAGE_CREATE" && registry.textCommands.isNotEmpty()) {
            coroutineScope {
                launch { texts.dispatch(data) }
                deliverEvents(name, data, tracked)
            }
        } else deliverEvents(name, data, tracked)
    }

    private suspend fun deliverEvents(name: String, data: JsonObject, tracked: GuildState.Tracked) {
        log.debug { "Event $name" }
        publish(RawEvent(name, data))
        tracked.join?.let { publish(it) }
        parseEvent(name, data, tracked.previous)?.let { event ->
            if (watchesVoice && event is VoiceStateUpdate) event.guildId?.let(voiceWatch::check)
            if (event is MessageCreate && event.message.guildId == null && event.message.author?.bot == false) {
                client.directReplies.offerAll(event.message)
            }
            if (event is MessageCreate && event.message.author?.bot == false) client.channelReplies.offer(event.message)
            publish(event)
        }
    }
}
