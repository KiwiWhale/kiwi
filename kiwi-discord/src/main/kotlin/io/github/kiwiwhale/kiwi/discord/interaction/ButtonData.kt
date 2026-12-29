package io.github.kiwiwhale.kiwi.discord.interaction

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.config.convertValue
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.isAccessible
import kotlin.time.Duration

internal const val DATA_PREFIX = "kd:"
private const val NULL = "%0"

/**
 * The custom id that carries [data] to the `@Button` or `@Select` function taking its class.
 * Use it for menus and in tests; `button(data, label)` calls it for you.
 */
fun customId(data: Any): String {
    val type = data::class
    val properties = type.memberProperties.associateBy { it.name }
    val values = parametersOf(type).map { parameter ->
        val property = properties[parameter.name]
            ?: throw KiwiException("${type.simpleName}.${parameter.name} must be a val")
        property.isAccessible = true
        escape(property.getter.call(data))
    }
    return (listOf(DATA_PREFIX + nameOf(type)) + values).joinToString(":")
}

/** The pattern a handler of [type] listens to, such as `kd:Vote:{poll}:{choice}`. */
internal fun dataPattern(type: KClass<*>): String =
    DATA_PREFIX + nameOf(type) + parametersOf(type).joinToString("") { ":{${it.name}}" }

internal fun readData(type: KClass<*>, path: (String) -> String): Any {
    type.objectInstance?.let { return it }
    val constructor = type.primaryConstructor!!
    constructor.isAccessible = true
    return constructor.callBy(constructor.parameters.associateWith { parameter ->
        val raw = path(parameter.name!!)
        if (raw == NULL) null
        else convertValue(raw.replace("%3A", ":").replace("%25", "%"), parameter.type)
    })
}

private fun nameOf(type: KClass<*>) = type.simpleName ?: throw KiwiException("Button data needs a named class")

private fun parametersOf(type: KClass<*>): List<KParameter> {
    if (type.objectInstance != null) return emptyList()
    if (!type.isData) throw KiwiException("Button data is a data class or data object, ${type.simpleName} is neither")
    return type.primaryConstructor!!.parameters
}

private fun escape(value: Any?): String = when (value) {
    null -> NULL
    is Enum<*> -> value.name
    is String, is Int, is Long, is Double, is Boolean, is Duration -> value.toString().replace("%", "%25").replace(":", "%3A")
    else -> {
        val type = value::class
        if (!type.isValue) throw KiwiException("A button can't carry ${type.simpleName}")
        val inner = type.memberProperties.first { it.name == type.primaryConstructor!!.parameters.single().name }
        inner.isAccessible = true
        escape(inner.getter.call(value))
    }
}
