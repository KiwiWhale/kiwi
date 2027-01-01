package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.discord.context.toMessages
import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.time.KiwiTime
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.command.Guards
import io.github.kiwiwhale.kiwi.discord.command.InvalidOption
import io.github.kiwiwhale.kiwi.discord.context.*
import io.github.kiwiwhale.kiwi.discord.guard.Gatekeeper
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import io.github.kiwiwhale.kiwi.discord.interaction.DATA_PREFIX
import io.github.kiwiwhale.kiwi.discord.interaction.Waiters
import io.github.kiwiwhale.kiwi.discord.internal.*
import io.github.kiwiwhale.kiwi.log.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.*
import kotlin.time.Duration
import kotlin.time.TimeSource

/** A button, and an item of an overflow menu. */
private val BUTTONS = setOf(2, 26)

/** Runs [block], cancelling it after [limit]. False when it was cancelled for that. */
internal suspend fun within(time: KiwiTime, limit: Duration?, block: suspend () -> Unit): Boolean {
    if (limit == null) {
        block()
        return true
    }
    return time.within(limit, block)
}

/** Routes an interaction to its command, component, modal or autocomplete handler. */
internal class InteractionDispatcher(
    private val application: Application,
    private val config: DiscordConfig,
    private val client: DiscordClient,
    private val rest: RestClient,
    private val registry: HandlerRegistry,
    private val gatekeeper: Gatekeeper,
    private val replies: Replies,
    private val recovery: Recovery,
    private val log: Log,
) {
    val interceptors = ArrayList<Interceptor>()
    val clicks = Waiters<ComponentContext> { application.time }
    val submits = Waiters<ModalContext> { application.time }

    /** Set once Discord has said who the bot is. */
    var applicationId = ""

    /** Handles one INTERACTION_CREATE payload and returns when the handler has finished. */
    suspend fun dispatch(json: JsonObject) {
        val interaction = Interaction(json, clicks, submits)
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
        val [name, options] = leafOptions(interaction.data)
        val definition = registry.commands.firstOrNull { it.type == type && it.name == name }
        val responder = responder(interaction, definition?.guards?.ephemeral == true)
        if (definition == null) return responder.fail(replies.unknown(interaction))
        val context = CommandContext(
            interaction, responder, client, name, options.associateBy { it.string("name") },
        )
        execute(context, "command:$type:$name", "command" to name, definition.guards, component = false) { definition.execute(context) }
    }

    private fun answers(interaction: Interaction): Map<String, List<String>> = interaction.data.objects("components")
        .flatMap { row -> row.obj("component")?.let { listOf(it) } ?: row.objects("components") }
        .filter { "custom_id" in it }
        .associate { field ->
            val values = if ("values" in field) field.strings("values") else listOfNotNull(field.stringOrNull("value"))
            field.string("custom_id") to values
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
        val routes = if (interaction.data.int("component_type") in BUTTONS) registry.buttons else registry.selects
        val found = routes.find(id)
        val responder = responder(interaction, found?.first?.guards?.ephemeral == true)
        if (found == null) {
            // Buttons made by confirm and paginate belong to whoever ran the command.
            val owner = interaction.invokerId
            val foreign = id.startsWith("kiwi:") && owner != null && owner != interaction.user.id
            return responder.fail(if (foreign) replies.notInvoker(interaction) else replies.unknown(interaction))
        }
        val [handler, path] = found
        val context = ComponentContext(interaction, responder, client, path)
        execute(context, "component:${System.identityHashCode(handler)}", "component" to id.removePrefix(DATA_PREFIX).substringBefore(':'), handler.guards, component = true) {
            handler.execute(context)
        }
    }

    private suspend fun modalSubmit(interaction: Interaction) {
        val waiting = responder(interaction, false)
        if (submits.offer(ModalContext(interaction, waiting, client, emptyMap(), answers(interaction)))) {
            if (withTimeoutOrNull(config.autoDeferAfter) { waiting.answered.await() } == null) {
                waiting.autoDefer(update = false)
            }
            return
        }
        val found = registry.modals.find(interaction.data.string("custom_id"))
        val responder = responder(interaction, found?.first?.guards?.ephemeral == true)
        if (found == null) return responder.fail(replies.unknown(interaction))
        val [handler, path] = found
        val context = ModalContext(interaction, responder, client, path, answers(interaction))
        val prefix = interaction.data.string("custom_id").substringBefore(':')
        execute(context, "modal:${System.identityHashCode(handler)}", "modal" to prefix, handler.guards, component = false) {
            handler.execute(context)
        }
    }

    private suspend fun autocomplete(interaction: Interaction) {
        val [name, options] = leafOptions(interaction.data)
        val focused = options.firstOrNull { it.flag("focused") } ?: return
        val block = registry.completers[name to focused.string("name")] ?: return
        val context = AutocompleteContext(
            interaction.user, interaction.json.stringOrNull("guild_id"), focused.string("value"),
            options.associate { it.string("name") to it.string("value") },
            interaction.json.stringOrNull("locale"), application.translations,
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

    private suspend fun execute(
        context: InteractionContext,
        key: String,
        // The kind and the name it is counted under. Never a whole custom id, which carries values.
        counted: Pair<String, String>,
        guards: Guards,
        component: Boolean,
        handler: suspend () -> Any?,
    ) {
        // A form moves the context on to the modal's responder, so it is read each time.
        val first = context.responder
        val began = TimeSource.Monotonic.markNow()
        var outcome = "ok"
        var unlock: (suspend () -> Unit)? = null
        try {
            coroutineScope {
                val timer = launch {
                    delay(config.autoDeferAfter)
                    try {
                        first.autoDefer(update = component)
                    } catch (e: Exception) {
                        if (e is CancellationException) {
                            ensureActive()
                        }
                        log.warn("Automatic defer failed: ${e.message}")
                    }
                }
                // A check of your own may take a while, so it runs with the timer already going.
                val refused = gatekeeper.refusal(context, key, guards)
                if (refused != null) {
                    outcome = "refused"
                    timer.cancel()
                    timer.join()
                    context.responder.fail(refused)
                    return@coroutineScope
                }
                unlock = gatekeeper.lock(context, key, guards)
                if (unlock == null) {
                    outcome = "refused"
                    timer.cancel()
                    timer.join()
                    context.responder.fail(replies.find(context.interaction, "busy") ?: replies.messages.busy)
                    return@coroutineScope
                }
                val confirm = guards.confirm
                if (confirm != null && context is CommandContext) {
                    timer.cancel()
                    timer.join()
                    val question = confirm.question
                    if (!context.confirm(question, confirm.yes, confirm.no, ephemeral = guards.ephemeral)) {
                        return@coroutineScope
                    }
                }
                val chain = interceptors.foldRight(handler) { interceptor, next -> { interceptor(context, next) } }
                val inTime = within(application.time, guards.timeout) {
                    val result = chain()
                    if (result is Flow<*>) {
                        context.stream(result, config.streamInterval) {
                            timer.cancel()
                            timer.join()
                        }
                        timer.cancel()
                        timer.join()
                    } else {
                        timer.cancel()
                        timer.join()
                        toMessages(result).forEach { context.responder.reply(it) }
                    }
                }
                timer.cancel()
                timer.join()
                if (inTime) context.responder.finish(component)
                else {
                    outcome = "error"
                    context.responder.fail(replies.find(context.interaction, "timeout") ?: replies.messages.timeout)
                }
            }
        } catch (e: InvalidOption) {
            outcome = "refused"
            val locale = context.interaction.json.stringOrNull("locale")
            context.responder.fail(
                application.translations.find("kiwi.invalidField", locale, "field" to e.option)
                    ?: "Check the value of \"${e.option}\" and try again.",
            )
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            outcome = "error"
            recovery.recover(context, e)
        } finally {
            // Also when the bot is stopping, so that the lock isn't left behind.
            withContext(NonCancellable) { unlock?.invoke() }
            val labels = arrayOf("type" to counted.first, "name" to counted.second)
            application.metrics.count("kiwi_interactions_total", *labels, "outcome" to outcome)
            application.metrics.time("kiwi_interaction_seconds", began.elapsedNow(), *labels)
            // Who and what, never what they typed.
            log.debug {
                "${counted.first} ${counted.second} from user ${context.user.id} in ${context.guildId ?: "a DM"}: " +
                    "$outcome, ${began.elapsedNow().inWholeMilliseconds} ms"
            }
        }
    }
}
