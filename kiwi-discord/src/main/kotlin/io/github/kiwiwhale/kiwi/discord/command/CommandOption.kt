package io.github.kiwiwhale.kiwi.discord.command

import io.github.kiwiwhale.kiwi.discord.context.AutocompleteContext
import io.github.kiwiwhale.kiwi.discord.context.Choice
import io.github.kiwiwhale.kiwi.discord.entity.ChannelType

internal enum class OptionType(val code: Int) {
    STRING(3), INTEGER(4), BOOLEAN(5), USER(6), CHANNEL(7), ROLE(8), MENTIONABLE(9), NUMBER(10), ATTACHMENT(11),
}

internal enum class ValueKind(val type: OptionType) {
    STRING(OptionType.STRING), INT(OptionType.INTEGER), LONG(OptionType.INTEGER), NUMBER(OptionType.NUMBER),
    BOOLEAN(OptionType.BOOLEAN), DURATION(OptionType.STRING), USER(OptionType.USER), MEMBER(OptionType.USER), ROLE(OptionType.ROLE),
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

/** Text that could not be read as the option's type. The caller is told, not the log. */
internal class InvalidOption(val option: String) : RuntimeException("Cannot read option '$option'")
