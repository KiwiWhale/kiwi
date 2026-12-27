package io.github.kiwiwhale.kiwi.discord.command

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.context.AutocompleteContext
import io.github.kiwiwhale.kiwi.discord.context.Choice
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.entity.Attachment
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.Mentionable
import io.github.kiwiwhale.kiwi.discord.entity.Permission
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.internal.long
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.message.KiwiDsl
import kotlin.time.Duration

@KiwiDsl
class CommandBuilder internal constructor(private val name: String, private val description: String) {
    private val options = ArrayList<CommandOption<*>>()
    private val permissions = LinkedHashSet<Permission>()
    private val botPermissions = LinkedHashSet<Permission>()
    private var handler: (suspend CommandContext.() -> Any?)? = null

    var guildOnly: Boolean = false
    var ephemeral: Boolean = false
    var ownerOnly: Boolean = false
    var cooldown: Duration? = null

    fun string(name: String, description: String = ""): CommandOption<String> = add(name, description, ValueKind.STRING)
    fun integer(name: String, description: String = ""): CommandOption<Int> = add(name, description, ValueKind.INT)
    fun long(name: String, description: String = ""): CommandOption<Long> = add(name, description, ValueKind.LONG)
    fun number(name: String, description: String = ""): CommandOption<Double> = add(name, description, ValueKind.NUMBER)
    fun boolean(name: String, description: String = ""): CommandOption<Boolean> = add(name, description, ValueKind.BOOLEAN)
    fun user(name: String, description: String = ""): CommandOption<User> = add(name, description, ValueKind.USER)
    fun member(name: String, description: String = ""): CommandOption<Member> = add(name, description, ValueKind.MEMBER)
    fun role(name: String, description: String = ""): CommandOption<Role> = add(name, description, ValueKind.ROLE)
    fun channel(name: String, description: String = ""): CommandOption<Channel> = add(name, description, ValueKind.CHANNEL)
    fun mentionable(name: String, description: String = ""): CommandOption<Mentionable> =
        add(name, description, ValueKind.MENTIONABLE)
    fun attachment(name: String, description: String = ""): CommandOption<Attachment> =
        add(name, description, ValueKind.ATTACHMENT)

    fun <T : Any> CommandOption<T>.optional(): CommandOption<T?> =
        replace(this, withRequired(required = false))

    fun CommandOption<String>.choices(vararg values: String): CommandOption<String> = apply {
        choices = values.map { Choice(it) }
    }

    fun CommandOption<String>.suggest(block: suspend (AutocompleteContext) -> List<String>): CommandOption<String> =
        apply { completer = { context -> block(context).map { Choice(it) } } }

    fun <T : Number?> CommandOption<T>.range(min: Long? = null, max: Long? = null): CommandOption<T> = apply {
        this.min = min
        this.max = max
    }

    fun <T : String?> CommandOption<T>.length(min: Int? = null, max: Int? = null): CommandOption<T> = apply {
        this.min = min?.toLong()
        this.max = max?.toLong()
    }

    fun requireBotPermission(vararg required: Permission) {
        botPermissions.addAll(required)
    }

    fun requirePermission(vararg required: Permission) {
        permissions.addAll(required)
    }

    fun execute(block: suspend CommandContext.() -> Any?) {
        handler = block
    }

    private fun <T> add(name: String, description: String, kind: ValueKind): CommandOption<T> =
        CommandOption<T>(name, description, kind, required = true).also { options.add(it) }

    private fun <T> replace(old: CommandOption<*>, new: CommandOption<T>): CommandOption<T> {
        options[options.indexOf(old)] = new
        return new
    }

    internal fun build(): CommandDefinition {
        val block = handler ?: throw KiwiException("Command '$name' has no execute block")
        val declared = options.toList()
        return CommandDefinition(
            name, description, 1, declared, Guards(
                permissions, guildOnly, ephemeral, cooldown,
                botPermissions = botPermissions, ownerOnly = ownerOnly,
            ),
        ) { context ->
            for (option in declared) {
                val value = context.options[option.name]
                context.bound[option] = value?.let { optionValue(context.interaction, option.kind, it) }
            }
            context.block()
        }
    }
}
