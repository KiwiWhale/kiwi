package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.Handler
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.Log
import io.github.kiwiwhale.kiwi.PluginInstance
import io.github.kiwiwhale.kiwi.discord.gateway.Gateway
import io.github.kiwiwhale.kiwi.discord.gateway.Identity
import io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException
import io.github.kiwiwhale.kiwi.discord.http.HttpTransport
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.reflect.KClass
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.isSubclassOf
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

typealias Interceptor = suspend (InteractionContext, proceed: suspend () -> Any?) -> Any?

class DiscordBot internal constructor(
    private val application: Application,
    private val config: DiscordConfig,
    private val token: String,
    transport: HttpTransport,
    private val connectGateway: Boolean,
    private val workerNumber: Int = 0,
    internal val workerBots: List<DiscordBot> = emptyList(),
) : PluginInstance {
    private class Subscription(val type: KClass<*>, val name: String, val block: suspend (DiscordEvent) -> Unit)

    private val log = Log("kiwi.discord")
    private val rest = RestClient(transport)
    val client = DiscordClient(rest).also { it.translations = application.translations }
    private val errorHandlers = ArrayList<ErrorHandler>()
    private val textCommands = ArrayList<TextDefinition>()
    private val checks = HashMap<KClass<out Annotation>, GuardCheck<Annotation>>()

    /** Servers, channels, roles and members as last reported by the gateway. */
    val cache = Cache(config.messageCacheSize)

    private val commands = ArrayList<CommandDefinition>()
    private val buttons = Routes<Interactive<ComponentContext>>("Button")
    private val selects = Routes<Interactive<ComponentContext>>("Select menu")
    private val modals = Routes<Interactive<ModalContext>>("Modal")
    private val completers = HashMap<Pair<String, String>, suspend (AutocompleteContext) -> List<Choice>>()
    private val subscriptions = ArrayList<Subscription>()
    private val interceptors = ArrayList<Interceptor>()
    private val clicks = Waiters<ComponentContext>()
    private val eventWaiters = Waiters<DiscordEvent>()
    private val gateways = CopyOnWriteArrayList<Gateway>()
    private val guilds = ConcurrentHashMap.newKeySet<String>()
    private val memberRequests = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
    private var errorListener: (suspend (InteractionContext, Throwable) -> Unit)? = null
    private val cooldowns = ConcurrentHashMap<String, Long>()

    private val jobs = SupervisorJob(application.scope.coroutineContext[Job])
    private val work = CoroutineScope(application.scope.coroutineContext + jobs)
    private val connections = ArrayList<Job>()

    @Volatile
    private var applicationId = ""

    /** Servers the bot is in, as far as the gateway has reported. */
    val guildCount: Int get() = guilds.size

    /** Gateway round trip, or null right after connecting. */
    val latency: Duration?
        get() = gateways.firstNotNullOfOrNull { it.latencyNanos }?.nanoseconds

    /**
     * Asks Discord for every member of a server and caches them. Needs the GUILD_MEMBERS intent.
     * Returns what is cached if Discord doesn't finish in [timeout].
     */
    suspend fun loadMembers(guildId: String, timeout: Duration = 30.seconds): List<Member> {
        if (Intent.GUILD_MEMBERS !in config.intents) throw KiwiException("loadMembers needs the GUILD_MEMBERS intent")
        if (gateways.isEmpty()) throw KiwiException("loadMembers needs a gateway connection")
        val nonce = UUID.randomUUID().toString().replace("-", "")
        val done = CompletableDeferred<Unit>()
        memberRequests[nonce] = done
        try {
            shardOf(guildId).send(8, buildJsonObject {
                put("guild_id", guildId)
                put("query", "")
                put("limit", 0)
                put("nonce", nonce)
            })
            withTimeoutOrNull(timeout) { done.await() }
        } finally {
            memberRequests.remove(nonce)
        }
        return cache.members(guildId)
    }

    /**
     * Joins, moves to or (with a null [channelId]) leaves a voice channel.
     * The audio itself is the job of the kiwi-voice module.
     */
    suspend fun updateVoiceState(guildId: String, channelId: String?, mute: Boolean = false, deaf: Boolean = false) {
        if (gateways.isEmpty()) throw KiwiException("Voice needs a gateway connection")
        shardOf(guildId).send(4, buildJsonObject {
            put("guild_id", guildId)
            put("channel_id", channelId)
            put("self_mute", mute)
            put("self_deaf", deaf)
        })
    }

    private fun shardOf(guildId: String): Gateway = gateways[((guildId.toLong() shr 22) % gateways.size).toInt()]

    /** Changes the status shown under the bot's name. Don't call it more than a few times a minute. */
    suspend fun presence(activity: String, type: ActivityType = ActivityType.PLAYING, status: Status = Status.ONLINE) {
        val json = presenceJson(activity, type, status)
        gateways.forEach { it.updatePresence(json) }
    }

    /** The link that adds this bot to a server, asking for every permission the bot declares. */
    fun inviteUrl(): String {
        val guards = commands.map { it.guards } + (buttons.values + selects.values + modals.values).map { it.guards }
        val wanted = config.invitePermissions + guards.flatMap { it.botPermissions } +
            listOf(Permission.VIEW_CHANNEL, Permission.SEND_MESSAGES, Permission.EMBED_LINKS)
        val bits = wanted.fold(0L) { all, p -> all or p.bit }
        return "https://discord.com/oauth2/authorize?client_id=$applicationId" +
            "&scope=bot+applications.commands&permissions=$bits"
    }

    /**
     * Waits for the next matching event. Returns null on timeout.
     * The intents for it must be enabled, by a subscriber or in `intents`.
     */
    @Suppress("UNCHECKED_CAST")
    suspend fun <E : DiscordEvent> awaitEvent(
        type: KClass<E>, timeout: Duration = 1.minutes, predicate: (E) -> Boolean = { true },
    ): E? = eventWaiters.expect { type.isInstance(it) && predicate(it as E) }.await(timeout) as E?

    suspend inline fun <reified E : DiscordEvent> awaitEvent(
        timeout: Duration = 1.minutes, noinline predicate: (E) -> Boolean = { true },
    ): E? = awaitEvent(E::class, timeout, predicate)

    fun slash(name: String, description: String = "No description", block: CommandBuilder.() -> Unit) {
        commands += CommandBuilder(name, description).apply(block).build()
    }

    fun button(id: String, block: suspend ComponentContext.() -> Any?) =
        buttons.add(id, Interactive(Guards()) { it.block() })

    fun select(id: String, block: suspend ComponentContext.() -> Any?) =
        selects.add(id, Interactive(Guards()) { it.block() })

    fun modal(id: String, block: suspend ModalContext.() -> Any?) =
        modals.add(id, Interactive(Guards()) { it.block() })

    @Suppress("UNCHECKED_CAST")
    fun <E : DiscordEvent> subscribe(type: KClass<E>, block: suspend (E) -> Unit) {
        subscriptions += Subscription(type, "subscribe<${type.simpleName}>") { block(it as E) }
    }

    inline fun <reified E : DiscordEvent> subscribe(noinline block: suspend (E) -> Unit) = subscribe(E::class, block)

    /** Wraps every command, component and modal handler. */
    fun intercept(interceptor: Interceptor) {
        interceptors += interceptor
    }

    fun onError(listener: suspend (InteractionContext, Throwable) -> Unit) {
        errorListener = listener
    }

    override suspend fun start(handlers: List<Handler>) {
        register(handlers)
        if (config.helpCommand && commands.none { it.type == 1 && it.name == "help" }) {
            commands += helpCommand()
            validateCommands(commands)
        }
        subscriptions.forEach { config.intents.addAll(intentsFor(it.type)) }
        if (textCommands.isNotEmpty()) {
            config.intents.addAll(listOf(Intent.GUILD_MESSAGES, Intent.DIRECT_MESSAGES, Intent.MESSAGE_CONTENT))
        }
        applicationId = (rest.request("GET", "/applications/@me") as? JsonObject)?.stringOrNull("id")
            ?: throw KiwiException("Could not read the application id")
        client.applicationId = applicationId
        // Printed first: registering to a server fails until the bot has been invited to it.
        val who = if (workerNumber == 0) "the bot" else "worker $workerNumber"
        if (connectGateway) log.info("Invite $who: ${inviteUrl()}")
        if (config.registerCommands) registerCommands()
        if (connectGateway) connect()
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

    /** Without a gateway there is nothing to ask, so the answer is yes. */
    internal fun isIn(guildId: String): Boolean = !connectGateway || guildId in guilds

    override suspend fun stop() {
        workerBots.forEach { it.stop() }
        connections.forEach { it.cancel() }
        connections.joinAll()
        withTimeoutOrNull(5000) { jobs.children.toList().joinAll() }
        work.cancel()
    }

    private fun register(handlers: List<Handler>) {
        val completions = ArrayList<Handler>()
        for (handler in handlers) {
            when (val annotation = handler.annotation) {
                is Command -> commands += slashCommand(handler, annotation)
                is UserCommand -> commands += menuCommand(handler, annotation.name, 2)
                is MessageCommand -> commands += menuCommand(handler, annotation.name, 3)
                is Button -> buttons.add(annotation.id, componentHandler(handler, annotation.id, select = false))
                is Select -> selects.add(annotation.id, componentHandler(handler, annotation.id, select = true))
                is Modal -> modals.add(annotation.id, modalHandler(handler, annotation.id))
                is Autocomplete -> completions += handler
                is Subscribe -> subscriptions += subscription(handler)
                is ExceptionHandler -> errorHandlers += errorHandler(handler)
                is TextCommand -> textCommands += textCommand(handler, annotation.name)
            }
        }
        for (command in commands) {
            command.options.forEach { option ->
                option.completer?.let { completers[command.name to option.name] = it }
            }
        }
        for (handler in completions) {
            val target = handler.annotation as Autocomplete
            val option = commands.firstOrNull { it.name == target.command }?.options
                ?.firstOrNull { it.name == target.option }
                ?: throw KiwiException("${handler.name}: no option '${target.option}' on '${target.command}'")
            if (option.kind != ValueKind.STRING) throw KiwiException("${handler.name}: only String options autocomplete")
            val block = completer(handler)
            option.completer = block
            completers[target.command to target.option] = block
        }
        validateCommands(commands)
        // The longest name is tried first, so "tag add" wins over "tag".
        textCommands.sortByDescending { it.name.size }
        textCommands.groupBy { it.name.joinToString(" ").lowercase() }.values.firstOrNull { it.size > 1 }?.let { same ->
            throw KiwiException("Two @TextCommand functions for '${same[0].name.joinToString(" ")}': " +
                same.joinToString { it.handler.name })
        }
        val all = commands.map { it.guards } + textCommands.map { it.guards } +
            (buttons.values + selects.values + modals.values).map { it.guards }
        all.flatMap { it.custom }.forEach { resolveCheck(it) }
        errorHandlers.groupBy { it.type }.values.firstOrNull { it.size > 1 }?.let { same ->
            throw KiwiException("Two @ExceptionHandler functions for ${same[0].type.simpleName}: " +
                same.joinToString { it.name })
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun resolveCheck(annotation: Annotation) {
        val type = annotation.annotationClass
        if (type in checks) return
        val check = type.findAnnotation<Guard>()!!.check
        checks[type] = application.container.find(check) as GuardCheck<Annotation>?
            ?: throw KiwiException("${check.simpleName}, which decides @${type.simpleName}, must be a @Component")
    }

    private fun helpCommand() = CommandDefinition(
        "help", "List the commands", 1, emptyList(), Guards(ephemeral = true),
    ) { context ->
        val lines = commands.filter { it.type == 1 && it.name != "help" }.sortedBy { it.name }
            .map { "**/${it.name}** ${it.description}" }
        val pages = lines.chunked(15).ifEmpty { listOf(listOf("No commands yet.")) }
        context.paginate(pages.map { embed { title = "Commands"; description = it.joinToString("\n"); color = Colors.KIWI } })
    }

    private fun presenceJson(activity: String?, type: ActivityType, status: Status) = buildJsonObject {
        put("since", JsonNull)
        put("afk", false)
        put("status", status.value)
        putJsonArray("activities") {
            if (activity != null) addJsonObject {
                put("type", type.code)
                if (type == ActivityType.CUSTOM) {
                    put("name", "Custom Status")
                    put("state", activity)
                } else {
                    put("name", activity)
                }
            }
        }
    }

    private fun subscription(handler: Handler): Subscription {
        val parameter = handler.parameters.singleOrNull()
        val type = parameter?.type?.classifier as? KClass<*>
        if (parameter == null || type == null || !type.isSubclassOf(DiscordEvent::class)) {
            throw KiwiException("${handler.name}: @Subscribe needs one DiscordEvent parameter")
        }
        return Subscription(type, handler.name) { handler.call(mapOf(parameter to it)) }
    }

    private suspend fun registerCommands() {
        // Discord replaces the whole list, so an empty one would delete commands registered elsewhere.
        if (commands.isEmpty()) return
        val guild = config.devGuild
        val path = if (guild == null) "/applications/$applicationId/commands"
        else "/applications/$applicationId/guilds/$guild/commands"
        try {
            rest.request("PUT", path, JsonArray(registrationPayload(commands, global = guild == null)))
        } catch (e: DiscordHttpException) {
            if (guild == null || e.status != 403) throw e
            throw KiwiException("Cannot register commands in server $guild. Invite the bot with the link above, then start it again", e)
        }
        log.info("Registered ${commands.size} command(s)" + if (guild == null) " globally" else " to guild $guild")
    }

    private suspend fun connect() {
        val gatewayUrl = config.gatewayUrl
        val info = if (gatewayUrl != null && config.shards > 0) null
        else rest.request("GET", "/gateway/bot") as JsonObject
        val url = gatewayUrl ?: info!!.string("url")
        val shards = if (config.shards > 0) config.shards else info?.int("shards") ?: 1
        // Shards in the same bucket may identify together, one bucket every five seconds.
        val concurrency = info?.obj("session_start_limit")?.int("max_concurrency") ?: 1
        val intents = config.intents.fold(0) { all, intent -> all or intent.bit }
        for (shard in 0 until shards) {
            val identity = Identity(token, intents, shard, shards)
            val presence = if (config.activity == null && config.status == Status.ONLINE) null
            else presenceJson(config.activity, config.activityType, config.status)
            val gateway = Gateway(url, identity, presence, ::receive, config.compress)
            gateways += gateway
            connections += application.scope.launch {
                try {
                    gateway.run()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    log.error("Gateway stopped: ${e.message}")
                    if (gateway.ready.isCompleted && workerNumber == 0) application.scope.launch { application.stopSuspending() }
                }
            }
            withTimeout(60_000) { gateway.ready.await() }
            if (shard < shards - 1 && (shard + 1) % concurrency == 0) delay(5000)
        }
    }

    private fun receive(name: String, data: JsonObject) {
        // Tracked here, in gateway order: a GUILD_CREATE handled before READY would look like a new server.
        val state = track(name, data)
        work.launch {
            try {
                if (name == "INTERACTION_CREATE") handleInteraction(data) else deliver(name, data, state)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.error("Failed to handle $name", e)
            }
        }
    }

    /** Feeds a gateway dispatch to subscribers and returns when they have finished. */
    suspend fun publish(name: String, data: JsonObject) = deliver(name, data, track(name, data))

    private class Tracked(val join: GuildJoin?, val previous: Any?)

    private fun track(name: String, data: JsonObject): Tracked {
        // A broken cache update must not stop the event from reaching subscribers.
        val previous = runCatching { cache.apply(name, data) }
            .onFailure { log.error("Could not cache $name", it) }
            .getOrNull()
        if (name == "GUILD_MEMBERS_CHUNK" && data.int("chunk_index") == (data.int("chunk_count") ?: 1) - 1) {
            memberRequests[data.string("nonce")]?.complete(Unit)
        }
        return Tracked(trackGuilds(name, data), previous)
    }

    private suspend fun deliver(name: String, data: JsonObject, state: Tracked) {
        if (name == "MESSAGE_CREATE" && textCommands.isNotEmpty()) {
            coroutineScope {
                launch { textMessage(data) }
                deliverEvents(name, data, state)
            }
        } else deliverEvents(name, data, state)
    }

    private suspend fun deliverEvents(name: String, data: JsonObject, state: Tracked) {
        publish(RawEvent(name, data))
        state.join?.let { publish(it) }
        parseEvent(name, data, state.previous)?.let { event ->
            if (event is MessageCreate && event.message.guildId == null && event.message.author?.bot == false) {
                client.directReplies.offerAll(event.message)
            }
            publish(event)
        }
    }

    // READY lists the servers the bot is already in, so any other GUILD_CREATE is a new one.
    private fun trackGuilds(name: String, data: JsonObject): GuildJoin? {
        when (name) {
            "READY" -> guilds.addAll(data.objects("guilds").map { it.string("id") })
            "GUILD_CREATE" -> if (guilds.add(data.string("id"))) return GuildJoin(data.string("id"), data.string("name"))
            "GUILD_DELETE" -> if (!data.flag("unavailable")) guilds.remove(data.string("id"))
        }
        return null
    }

    /** Updates [cache] from a gateway event without telling subscribers. The test module uses it. */
    fun seedCache(name: String, data: JsonObject) {
        cache.apply(name, data)
    }

    private suspend fun textMessage(data: JsonObject) {
        val message = parseMessage(data)
        val author = message.author ?: return
        if (author.bot || !message.content.startsWith(config.prefix)) return
        val body = message.content.removePrefix(config.prefix)
        if (body.isEmpty() || body.first().isWhitespace()) return
        val split = body.split(Regex("\\s+"))
        val definition = textCommands.firstOrNull { it.matches(split) } ?: return
        val guildId = message.guildId
        // Messages carry no permissions, so they are worked out from the cached roles and channel.
        val member = data.obj("member")?.let { json ->
            val parsed = parseMember(json, data.obj("author"))
            val granted = guildId?.let { cache.permissions(it, parsed, message.channelId) }
            parsed.copy(permissions = granted.orEmpty().fold(0L) { all, p -> all or p.bit })
        }
        val context = TextContext(message, member, client, application.translations)
        try {
            refusal(context, "text:${definition.handler.name}", definition.guards)?.let {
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
            recover(context, e)
        }
    }

    suspend fun publish(event: DiscordEvent): Unit = coroutineScope {
        eventWaiters.offerAll(event)
        subscriptions.filter { it.type.isInstance(event) }.forEach { subscription ->
            launch {
                try {
                    subscription.block(event)
                } catch (e: Exception) {
                    currentCoroutineContext().ensureActive()
                    log.error("${subscription.name} failed", e)
                }
            }
        }
    }

    /** Handles one INTERACTION_CREATE payload and returns when the handler has finished. */
    suspend fun handleInteraction(json: JsonObject) {
        val interaction = Interaction(json, clicks)
        when (json.int("type")) {
            2 -> command(interaction)
            3 -> component(interaction)
            4 -> autocomplete(interaction)
            5 -> modalSubmit(interaction)
        }
    }

    private fun responder(interaction: Interaction, ephemeral: Boolean) = Responder(
        rest, applicationId, interaction.json.string("id"), interaction.json.string("token"), ephemeral,
    )

    private fun leafOptions(data: JsonObject): Pair<String, List<JsonObject>> {
        var name = data.string("name")
        var options = data.objects("options")
        while (options.singleOrNull()?.int("type") in listOf(1, 2)) {
            name += " " + options.single().string("name")
            options = options.single().objects("options")
        }
        return name to options
    }

    private suspend fun command(interaction: Interaction) {
        val type = interaction.data.int("type") ?: 1
        val (name, options) = leafOptions(interaction.data)
        val definition = commands.firstOrNull { it.type == type && it.name == name }
        val responder = responder(interaction, definition?.guards?.ephemeral == true)
        if (definition == null) return responder.fail(unknown(interaction))
        val context = CommandContext(
            interaction, responder, client, name, options.associateBy { it.string("name") },
        )
        execute(context, "command:$type:$name", definition.guards, component = false) { definition.execute(context) }
    }

    private suspend fun component(interaction: Interaction) {
        val id = interaction.data.string("custom_id")
        val waiting = responder(interaction, false)
        if (clicks.offer(ComponentContext(interaction, waiting, client, emptyMap()))) {
            if (withTimeoutOrNull(config.autoDeferAfter) { waiting.answered.await() } == null) {
                waiting.autoDefer(update = true)
            }
            return
        }
        val routes = if (interaction.data.int("component_type") == 2) buttons else selects
        val found = routes.find(id)
        val responder = responder(interaction, found?.first?.guards?.ephemeral == true)
        if (found == null) {
            // Buttons made by confirm and paginate belong to whoever ran the command.
            val owner = interaction.invokerId
            val foreign = id.startsWith("kiwi:") && owner != null && owner != interaction.user.id
            return responder.fail(if (foreign) notInvoker(interaction) else unknown(interaction))
        }
        val (handler, path) = found
        val context = ComponentContext(interaction, responder, client, path)
        execute(context, "component:${System.identityHashCode(handler)}", handler.guards, component = true) {
            handler.execute(context)
        }
    }

    private suspend fun modalSubmit(interaction: Interaction) {
        val found = modals.find(interaction.data.string("custom_id"))
        val responder = responder(interaction, found?.first?.guards?.ephemeral == true)
        if (found == null) return responder.fail(unknown(interaction))
        val (handler, path) = found
        val answers = interaction.data.objects("components")
            .flatMap { row -> row.obj("component")?.let { listOf(it) } ?: row.objects("components") }
            .filter { "custom_id" in it }
            .associate { field ->
                val values = if ("values" in field) field.strings("values") else listOfNotNull(field.stringOrNull("value"))
                field.string("custom_id") to values
            }
        val context = ModalContext(interaction, responder, client, path, answers)
        execute(context, "modal:${System.identityHashCode(handler)}", handler.guards, component = false) {
            handler.execute(context)
        }
    }

    private suspend fun autocomplete(interaction: Interaction) {
        val (name, options) = leafOptions(interaction.data)
        val focused = options.firstOrNull { it.flag("focused") } ?: return
        val block = completers[name to focused.string("name")] ?: return
        val context = AutocompleteContext(
            interaction.user, interaction.json.stringOrNull("guild_id"), focused.string("value"),
            options.associate { it.string("name") to it.string("value") },
            interaction.locale, application.translations,
        )
        val choices = block(context).take(25)
        responder(interaction, false).choices(buildJsonObject {
            putJsonArray("choices") {
                choices.forEach {
                    addJsonObject {
                        put("name", it.name.take(100))
                        put("value", it.value.take(100))
                    }
                }
            }
        })
    }

    private val Interaction.locale: String? get() = json.stringOrNull("locale")

    // A lang file wins over BotMessages, so each user can get their own language.
    private fun text(interaction: Interaction?, key: String, vararg values: Pair<String, Any?>): String? =
        application.translations.find("kiwi.$key", interaction?.locale, *values)

    private fun unknown(interaction: Interaction) = text(interaction, "unknown") ?: config.messages.unknown

    private fun notInvoker(interaction: Interaction) = text(interaction, "notInvoker") ?: config.messages.notInvoker

    private suspend fun refusal(context: CallContext, key: String, guards: Guards): String? {
        val interaction = (context as? InteractionContext)?.interaction
        val guildId = context.guildId
        val needsServer = guards.guildOnly || guards.permissions.isNotEmpty() || guards.roles.isNotEmpty()
        if (needsServer && guildId == null) return text(interaction, "guildOnly") ?: config.messages.guildOnly

        val member = context.member
        val forbidden = guards.permissions.any { member?.has(it) != true } ||
            guards.roles.isNotEmpty() && !hasRole(guildId!!, member, guards.roles)
        if (forbidden) return text(interaction, "missingPermission") ?: config.messages.missingPermission

        if (guards.ownerOnly && context.user.id !in config.owners) {
            return text(interaction, "notOwner") ?: config.messages.notOwner
        }
        if (guards.botPermissions.isNotEmpty()) {
            val granted = if (interaction != null) {
                interaction.json.stringOrNull("app_permissions")?.toLongOrNull() ?: 0
            } else {
                // Unknown for a message until the bot's own member is cached, so Discord gets to decide.
                val self = cache.self?.id
                val known = if (self == null || guildId == null) null
                else cache.permissions(guildId, self, context.channelId)
                known?.fold(0L) { all, p -> all or p.bit } ?: Permission.ADMINISTRATOR.bit
            }
            val missing = guards.botPermissions.filter {
                granted and Permission.ADMINISTRATOR.bit == 0L && granted and it.bit == 0L
            }
            if (missing.isNotEmpty()) {
                val names = missing.joinToString { it.name }
                return text(interaction, "missingBotPermission", "permissions" to names)
                    ?: config.messages.missingBotPermission(names)
            }
        }
        if (guards.invokerOnly && interaction != null && interaction.invokerId != context.user.id) {
            return notInvoker(interaction)
        }
        for (annotation in guards.custom) {
            checks.getValue(annotation.annotationClass).refuse(context, annotation)?.let { return it }
        }

        // Last, so that someone who is turned away doesn't use up their cooldown.
        val cooldown = guards.cooldown ?: return null
        val now = System.nanoTime()
        var left = 0L
        cooldowns.compute("$key:${context.user.id}") { _, until ->
            if (until != null && until > now) {
                left = until - now
                until
            } else now + cooldown.inWholeNanoseconds
        }
        if (cooldowns.size > 10_000) cooldowns.values.removeIf { it <= now }
        if (left <= 0) return null
        val wait = (left + 999_999_999) / 1_000_000_000
        return text(interaction, "cooldown", "seconds" to wait) ?: config.messages.cooldown(wait)
    }

    private fun hasRole(guildId: String, member: Member?, wanted: Set<String>): Boolean {
        if (member == null) return false
        if (member.permissions and Permission.ADMINISTRATOR.bit != 0L) return true
        return member.roleIds.any { id ->
            id in wanted || cache.role(guildId, id)?.name?.let { name -> wanted.any { it.equals(name, true) } } == true
        }
    }

    private suspend fun execute(
        context: InteractionContext,
        key: String,
        guards: Guards,
        component: Boolean,
        handler: suspend () -> Any?,
    ) {
        val responder = context.responder
        try {
            coroutineScope {
                val timer = launch {
                    delay(config.autoDeferAfter)
                    try {
                        responder.autoDefer(update = component)
                    } catch (e: Exception) {
                        log.warn("Automatic defer failed: ${e.message}")
                    }
                }
                // A check of your own may take a while, so it runs with the timer already going.
                val refused = refusal(context, key, guards)
                if (refused != null) {
                    timer.cancel()
                    timer.join()
                    responder.fail(refused)
                    return@coroutineScope
                }
                val chain = interceptors.foldRight(handler) { interceptor, next -> { interceptor(context, next) } }
                val result = chain()
                timer.cancel()
                timer.join()
                toMessage(result)?.let { responder.reply(it) }
                responder.finish(component)
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            recover(context, e)
        }
    }

    private fun toMessage(result: Any?): OutgoingMessage? = when (result) {
        is String -> message { content = result }
        is OutgoingMessage -> result
        is Embed -> message { embed(result) }
        else -> null
    }

    private suspend fun recover(context: CallContext, error: Exception) {
        val handler = errorHandlers.filter { it.accepts(context, error) }.minByOrNull { distance(error, it.type) }
        // An error someone wrote a handler for is expected, so it gets no stack trace.
        if (handler == null) log.error("Handler failed", error)
        else log.warn("${handler.name} handles ${error::class.simpleName}: ${error.message}")

        val interaction = (context as? InteractionContext)?.interaction
        val fallback = text(interaction, "error") ?: config.messages.error
        // How an answer reaches the caller, and how many have so far.
        val send: suspend (OutgoingMessage) -> Unit
        var delivered = { 0 }
        if (context is InteractionContext) {
            send = { context.responder.fail(it) }
            delivered = { context.responder.delivered }
        } else {
            send = { (context as TextContext).reply(it) }
        }
        try {
            if (context is InteractionContext) errorListener?.invoke(context, error)
            if (handler == null) return send(message { content = fallback })
            val before = delivered()
            val answer = toMessage(handler.handle(context, error))
            when {
                answer != null -> send(answer)
                context is InteractionContext && delivered() == before -> send(message { content = fallback })
            }
        } catch (again: Exception) {
            currentCoroutineContext().ensureActive()
            log.error("Could not report the failure", again)
            if (handler != null) runCatching { send(message { content = fallback }) }
        }
    }

    // Steps up the class hierarchy from the error to the handled type.
    private fun distance(error: Throwable, type: KClass<*>): Int {
        var current: Class<*> = error.javaClass
        var steps = 0
        while (current != type.java) {
            current = current.superclass ?: return Int.MAX_VALUE
            steps++
        }
        return steps
    }
}
