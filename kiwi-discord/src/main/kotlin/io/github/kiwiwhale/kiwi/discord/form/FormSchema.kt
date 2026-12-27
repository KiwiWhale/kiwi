package io.github.kiwiwhale.kiwi.discord.form

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.annotation.*
import io.github.kiwiwhale.kiwi.discord.context.ModalContext
import io.github.kiwiwhale.kiwi.discord.entity.Attachment
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.message.ModalBuilder
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.isSubclassOf
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.isAccessible

private val TYPED = setOf<KClass<*>>(String::class, Int::class, Long::class, Double::class)
private val PICKED = setOf<KClass<*>>(User::class, Role::class, Channel::class, Attachment::class)

/** The fields of a form class: how to ask for them and how to build the object from the answers. */
internal class FormSchema<T : Any>(private val type: KClass<T>) {
    private val constructor = type.primaryConstructor
        ?: throw KiwiException("A form is a class with a constructor, ${type.simpleName} has none")
    private val parameters = constructor.parameters

    /** Either the object, or the label of the first field that doesn't fit. */
    class Answer<T>(val value: T?, val invalid: String? = null)

    init {
        constructor.isAccessible = true
        if (parameters.size !in 1..5) throw KiwiException("A form has 1 to 5 fields, ${type.simpleName} has ${parameters.size}")
        for (parameter in parameters) {
            val kind = kind(parameter)
            val supported = kind in TYPED || kind in PICKED || kind == Boolean::class || kind.isSubclassOf(Enum::class)
            if (!supported) throw KiwiException("${type.simpleName}.${parameter.name}: a form field can't be ${kind.simpleName}")
            if (parameter.findAnnotation<Default>() != null && kind !in TYPED) {
                throw KiwiException("${type.simpleName}.${parameter.name}: @Default fills text and number inputs only")
            }
            if (kind.isSubclassOf(Enum::class) && constants(kind).size !in 2..25) {
                throw KiwiException("${type.simpleName}.${parameter.name}: a choice needs 2 to 25 values")
            }
        }
    }

    /**
     * [hint] writes the placeholder of a text input that has none of its own, and [fill] puts the user
     * into the text of `@Default`.
     */
    fun show(
        modal: ModalBuilder, initial: T?, hint: (label: String, required: Boolean) -> String,
        fill: (String) -> String,
    ) {
        for (parameter in parameters) {
            val id = parameter.name!!
            val field = parameter.findAnnotation<Field>()
            val label = label(parameter)
            val description = field?.description?.ifEmpty { null }
            val required = !parameter.type.isMarkedNullable && !parameter.isOptional
            val current = initial?.let { valueOf(it, id) }
            val kind = kind(parameter)
            when {
                kind == Boolean::class -> modal.checkbox(id, label, current == true, description)
                // Pickers always start empty.
                kind == User::class -> modal.userSelect(id, label, required = required, description = description)
                kind == Role::class -> modal.roleSelect(id, label, required = required, description = description)
                kind == Channel::class -> modal.channelSelect(
                    id, label, required = required, description = description,
                    types = parameter.findAnnotation<ChannelTypes>()?.value?.toList().orEmpty(),
                )
                kind == Attachment::class -> modal.files(id, label, required = required, description = description)
                kind.isSubclassOf(Enum::class) -> {
                    val constants = constants(kind)
                    if (constants.size <= 10) modal.radio(id, label, required, description) {
                        constants.forEach { option(it.name, title(it), default = it == current) }
                    } else modal.select(id, label, required = required, description = description) {
                        constants.forEach { option(title(it), it.name, default = it == current) }
                    }
                }
                else -> {
                    val placeholder = (parameter.findAnnotation<Placeholder>()?.text?.ifEmpty { null }
                        ?: field?.placeholder?.ifEmpty { null }
                        ?: hint(label, required)).take(100)
                    val maxLength = parameter.findAnnotation<Length>()?.max?.coerceAtMost(4000)
                    // The object being edited wins over @Default.
                    val value = if (initial != null) current?.toString()
                    else parameter.findAnnotation<Default>()?.value?.let(fill)?.take(maxLength ?: 4000)
                    if (field?.long == true) {
                        modal.paragraph(id, label, required, placeholder, value, maxLength, description)
                    } else {
                        modal.short(id, label, required, placeholder, value, maxLength, description)
                    }
                }
            }
        }
    }

    fun read(context: ModalContext): Answer<T> {
        val arguments = HashMap<KParameter, Any?>()
        for (parameter in parameters) {
            val id = parameter.name!!
            val kind = kind(parameter)
            if (kind == Boolean::class) {
                arguments[parameter] = context.checked(id)
                continue
            }
            if (kind in PICKED) {
                val picked = when (kind) {
                    User::class -> context.users(id)
                    Role::class -> context.roles(id)
                    Channel::class -> context.channels(id)
                    else -> context.files(id)
                }.firstOrNull()
                if (picked == null) {
                    if (parameter.isOptional) continue
                    if (!parameter.type.isMarkedNullable) return Answer(null, label(parameter))
                }
                arguments[parameter] = picked
                continue
            }
            val text = context.fields[id].orEmpty()
            if (text.isBlank()) {
                // A default value wins over null.
                if (parameter.isOptional) continue
                if (!parameter.type.isMarkedNullable) return Answer(null, label(parameter))
                arguments[parameter] = null
                continue
            }
            arguments[parameter] = convert(parameter, kind, text) ?: return Answer(null, label(parameter))
        }
        return Answer(constructor.callBy(arguments))
    }

    private fun convert(parameter: KParameter, kind: KClass<*>, text: String): Any? {
        if (kind == String::class) {
            val length = parameter.findAnnotation<Length>()
            return text.takeIf { length == null || it.length in length.min..length.max }
        }
        if (kind.isSubclassOf(Enum::class)) return constants(kind).firstOrNull { it.name == text }
        val range = parameter.findAnnotation<Range>()
        val number: Number = when (kind) {
            Int::class -> text.trim().toIntOrNull()
            Long::class -> text.trim().toLongOrNull()
            else -> text.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
        } ?: return null
        return number.takeIf { range == null || it.toDouble() in range.min.toDouble()..range.max.toDouble() }
    }

    private fun kind(parameter: KParameter) = parameter.type.classifier as KClass<*>

    private fun label(parameter: KParameter) =
        parameter.findAnnotation<Field>()?.label?.ifEmpty { null } ?: words(parameter.name!!)

    private fun constants(kind: KClass<*>) = kind.java.enumConstants.map { it as Enum<*> }

    // An enum that overrides toString names itself.
    private fun title(constant: Enum<*>) =
        constant.toString().takeIf { it != constant.name } ?: words(constant.name.lowercase())

    private fun words(name: String) = name.replace('_', ' ')
        .replace(Regex("(?<=[a-z0-9])(?=[A-Z])"), " ")
        .lowercase()
        .replaceFirstChar { it.uppercase() }

    private fun valueOf(instance: T, name: String): Any? =
        type.memberProperties.firstOrNull { it.name == name }?.let {
            it.isAccessible = true
            it.get(instance)
        }
}
