package io.github.kiwiwhale.kiwi.config

import io.github.kiwiwhale.kiwi.KiwiException
import kotlin.reflect.KClass
import kotlin.reflect.KType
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
        target.java.isEnum -> target.java.enumConstants.firstOrNull {
            (it as Enum<*>).name.equals(value.trim(), ignoreCase = true)
        } ?: fail()
        else -> fail()
    }
}
