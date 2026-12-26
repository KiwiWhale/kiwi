package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.Handler
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.Log
import io.github.kiwiwhale.kiwi.PluginInstance
import io.github.kiwiwhale.kiwi.discord.gateway.Gateway
import io.github.kiwiwhale.kiwi.discord.gateway.Identity
import io.github.kiwiwhale.kiwi.discord.http.HttpTransport
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import kotlinx.coroutines.CancellationException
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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass
import kotlin.reflect.full.isSubclassOf

typealias Interceptor = suspend (InteractionContext, proceed: suspend () -> Any?) -> Any?

class DiscordBot internal constructor(
    private val application: Application,
    private val config: DiscordConfig,
    private val token: String,
    transport: HttpTransport,
    private val connectGateway: Boolean,
) : PluginInstance {
    private class Subscription(val type: KClass<*>, val name: String, val block: suspend (DiscordEvent) -> Unit)

    private val log = Log("kiwi.discord")
    private val rest = RestClient(transport)
    val client = DiscordClient(rest)

    private val commands = ArrayList<CommandDefinition>()
    private val buttons = Routes<Interactive<ComponentContext>>("Button")
    private val selects = Routes<Interactive<ComponentContext>>("Select menu")
    private val modals = Routes<Interactive<ModalContext>>("Modal")
    private val completers = HashMap<Pair<String, String>, suspend (AutocompleteContext) -> List<Choice>>()
    private val subscriptions = ArrayList<Subscription>()
    private val interceptors = ArrayList<Interceptor>()
    private var errorListener: (suspend (InteractionContext, Throwable) -> Unit)? = null
    private val cooldowns = ConcurrentHashMap<String, Long>()

    private val jobs = SupervisorJob(application.scope.coroutineContext[Job])
    private val work = CoroutineScope(application.scope.coroutineContext + jobs)
    private val connections = ArrayList<Job>()

    @Volatile
    private var applicationId = ""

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
        subscriptions.forEach { config.intents.addAll(intentsFor(it.type)) }
        applicationId = (rest.request("GET", "/applications/@me") as? JsonObject)?.stringOrNull("id")
            ?: throw KiwiException("Could not read the application id")
        if (config.registerCommands) registerCommands()
        if (connectGateway) connect()
    }

    override suspend fun stop() {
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
        rest.request("PUT", path, JsonArray(registrationPayload(commands, global = guild == null)))
        log.info("Registered ${commands.size} command(s)" + if (guild == null) " globally" else " to guild $guild")
    }

    private suspend fun connect() {
        val url = config.gatewayUrl
            ?: (rest.request("GET", "/gateway/bot") as JsonObject).string("url")
        val intents = config.intents.fold(0) { all, intent -> all or intent.bit }
        for (shard in 0 until config.shards) {
            val identity = Identity(token, intents, shard, config.shards, config.activity)
            val gateway = Gateway(url, identity, ::receive)
            connections += application.scope.launch {
                try {
                    gateway.run()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    log.error("Gateway stopped: ${e.message}")
                    if (gateway.ready.isCompleted) application.scope.launch { application.stopSuspending() }
                }
            }
            withTimeout(60_000) { gateway.ready.await() }
            if (shard < config.shards - 1) delay(5000)
        }
    }

    private fun receive(name: String, data: JsonObject) {
        work.launch {
            try {
                if (name == "INTERACTION_CREATE") handleInteraction(data) else publish(name, data)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.error("Failed to handle $name", e)
            }
        }
    }

    /** Feeds a gateway dispatch to subscribers and returns when they have finished. */
    suspend fun publish(name: String, data: JsonObject) {
        publish(RawEvent(name, data))
        parseEvent(name, data)?.let { publish(it) }
    }

    suspend fun publish(event: DiscordEvent): Unit = coroutineScope {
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
        val interaction = Interaction(json)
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
        if (definition == null) return responder.fail(config.messages.unknown)
        val context = CommandContext(
            interaction, responder, client, name, options.associateBy { it.string("name") },
        )
        execute(context, "command:$type:$name", definition.guards, component = false) { definition.execute(context) }
    }

    private suspend fun component(interaction: Interaction) {
        val id = interaction.data.string("custom_id")
        val routes = if (interaction.data.int("component_type") == 2) buttons else selects
        val found = routes.find(id)
        val responder = responder(interaction, found?.first?.guards?.ephemeral == true)
        if (found == null) return responder.fail(config.messages.unknown)
        val (handler, path) = found
        val context = ComponentContext(interaction, responder, client, path)
        execute(context, "component:${System.identityHashCode(handler)}", handler.guards, component = true) {
            handler.execute(context)
        }
    }

    private suspend fun modalSubmit(interaction: Interaction) {
        val found = modals.find(interaction.data.string("custom_id"))
        val responder = responder(interaction, found?.first?.guards?.ephemeral == true)
        if (found == null) return responder.fail(config.messages.unknown)
        val (handler, path) = found
        val fields = interaction.data.objects("components")
            .flatMap { row -> row.obj("component")?.let { listOf(it) } ?: row.objects("components") }
            .associate { it.string("custom_id") to it.string("value") }
        val context = ModalContext(interaction, responder, client, path, fields)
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

    private fun refusal(context: InteractionContext, key: String, guards: Guards): String? {
        if ((guards.guildOnly || guards.permissions.isNotEmpty()) && context.guildId == null) {
            return config.messages.guildOnly
        }
        val member = context.member
        if (guards.permissions.any { member?.has(it) != true }) return config.messages.missingPermission

        if (guards.invokerOnly && invoker(context) != context.user.id) return config.messages.notInvoker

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
        return if (left > 0) config.messages.cooldown((left + 999_999_999) / 1_000_000_000) else null
    }

    // Discord fills this in on the server, unlike anything a custom_id could carry.
    private fun invoker(context: InteractionContext): String? =
        context.interaction.json.obj("message")?.obj("interaction_metadata")?.obj("user")?.stringOrNull("id")

    private suspend fun execute(
        context: InteractionContext,
        key: String,
        guards: Guards,
        component: Boolean,
        handler: suspend () -> Any?,
    ) {
        val responder = context.responder
        refusal(context, key, guards)?.let { return responder.fail(it) }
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
                val chain = interceptors.foldRight(handler) { interceptor, next -> { interceptor(context, next) } }
                val result = chain()
                timer.cancel()
                timer.join()
                when (result) {
                    is String -> responder.reply(message { content = result })
                    is OutgoingMessage -> responder.reply(result)
                    is Embed -> responder.reply(message { embed(result) })
                }
                responder.finish(component)
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            log.error("Interaction handler failed", e)
            try {
                errorListener?.invoke(context, e)
                responder.fail(config.messages.error)
            } catch (again: Exception) {
                log.error("Could not report the failure", again)
            }
        }
    }
}
