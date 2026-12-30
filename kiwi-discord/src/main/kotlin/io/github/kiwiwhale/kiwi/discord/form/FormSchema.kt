package io.github.kiwiwhale.kiwi.discord.form

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.config.convertValue
import io.github.kiwiwhale.kiwi.discord.annotation.*
import io.github.kiwiwhale.kiwi.discord.context.ModalContext
import io.github.kiwiwhale.kiwi.discord.entity.Attachment
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.message.Color
import io.github.kiwiwhale.kiwi.discord.message.ModalBuilder
import io.github.kiwiwhale.kiwi.discord.variable.Variables
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.full.*
import kotlin.reflect.jvm.isAccessible
import kotlin.time.Duration

private val TYPED = setOf<KClass<*>>(String::class, Int::class, Long::class, Double::class, Duration::class)
private val LISTS = setOf<KClass<*>>(List::class, Set::class)
private val PICKED = setOf(User::class, Role::class, Channel::class, Attachment::class)

/** The fields of a form class: how to ask for them and how to build the object from the answers. */
internal class FormSchema<T : Any>(private val type: KClass<T>) {
    private val constructor = type.primaryConstructor
        ?: throw KiwiException("A form is a class with a constructor, ${type.simpleName} has none")
    private val parameters = constructor.parameters

    /** Either the object, or the label of the first field that doesn't fit. */
    class Answer<T>(val value: T?, val invalid: String? = null)

    init {
        constructor.isAccessible = true
        if (parameters.size !in 1..25) throw KiwiException("A form has 1 to 25 fields, ${type.simpleName} has ${parameters.size}")
        for (parameter in parameters) {
            val kind = kind(parameter)
            val where = "${type.simpleName}.${parameter.name}"
            if (parameter.hasAnnotation<Options>() && kind != String::class) {
                throw KiwiException("$where: @Options picks a String")
            }
            if (parameter.hasAnnotation<Placeholder>() && kind in setOf(Boolean::class, Attachment::class, Color::class)) {
                throw KiwiException("$where: a checkbox, a file upload or a color picker has no placeholder")
            }
            val supported = kind in TYPED || kind in PICKED || kind == Boolean::class || kind == Color::class || kind.isSubclassOf(Enum::class) ||
                (kind in LISTS && listable(parameter))
            if (!supported) throw KiwiException("${type.simpleName}.${parameter.name}: a form field can't be ${kind.simpleName}")
            if (parameter.hasAnnotation<Default>() && kind !in TYPED && kind != Color::class) {
                throw KiwiException("$where: @Default fills text, number and color inputs only")
            }
            if (kind.isSubclassOf(Enum::class) && constants(kind).size !in 2..25) {
                throw KiwiException("${type.simpleName}.${parameter.name}: a choice needs 2 to 25 values")
            }
        }
    }

    /** How many modals it takes: a modal holds five inputs. */
    val pages: Int get() = (parameters.size + 4) / 5

    /** Throws for what would only show when someone opens the form: a name no function answers to. */
    fun check(variables: Variables) {
        for (parameter in parameters) {
            val where = "${type.simpleName}.${parameter.name}"
            parameter.findAnnotation<Options>()?.let {
                if (!variables.hasOptions(it.name)) throw KiwiException("$where: no @Options function named '${it.name}'")
            }
            val texts = listOfNotNull(
                parameter.findAnnotation<Placeholder>()?.text, parameter.findAnnotation<Field>()?.placeholder,
                parameter.findAnnotation<Default>()?.value,
            )
            texts.firstNotNullOfOrNull(variables::unknownIn)?.let {
                throw KiwiException("$where: no @Variable named '$it'")
            }
        }
    }

    /** What has to be looked up before the modal is built. */
    class Prepared(
        val placeholders: Map<String, String>,
        val values: Map<String, String>,
        val choices: Map<String, List<String>>,
    )

    /**
     * [hint] writes the placeholder of a text input that has none of its own, [fill] fills in variables,
     * [choices] reads an `@Options` list, and [remembered] is what this user sent last time.
     */
    suspend fun prepare(
        initial: T?, remembered: Map<String, String>,
        hint: (label: String, required: Boolean) -> String,
        fill: suspend (String) -> String,
        choices: suspend (String) -> List<String>,
    ): Prepared {
        val placeholders = HashMap<String, String>()
        val values = HashMap<String, String>()
        val offered = HashMap<String, List<String>>()
        for (parameter in parameters) {
            val id = parameter.name!!
            val field = parameter.findAnnotation<Field>()
            val own = parameter.findAnnotation<Placeholder>()?.text?.ifEmpty { null }
                ?: field?.placeholder?.ifEmpty { null }
            val kind = kind(parameter)
            val source = parameter.findAnnotation<Options>()
            val typed = (kind in TYPED || kind in LISTS) && source == null
            // These two are easier shown than described.
            val sample = when {
                kind == Duration::class -> "10m, 1h 30m"
                kind in LISTS -> "a, b, c"
                else -> null
            }
            (own?.let { fill(it) } ?: sample ?: if (typed) hint(label(parameter), required(parameter)) else null)
                ?.let { placeholders[id] = it.take(if (typed) 100 else 150) }
            // The object being edited wins, then what was sent last time, then @Default.
            val current = if (initial != null) valueOf(initial, id)?.let(::typedText)
            else remembered[id] ?: parameter.findAnnotation<Default>()?.value?.let { fill(it) }
            current?.let { values[id] = it }
            source?.let { offered[id] = choices(it.name) }
        }
        return Prepared(placeholders, values, offered)
    }

    /** The first required `@Options` input that has nothing to offer. */
    fun unfillable(prepared: Prepared): String? = parameters
        .firstOrNull { required(it) && prepared.choices[it.name]?.isEmpty() == true }
        ?.let(::label)

    fun show(modal: ModalBuilder, prepared: Prepared, page: Int) {
        for (parameter in parameters.drop(page * 5).take(5)) {
            val id = parameter.name!!
            val label = label(parameter)
            val description = parameter.findAnnotation<Field>()?.description?.ifEmpty { null }
            val required = required(parameter)
            val placeholder = prepared.placeholders[id]
            val current = prepared.values[id]
            val choices = prepared.choices[id]
            val kind = kind(parameter)
            when {
                choices != null -> if (choices.isNotEmpty()) {
                    modal.select(id, label, placeholder, required = required, description = description) {
                        choices.forEach { option(it, it, default = it == current) }
                    }
                }
                kind == Boolean::class -> modal.checkbox(id, label, current == "true", description)
                kind == Color::class -> modal.color(
                    id, label, current?.let { runCatching { Color.of(it) }.getOrNull() }, required, description,
                )
                // Pickers always start empty.
                kind == User::class -> modal.userSelect(
                    id, label, required = required, description = description, placeholder = placeholder,
                )
                kind == Role::class -> modal.roleSelect(
                    id, label, required = required, description = description, placeholder = placeholder,
                )
                kind == Channel::class -> modal.channelSelect(
                    id, label, required = required, description = description,
                    types = parameter.findAnnotation<ChannelTypes>()?.value?.toList().orEmpty(),
                    placeholder = placeholder,
                )
                kind == Attachment::class -> modal.files(id, label, required = required, description = description)
                kind.isSubclassOf(Enum::class) -> {
                    val constants = constants(kind)
                    // Radio buttons have no placeholder, so asking for one makes it a menu.
                    if (constants.size <= 10 && placeholder == null) modal.radio(id, label, required, description) {
                        constants.forEach { option(it.name, title(it), default = it.name == current) }
                    } else modal.select(id, label, placeholder, required = required, description = description) {
                        constants.forEach { option(it.name, title(it), default = it.name == current) }
                    }
                }
                else -> {
                    val maxLength = parameter.findAnnotation<Length>()?.max?.coerceAtMost(4000)
                    val value = current?.take(maxLength ?: 4000)
                    if (parameter.findAnnotation<Field>()?.long == true) {
                        modal.paragraph(id, label, required, placeholder, value, maxLength, description)
                    } else {
                        modal.short(id, label, required, placeholder, value, maxLength, description)
                    }
                }
            }
        }
    }

    /** What to keep of this answer for `@Remember`, or null if the form remembers nothing. */
    fun remembered(submitted: List<ModalContext>): Map<String, String>? {
        val whole = type.hasAnnotation<Remember>()
        val kept = parameters.filter { (whole || it.hasAnnotation<Remember>()) && kind(it) !in PICKED }
        if (kept.isEmpty()) return null
        return kept.associate {
            val id = it.name!!
            val context = submitted[parameters.indexOf(it) / 5]
            id to if (kind(it) == Boolean::class) context.checked(id).toString() else context.fields[id].orEmpty()
        }
    }

    /** [submitted] holds one context for each page. */
    fun read(submitted: List<ModalContext>): Answer<T> {
        val arguments = HashMap<KParameter, Any?>()
        for ([index, parameter] in parameters.withIndex()) {
            val context = submitted[index / 5]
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
        if (kind == Duration::class) return Duration.parseOrNull(text.trim())
        if (kind == Color::class) return text.toIntOrNull()?.takeIf { it in 0..0xFFFFFF }?.let(::Color)
        if (kind in LISTS) return try {
            convertValue(text.replace('\n', ','), parameter.type)
        } catch (_: KiwiException) {
            null
        }
        val range = parameter.findAnnotation<Range>()
        val number: Number = when (kind) {
            Int::class -> text.trim().toIntOrNull()
            Long::class -> text.trim().toLongOrNull()
            else -> text.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
        } ?: return null
        return number.takeIf { range == null || it.toDouble() in range.min.toDouble()..range.max.toDouble() }
    }

    private fun listable(parameter: KParameter): Boolean {
        val element = parameter.type.arguments.single().type?.classifier as? KClass<*> ?: return false
        return element in TYPED || element == Boolean::class || element.isSubclassOf(Enum::class)
    }

    // What the input shows, in the form it is read back in.
    private fun typedText(value: Any): String = when (value) {
        is Enum<*> -> value.name
        is Collection<*> -> value.joinToString(", ") { typedText(it!!) }
        else -> value.toString()
    }

    private fun required(parameter: KParameter) = !parameter.type.isMarkedNullable && !parameter.isOptional

    private fun kind(parameter: KParameter) = parameter.type.classifier as KClass<*>

    private fun label(parameter: KParameter) =
        parameter.findAnnotation<Field>()?.label?.ifEmpty { null } ?: words(parameter.name!!)

    private fun constants(kind: KClass<*>) = kind.java.enumConstants.map { it as Enum<*> }

    private fun title(constant: Enum<*>) = enumTitle(constant)

    private fun valueOf(instance: T, name: String): Any? =
        type.memberProperties.firstOrNull { it.name == name }?.let {
            it.isAccessible = true
            it.get(instance)
        }
}

/** How an enum value is shown: its toString when it has one of its own, else its name in words. */
@PublishedApi
internal fun enumTitle(constant: Enum<*>): String =
    constant.toString().takeIf { it != constant.name } ?: words(constant.name.lowercase())

private fun words(name: String) = name.replace('_', ' ')
    .replace(Regex("(?<=[a-z0-9])(?=[A-Z])"), " ")
    .lowercase()
    .replaceFirstChar { it.uppercase() }
