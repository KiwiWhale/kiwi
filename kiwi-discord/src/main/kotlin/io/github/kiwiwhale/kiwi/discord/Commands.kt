package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.time.Duration

internal enum class OptionType(val code: Int) {
    STRING(3), INTEGER(4), BOOLEAN(5), USER(6), CHANNEL(7), ROLE(8), MENTIONABLE(9), NUMBER(10), ATTACHMENT(11),
}

internal enum class ValueKind(val type: OptionType) {
    STRING(OptionType.STRING), INT(OptionType.INTEGER), LONG(OptionType.INTEGER), NUMBER(OptionType.NUMBER),
    BOOLEAN(OptionType.BOOLEAN), USER(OptionType.USER), MEMBER(OptionType.USER), ROLE(OptionType.ROLE),
    CHANNEL(OptionType.CHANNEL), ATTACHMENT(OptionType.ATTACHMENT), MENTIONABLE(OptionType.MENTIONABLE),
}

/** A declared option. In the DSL it is also the key for reading the value. */
class CommandOption<T> internal constructor(
    val name: String,
    internal val description: String,
    internal val kind: ValueKind,
    internal val required: Boolean,
) {
    internal var choices: List<Choice> = emptyList()
    internal var localized: List<Localization> = emptyList()
    internal var channelTypes: List<ChannelType> = emptyList()
    internal var completer: (suspend (AutocompleteContext) -> List<Choice>)? = null

    internal var min: Long? = null
    internal var max: Long? = null

    internal fun <R> withRequired(required: Boolean) = CommandOption<R>(name, description, kind, required).also {
        it.min = min
        it.max = max
        it.choices = choices
        it.localized = localized
        it.channelTypes = channelTypes
        it.completer = completer
    }
}

internal class Localization(val locale: String, val name: String, val description: String)

internal class Guards(
    val permissions: Set<Permission> = emptySet(),
    val guildOnly: Boolean = false,
    val ephemeral: Boolean = false,
    val cooldown: Duration? = null,
    val invokerOnly: Boolean = false,
    val botPermissions: Set<Permission> = emptySet(),
    val ownerOnly: Boolean = false,
    val roles: Set<String> = emptySet(),
    /** Annotations marked with `@Guard`. */
    val custom: List<Annotation> = emptyList(),
    val confirm: Confirm? = null,
)

internal class CommandDefinition(
    val name: String,
    val description: String,
    val type: Int,
    val options: List<CommandOption<*>>,
    val guards: Guards,
    val localized: List<Localization> = emptyList(),
    val userInstall: Boolean = false,
    val execute: suspend (CommandContext) -> Any?,
)

private val namePattern = Regex("[-_\\p{L}\\p{N}\\p{IsDevanagari}\\p{IsThai}]{1,32}")

private fun validateName(name: String, what: String) {
    if (!namePattern.matches(name) || name != name.lowercase()) {
        throw KiwiException("$what '$name' must be 1-32 lowercase letters, digits, '-' or '_'")
    }
}

internal fun validateCommands(commands: List<CommandDefinition>) {
    commands.groupBy { it.type to it.name }.values.firstOrNull { it.size > 1 }?.let {
        throw KiwiException("Command '${it.first().name}' is declared more than once")
    }
    val slash = commands.filter { it.type == 1 }
    for (command in commands.filter { it.type != 1 }) {
        if (command.name.length !in 1..32) throw KiwiException("Command name '${command.name}' must be 1-32 characters")
    }
    for (command in slash) {
        val parts = command.name.split(' ')
        if (parts.size > 3) throw KiwiException("'${command.name}' has more than three levels")
        parts.forEach { validateName(it, "Command name") }
        command.localized.filter { it.name.isNotEmpty() }.forEach { validateName(it.name, "Localized command name") }
        command.options.flatMap { it.localized }.filter { it.name.isNotEmpty() }
            .forEach { validateName(it.name, "Localized option name") }
        if (command.description.length !in 1..100) {
            throw KiwiException("The description of '${command.name}' must be 1-100 characters")
        }
        if (command.options.size > 25) throw KiwiException("'${command.name}' has more than 25 options")
        command.options.forEach { validateName(it.name, "Option name") }
        command.options.forEach {
            val numeric = it.kind in setOf(ValueKind.INT, ValueKind.LONG, ValueKind.NUMBER)
            if ((it.min != null || it.max != null) && !numeric && it.kind != ValueKind.STRING) {
                throw KiwiException("'${it.name}' of '${command.name}' cannot have limits")
            }
            if ((it.min ?: Long.MIN_VALUE) > (it.max ?: Long.MAX_VALUE)) {
                throw KiwiException("'${it.name}' of '${command.name}' has min above max")
            }
            if (it.choices.size > 25) throw KiwiException("'${it.name}' of '${command.name}' has more than 25 choices")
        }
        if (command.options.map { it.name }.toSet().size != command.options.size) {
            throw KiwiException("'${command.name}' has duplicate option names")
        }
        if (slash.any { it.name.startsWith("${command.name} ") }) {
            throw KiwiException("'${command.name}' cannot be both a command and a group")
        }
    }
}

private fun JsonObjectBuilder.localizations(localized: List<Localization>, description: Boolean = true) {
    val names = localized.filter { it.name.isNotEmpty() }
    if (names.isNotEmpty()) putJsonObject("name_localizations") { names.forEach { put(it.locale, it.name) } }
    val descriptions = localized.filter { description && it.description.isNotEmpty() }
    if (descriptions.isNotEmpty()) putJsonObject("description_localizations") {
        descriptions.forEach { put(it.locale, it.description) }
    }
}

private fun optionJson(option: CommandOption<*>) = buildJsonObject {
    put("type", option.kind.type.code)
    put("name", option.name)
    put("description", option.description.ifBlank { option.name }.take(100))
    put("required", option.required)
    localizations(option.localized)
    if (option.channelTypes.isNotEmpty()) putJsonArray("channel_types") {
        option.channelTypes.forEach { add(JsonPrimitive(it.code)) }
    }
    if (option.kind == ValueKind.STRING) {
        option.min?.let { put("min_length", it) }
        option.max?.let { put("max_length", it) }
    } else if (option.kind == ValueKind.INT) {
        put("min_value", option.min ?: Int.MIN_VALUE.toLong())
        put("max_value", option.max ?: Int.MAX_VALUE.toLong())
    } else {
        option.min?.let { put("min_value", it) }
        option.max?.let { put("max_value", it) }
    }
    if (option.completer != null) put("autocomplete", true)
    else if (option.choices.isNotEmpty()) putJsonArray("choices") {
        option.choices.forEach {
            addJsonObject {
                put("name", it.name)
                put("value", it.value)
            }
        }
    }
}

private fun options(command: CommandDefinition): List<JsonObject> =
    command.options.sortedByDescending { it.required }.map(::optionJson)

internal fun registrationPayload(commands: List<CommandDefinition>, global: Boolean): List<JsonObject> =
    commands.groupBy { it.type to (if (it.type == 1) it.name.substringBefore(' ') else it.name) }
        .map { (key, group) ->
            val (type, name) = key
            val leaf = group.singleOrNull { it.name == name }
            buildJsonObject {
                put("type", type)
                put("name", name)
                localizations(leaf?.localized.orEmpty(), description = type == 1)
                if (type == 1) {
                    put("description", leaf?.description ?: "$name commands")
                    putJsonArray("options") {
                        if (leaf != null) options(leaf).forEach { add(it) }
                        else group.groupBy { it.name.split(' ')[1] }.forEach { (second, children) ->
                            add(subcommand(second, children))
                        }
                    }
                }
                val permissions = group.map { it.guards.permissions }.distinct().singleOrNull().orEmpty()
                if (permissions.isNotEmpty()) {
                    put("default_member_permissions", permissions.fold(0L) { all, p -> all or p.bit }.toString())
                }
                if (global) {
                    val guildOnly = group.all { it.guards.guildOnly || it.guards.permissions.isNotEmpty() }
                    putJsonArray("contexts") {
                        (if (guildOnly) listOf(0) else listOf(0, 1, 2)).forEach { add(JsonPrimitive(it)) }
                    }
                    if (group.any { it.userInstall }) putJsonArray("integration_types") {
                        add(JsonPrimitive(0))
                        add(JsonPrimitive(1))
                    }
                }
            }
        }

private fun subcommand(name: String, children: List<CommandDefinition>): JsonObject = buildJsonObject {
    val direct = children.singleOrNull { it.name.split(' ').size == 2 }
    put("type", if (direct != null) 1 else 2)
    put("name", name)
    put("description", direct?.description ?: "$name commands")
    localizations(direct?.localized.orEmpty())
    putJsonArray("options") {
        if (direct != null) options(direct).forEach { add(it) }
        else children.forEach { child ->
            addJsonObject {
                put("type", 1)
                put("name", child.name.split(' ')[2])
                put("description", child.description)
                localizations(child.localized)
                putJsonArray("options") { options(child).forEach { add(it) } }
            }
        }
    }
}
