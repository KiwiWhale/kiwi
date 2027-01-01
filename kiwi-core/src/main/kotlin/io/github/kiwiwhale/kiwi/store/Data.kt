package io.github.kiwiwhale.kiwi.store

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.config.convertValue
import kotlinx.serialization.json.*
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.isAccessible
import kotlin.time.Duration

/** Keeps a data class under [key]. Its properties can be text, numbers, booleans, durations, enums and lists of them. */
inline fun <reified T : Any> Store.save(key: String, value: T) {
    this[key] = encodeData(T::class, value)
}

/** What [save] kept under [key], or null. */
inline fun <reified T : Any> Store.load(key: String): T? = this[key]?.let { decodeData(T::class, it) }

/** A data class from what [encodeData] wrote, or with its defaults when nothing was saved. */
fun <T : Any> decodeData(type: KClass<T>, saved: String?): T {
    val constructor = type.primaryConstructor
        ?: throw KiwiException("${type.simpleName} needs a primary constructor")
    val values = saved?.let { Json.parseToJsonElement(it) as JsonObject }.orEmpty()
    val arguments = LinkedHashMap<KParameter, Any?>()
    for (parameter in constructor.parameters) {
        when (val value = values[parameter.name]) {
            null -> when {
                parameter.isOptional -> Unit
                parameter.type.isMarkedNullable -> arguments[parameter] = null
                else -> throw KiwiException("${type.simpleName}.${parameter.name} needs a default value")
            }
            is JsonNull -> arguments[parameter] = null
            is JsonArray -> {
                val element = parameter.type.arguments.single().type!!
                val items = value.map { convertValue(it.jsonPrimitive.content, element) }
                arguments[parameter] = if (parameter.type.classifier == Set::class) items.toSet() else items
            }
            else -> arguments[parameter] = convertValue(value.jsonPrimitive.contentOrNull.orEmpty(), parameter.type)
        }
    }
    return constructor.callBy(arguments)
}

/** The constructor properties of a data class as JSON. */
fun <T : Any> encodeData(type: KClass<T>, value: T): String {
    val properties = type.memberProperties.associateBy { it.name }
    return JsonObject(type.primaryConstructor!!.parameters.associate { parameter ->
        val property = properties[parameter.name]
            ?: throw KiwiException("${type.simpleName}.${parameter.name} must be a val")
        property.isAccessible = true
        val current = property.get(value)
        parameter.name!! to when (current) {
            null -> JsonNull
            is Collection<*> -> JsonArray(current.map { JsonPrimitive(text(type, it)) })
            else -> JsonPrimitive(text(type, current))
        }
    }).toString()
}

private fun text(type: KClass<*>, value: Any?): String = when (value) {
    is String, is Int, is Long, is Double, is Boolean, is Duration -> value.toString()
    is Enum<*> -> value.name
    else -> throw KiwiException("${type.simpleName} can't save ${value?.let { it::class.simpleName }}")
}
