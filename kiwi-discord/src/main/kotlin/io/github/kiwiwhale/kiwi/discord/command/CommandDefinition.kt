package io.github.kiwiwhale.kiwi.discord.command

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Confirm
import io.github.kiwiwhale.kiwi.discord.annotation.Localized
import io.github.kiwiwhale.kiwi.discord.annotation.Option
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import kotlinx.serialization.json.*
import kotlin.time.Duration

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
