package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.time.Duration

internal enum class OptionType(val code: Int) {
    STRING(3), INTEGER(4), BOOLEAN(5), USER(6), CHANNEL(7), ROLE(8), NUMBER(10), ATTACHMENT(11),
}

internal enum class ValueKind(val type: OptionType) {
    STRING(OptionType.STRING), INT(OptionType.INTEGER), LONG(OptionType.INTEGER), NUMBER(OptionType.NUMBER),
    BOOLEAN(OptionType.BOOLEAN), USER(OptionType.USER), MEMBER(OptionType.USER), ROLE(OptionType.ROLE),
    CHANNEL(OptionType.CHANNEL), ATTACHMENT(OptionType.ATTACHMENT),
}

/** A declared option. In the DSL it is also the key for reading the value. */
class CommandOption<T> internal constructor(
    val name: String,
    internal val description: String,
    internal val kind: ValueKind,
    internal val required: Boolean,
) {
    internal var choices: List<Choice> = emptyList()
    internal var completer: (suspend (AutocompleteContext) -> List<Choice>)? = null

    internal fun <R> withRequired(required: Boolean) = CommandOption<R>(name, description, kind, required).also {
        it.choices = choices
        it.completer = completer
    }
}

internal class Guards(
    val permissions: Set<Permission> = emptySet(),
    val guildOnly: Boolean = false,
    val ephemeral: Boolean = false,
    val cooldown: Duration? = null,
    val invokerOnly: Boolean = false,
)

internal class CommandDefinition(
    val name: String,
    val description: String,
    val type: Int,
    val options: List<CommandOption<*>>,
    val guards: Guards,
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
        if (command.description.length !in 1..100) {
            throw KiwiException("The description of '${command.name}' must be 1-100 characters")
        }
        if (command.options.size > 25) throw KiwiException("'${command.name}' has more than 25 options")
        command.options.forEach { validateName(it.name, "Option name") }
        if (command.options.map { it.name }.toSet().size != command.options.size) {
            throw KiwiException("'${command.name}' has duplicate option names")
        }
        if (slash.any { it.name.startsWith("${command.name} ") }) {
            throw KiwiException("'${command.name}' cannot be both a command and a group")
        }
    }
}

private fun optionJson(option: CommandOption<*>) = buildJsonObject {
    put("type", option.kind.type.code)
    put("name", option.name)
    put("description", option.description.ifBlank { option.name }.take(100))
    put("required", option.required)
    if (option.kind == ValueKind.INT) {
        put("min_value", Int.MIN_VALUE)
        put("max_value", Int.MAX_VALUE)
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
                if (global) putJsonArray("contexts") {
                    val guildOnly = group.all { it.guards.guildOnly || it.guards.permissions.isNotEmpty() }
                    (if (guildOnly) listOf(0) else listOf(0, 1, 2)).forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
                }
            }
        }

private fun subcommand(name: String, children: List<CommandDefinition>): JsonObject = buildJsonObject {
    val direct = children.singleOrNull { it.name.split(' ').size == 2 }
    put("type", if (direct != null) 1 else 2)
    put("name", name)
    put("description", direct?.description ?: "$name commands")
    putJsonArray("options") {
        if (direct != null) options(direct).forEach { add(it) }
        else children.forEach { child ->
            addJsonObject {
                put("type", 1)
                put("name", child.name.split(' ')[2])
                put("description", child.description)
                putJsonArray("options") { options(child).forEach { add(it) } }
            }
        }
    }
}
