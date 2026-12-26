package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.Store
import io.github.kiwiwhale.kiwi.convertValue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.isAccessible
import kotlin.time.Duration

/**
 * Settings that differ from server to server, kept in the [Store]. Describe them with a data class
 * whose constructor properties all have defaults.
 */
class GuildSettings internal constructor(private val store: Store) {
    private val names = ConcurrentHashMap<String, KClass<*>>()

    inline fun <reified T : Any> get(guildId: String?): T = get(T::class, guildId)

    fun <T : Any> get(type: KClass<T>, guildId: String?): T =
        decode(type, guildId?.let { store[key(type, it)] })

    inline fun <reified T : Any> update(guildId: String, noinline change: (T) -> T): T = update(T::class, guildId, change)

    /** Reads, changes and writes in one step. */
    fun <T : Any> update(type: KClass<T>, guildId: String, change: (T) -> T): T {
        var result: T? = null
        store.update(key(type, guildId)) { saved -> encode(type, change(decode(type, saved)).also { result = it }) }
        return result!!
    }

    inline fun <reified T : Any> reset(guildId: String) = reset(T::class, guildId)

    fun reset(type: KClass<*>, guildId: String) = store.remove(key(type, guildId))

    private fun key(type: KClass<*>, guildId: String): String {
        val name = type.simpleName ?: throw KiwiException("Settings need a named class")
        val other = names.putIfAbsent(name, type)
        if (other != null && other != type) throw KiwiException("Two settings classes are called $name")
        return "guild.$guildId.$name"
    }

    private fun <T : Any> decode(type: KClass<T>, saved: String?): T {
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

    private fun <T : Any> encode(type: KClass<T>, value: T): String {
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
}
