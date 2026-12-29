package io.github.kiwiwhale.kiwi.config

import io.github.kiwiwhale.kiwi.KiwiException
import java.lang.reflect.InvocationTargetException
import kotlin.reflect.KClass
import kotlin.reflect.KType
import kotlin.reflect.full.primaryConstructor
import kotlin.reflect.jvm.isAccessible
import kotlin.time.Duration

fun convertValue(value: String, type: KType): Any {
    val target = type.classifier as KClass<*>
    fun fail(): Nothing = throw KiwiException("Cannot convert '$value' to ${target.simpleName}")
    return when {
        target == String::class -> value
        target == Int::class -> value.trim().toIntOrNull() ?: fail()
        target == Long::class -> value.trim().toLongOrNull() ?: fail()
        target == Double::class -> value.trim().toDoubleOrNull() ?: fail()
        target == Boolean::class -> value.trim().lowercase().toBooleanStrictOrNull() ?: fail()
        target == Duration::class -> Duration.parseOrNull(value.trim()) ?: fail()
        target == List::class || target == Set::class -> {
            val element = type.arguments.single().type ?: fail()
            val items = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }.map { convertValue(it, element) }
            if (target == Set::class) items.toSet() else items
        }
        target.isValue -> boxValue(target, convertValue(value, valueType(target)))
        target.java.isEnum -> target.java.enumConstants.firstOrNull {
            (it as Enum<*>).name.equals(value.trim(), ignoreCase = true)
        } ?: fail()
        else -> fail()
    }
}

/** The type a `value class` wraps. */
fun valueType(type: KClass<*>): KType = type.primaryConstructor!!.parameters.single().type

/** Wraps [inner] in the `value class` [type], running its `init` checks. */
fun boxValue(type: KClass<*>, inner: Any): Any {
    val constructor = type.primaryConstructor!!
    constructor.isAccessible = true
    return try {
        constructor.call(inner)
    } catch (e: InvocationTargetException) {
        throw e.targetException
    }
}
