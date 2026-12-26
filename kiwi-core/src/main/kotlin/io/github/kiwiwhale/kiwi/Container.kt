package io.github.kiwiwhale.kiwi

import java.lang.reflect.InvocationTargetException
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.KType
import kotlin.reflect.KVisibility
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.hasAnnotation
import kotlin.reflect.full.isSubclassOf
import kotlin.reflect.full.primaryConstructor

/** Singletons with constructor injection. */
class Container(private val configuration: Configuration = Configuration()) {
    private val types = LinkedHashSet<KClass<*>>()
    private val provided = ArrayList<Any>()
    private val instances = LinkedHashMap<KClass<*>, Any>()
    private val creating = LinkedHashSet<KClass<*>>()

    fun register(vararg classes: KClass<*>) {
        types.addAll(classes)
    }

    /** Provided instances win over registered classes, which makes them useful as test doubles. */
    fun provide(instance: Any) {
        provided.add(instance)
    }

    fun createAll(): List<Any> {
        types.forEach { create(it) }
        return instances.values.toList()
    }

    inline fun <reified T : Any> get(): T = get(T::class)

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> get(type: KClass<T>): T =
        (find(type) ?: throw KiwiException("No component of type ${type.qualifiedName}")) as T

    fun find(type: KClass<*>): Any? {
        val overrides = provided.filter { type.isInstance(it) }
        if (overrides.isNotEmpty()) return overrides.last()

        val candidates = types.filter { it.isSubclassOf(type) }
        val target = when {
            candidates.isEmpty() -> return null
            candidates.size == 1 -> candidates.single()
            else -> candidates.singleOrNull { it.hasAnnotation<Primary>() } ?: throw KiwiException(
                "Several candidates for ${type.simpleName}: " +
                    "${candidates.joinToString { it.simpleName.orEmpty() }}. Mark one with @Primary."
            )
        }
        return create(target)
    }

    private fun findAll(type: KClass<*>): List<Any> =
        provided.filter { type.isInstance(it) } + types.filter { it.isSubclassOf(type) }.map { create(it) }

    private fun create(type: KClass<*>): Any {
        instances[type]?.let { return it }
        if (!creating.add(type)) {
            val cycle = (creating.toList().dropWhile { it != type } + type)
                .joinToString(" -> ") { it.simpleName.orEmpty() }
            throw KiwiException("Circular dependency: $cycle")
        }
        try {
            return instantiate(type).also { instances[type] = it }
        } finally {
            creating.remove(type)
        }
    }

    private fun instantiate(type: KClass<*>): Any {
        type.findAnnotation<Config>()?.let { return configuration.bind(type, it.prefix) }

        val constructor = type.primaryConstructor
            ?: throw KiwiException("${type.simpleName} needs a primary constructor")
        if (constructor.visibility == KVisibility.PRIVATE) {
            throw KiwiException("${type.simpleName} has a private constructor")
        }
        val arguments = LinkedHashMap<KParameter, Any?>()
        for (parameter in constructor.parameters) {
            val dependency = dependency(parameter.type)
            when {
                parameter.isOptional && (dependency == null || (dependency as? List<*>)?.isEmpty() == true) -> Unit
                dependency != null -> arguments[parameter] = dependency
                parameter.type.isMarkedNullable -> arguments[parameter] = null
                else -> throw KiwiException(
                    "${type.simpleName}: no component for parameter '${parameter.name}' (${parameter.type})"
                )
            }
        }
        return try {
            constructor.callBy(arguments)
        } catch (e: InvocationTargetException) {
            throw KiwiException("Failed to create ${type.simpleName}", e.targetException)
        }
    }

    private fun dependency(type: KType): Any? {
        val target = type.classifier as? KClass<*> ?: return null
        if (target == List::class) {
            val element = type.arguments.single().type?.classifier as? KClass<*> ?: return null
            return findAll(element)
        }
        return find(target)
    }
}
