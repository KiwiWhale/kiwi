package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.discord.annotation.*
import io.github.kiwiwhale.kiwi.discord.command.*
import io.github.kiwiwhale.kiwi.discord.context.AutocompleteContext
import io.github.kiwiwhale.kiwi.discord.context.Choice
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.context.ModalContext
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.event.EventHub
import io.github.kiwiwhale.kiwi.discord.guard.GuardCheck
import io.github.kiwiwhale.kiwi.discord.interaction.Routes
import io.github.kiwiwhale.kiwi.discord.interaction.dataPattern
import io.github.kiwiwhale.kiwi.discord.message.Colors
import io.github.kiwiwhale.kiwi.discord.message.embed
import io.github.kiwiwhale.kiwi.discord.panel.Panels
import io.github.kiwiwhale.kiwi.discord.variable.Variables
import kotlin.reflect.KClass
import kotlin.reflect.full.findAnnotation

/** Every command and component the bot knows, from annotations and from the DSL. */
internal class HandlerRegistry(
    private val application: Application,
    private val events: EventHub,
    private val recovery: Recovery,
    private val panels: Panels,
    private val variables: Variables,
    private val checks: HashMap<KClass<out Annotation>, GuardCheck<Annotation>>,
) {
    val commands = ArrayList<CommandDefinition>()
    val textCommands = ArrayList<TextDefinition>()
    val buttons = Routes<Interactive<ComponentContext>>("Button")
    val selects = Routes<Interactive<ComponentContext>>("Select menu")
    val modals = Routes<Interactive<ModalContext>>("Modal")
    val completers = HashMap<Pair<String, String>, suspend (AutocompleteContext) -> List<Choice>>()

    private val componentGuards: List<Guards>
        get() = (buttons.values + selects.values + modals.values).map { it.guards }

    /** What the slash commands and components ask of the bot itself. */
    val usesSameVoice: Boolean
        get() = (commands.map { it.guards } + textCommands.map { it.guards } + componentGuards).any { it.sameVoice }

    val botPermissions: List<Permission>
        get() = (commands.map { it.guards } + componentGuards).flatMap { it.botPermissions }

    fun register(handlers: List<Handler>) {
        val completions = ArrayList<Handler>()
        for (handler in handlers) {
            when (val annotation = handler.annotation) {
                is Command -> commands += slashCommand(handler, annotation)
                is UserCommand -> commands += menuCommand(handler, annotation.name, 2)
                is MessageCommand -> commands += menuCommand(handler, annotation.name, 3)
                is Button -> addComponent(buttons, handler, annotation.id, select = false)
                is Select -> addComponent(selects, handler, annotation.id, select = true)
                is Modal -> modals.add(annotation.id, modalHandler(handler, annotation.id))
                is Autocomplete -> completions += handler
                is Subscribe -> events.subscribe(handler)
                is Post -> events.subscribePosts(handler, annotation.forum.toList())
                is ExceptionHandler -> recovery.handlers += errorHandler(handler)
                is Panel -> panels.register(handler)
                is Variable, is Options -> variables.register(handler)
                is TextCommand -> textCommands += textCommand(handler, annotation.name)
            }
        }
        for (command in commands) {
            command.options.forEach { option ->
                option.completer?.let { completers[command.name to option.name] = it }
            }
        }
        completions.forEach(::addCompleter)
        validateCommands(commands)
        // The longest name is tried first, so "tag add" wins over "tag".
        textCommands.sortByDescending { it.name.size }
        validate()
    }

    fun addHelp() {
        if (commands.any { it.type == 1 && it.name == "help" }) return
        commands += helpCommand()
        validateCommands(commands)
    }

    private val dataNames = HashMap<String, KClass<*>>()

    private fun addComponent(routes: Routes<Interactive<ComponentContext>>, handler: Handler, id: String, select: Boolean) {
        if (id.isNotEmpty()) return routes.add(id, componentHandler(handler, id, select))
        val type = dataClass(handler, select)
        val typed = typedHandler(handler, select)
        val pattern = dataPattern(type)
        val other = dataNames.put(type.simpleName!!, type)
        if (other != null && other != type) throw KiwiException("Two button data classes are called ${type.simpleName}")
        routes.add(pattern, typed)
    }

    private fun addCompleter(handler: Handler) {
        val target = handler.annotation as Autocomplete
        val option = commands.firstOrNull { it.name == target.command }?.options
            ?.firstOrNull { it.name == target.option }
            ?: throw KiwiException("${handler.name}: no option '${target.option}' on '${target.command}'")
        if (option.kind != ValueKind.STRING) throw KiwiException("${handler.name}: only String options autocomplete")
        val block = completer(handler)
        option.completer = block
        completers[target.command to target.option] = block
    }

    private fun validate() {
        textCommands.groupBy { it.name.joinToString(" ").lowercase() }.values.firstOrNull { it.size > 1 }?.let { same ->
            throw KiwiException("Two @TextCommand functions for '${same[0].name.joinToString(" ")}': " +
                same.joinToString { it.handler.name })
        }
        val elsewhere = textCommands.map { it.guards } + componentGuards
        (commands.map { it.guards } + elsewhere).flatMap { it.custom }.forEach { resolveCheck(it) }
        if (componentGuards.any { it.confirm != null }) throw KiwiException("@Confirm only works on commands")
        recovery.handlers.groupBy { it.type }.values.firstOrNull { it.size > 1 }?.let { same ->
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
}
