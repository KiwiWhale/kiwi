package io.github.kiwiwhale.kiwi.dashboard

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.config.convertValue
import io.github.kiwiwhale.kiwi.dashboard.annotation.Dashboard
import io.github.kiwiwhale.kiwi.discord.annotation.Field
import io.github.kiwiwhale.kiwi.discord.annotation.Length
import io.github.kiwiwhale.kiwi.discord.annotation.Range
import io.github.kiwiwhale.kiwi.discord.settings.GuildSettings
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.isSubclassOf
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.isAccessible
import kotlin.time.Duration

private val PLAIN = setOf<KClass<*>>(
    String::class, Int::class, Long::class, Double::class, Boolean::class, Duration::class,
)

/** One settings class as a form. */
internal class Section(type: KClass<*>) {
    @Suppress("UNCHECKED_CAST")
    private val type = type as KClass<Any>
    val name: String = type.simpleName ?: throw KiwiException("Settings need a named class")
    val title: String = type.findAnnotation<Dashboard>()?.title?.ifEmpty { null } ?: words(name)
    private val constructor = this.type.primaryConstructor
        ?: throw KiwiException("$name needs a primary constructor")

    init {
        constructor.isAccessible = true
        for (parameter in constructor.parameters) {
            val kind = kind(parameter)
            val element = parameter.type.arguments.singleOrNull()?.type?.classifier as? KClass<*>
            val known = kind in PLAIN || kind.isSubclassOf(Enum::class) ||
                (kind == List::class || kind == Set::class) && element != null &&
                (element in PLAIN || element.isSubclassOf(Enum::class))
            if (!known) throw KiwiException("$name.${parameter.name}: the dashboard can't edit ${kind.simpleName}")
            if (!parameter.isOptional) throw KiwiException("$name.${parameter.name} needs a default value")
        }
    }

    class Input(
        val id: String, val label: String, val description: String, val value: String,
        val kind: KClass<*>, val long: Boolean, val choices: List<String>,
    )

    fun inputs(settings: GuildSettings, guildId: String): List<Input> {
        val current = settings.get(type, guildId)
        val properties = type.memberProperties.associateBy { it.name }
        return constructor.parameters.map { parameter ->
            val field = parameter.findAnnotation<Field>()
            val id = parameter.name!!
            val kind = kind(parameter)
            val value = properties.getValue(id).also { it.isAccessible = true }.get(current)
            Input(
                id, field?.label?.ifEmpty { null } ?: words(id), field?.description.orEmpty(), text(value), kind,
                field?.long == true,
                if (kind.isSubclassOf(Enum::class)) {
                    val names = kind.java.enumConstants.map { (it as Enum<*>).name }
                    if (parameter.type.isMarkedNullable) listOf("") + names else names
                } else emptyList(),
            )
        }
    }

    /** Saves [form]. Returns the label of the first value that doesn't fit, and then nothing changes. */
    fun save(settings: GuildSettings, guildId: String, form: Map<String, String>): String? {
        val arguments = HashMap<KParameter, Any?>()
        for (parameter in constructor.parameters) {
            val id = parameter.name!!
            val label = parameter.findAnnotation<Field>()?.label?.ifEmpty { null } ?: words(id)
            val kind = kind(parameter)
            val text = form[id]?.replace("\r\n", "\n").orEmpty()
            arguments[parameter] = when {
                // A checkbox that is off isn't sent at all.
                kind == Boolean::class -> id in form
                text.isBlank() && parameter.type.isMarkedNullable -> null
                else -> {
                    val value = try {
                        convertValue(text, parameter.type)
                    } catch (_: KiwiException) {
                        return label
                    } catch (_: IllegalArgumentException) {
                        return label
                    }
                    if (!fits(parameter, value)) return label
                    if (kind == Set::class) (value as Collection<*>).toSet() else value
                }
            }
        }
        settings.update(type, guildId) { constructor.callBy(arguments) }
        return null
    }

    private fun fits(parameter: KParameter, value: Any): Boolean {
        val range = parameter.findAnnotation<Range>()
        if (range != null && value is Number) {
            val number = value.toDouble()
            if (number < range.min.toDouble() || number > range.max.toDouble()) return false
        }
        val length = parameter.findAnnotation<Length>()
        return length == null || value !is String || value.length in length.min..length.max
    }

    private fun kind(parameter: KParameter) = parameter.type.classifier as KClass<*>

    private fun text(value: Any?): String = when (value) {
        null -> ""
        is Enum<*> -> value.name
        is Collection<*> -> value.joinToString(", ") { text(it) }
        else -> value.toString()
    }
}

internal fun words(name: String) = name.replace('_', ' ')
    .replace(Regex("(?<=[a-z0-9])(?=[A-Z])"), " ")
    .lowercase()
    .replaceFirstChar { it.uppercase() }
