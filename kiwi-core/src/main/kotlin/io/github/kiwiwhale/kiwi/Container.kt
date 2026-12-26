package io.github.kiwiwhale.kiwi

import java.lang.reflect.InvocationTargetException
import kotlin.reflect.KClass
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.KType
import kotlin.reflect.KVisibility
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.hasAnnotation
import kotlin.reflect.full.isSubclassOf
import kotlin.reflect.full.memberFunctions
import kotlin.reflect.full.primaryConstructor

/** Singletons with constructor injection. */
class Container(private val configuration: Configuration = Configuration()) {
    private val types = LinkedHashSet<KClass<*>>()
    private val provided = ArrayList<Any>()
    private val instances = LinkedHashMap<KClass<*>, Any>()
    private val beans = ArrayList<BeanFunction>()
    private val products = HashMap<BeanFunction, Any>()
    private val creating = LinkedHashSet<Any>()

    private data class BeanFunction(val owner: KClass<*>, val function: KFunction<*>, val type: KClass<*>) {
        val name get() = "${owner.simpleName}.${function.name}"
    }

    /** A class or `@Bean` function that can produce a value of some type. */
    private class Candidate(val name: String, val primary: Boolean, val create: () -> Any)

    fun register(vararg classes: KClass<*>) {
        for (type in classes) {
            if (types.add(type) && !type.hasAnnotation<Config>()) beans.addAll(beanFunctions(type))
        }
    }

    /** Provided instances win over registered classes, which makes them useful as test doubles. */
    fun provide(instance: Any) {
        provided.add(instance)
    }

    /** Creates everything and returns the components, not what their `@Bean` functions made. */
    fun createAll(): List<Any> {
        types.forEach { create(it) }
        beans.forEach { create(it) }
        return instances.values.toList()
    }

    inline fun <reified T : Any> get(): T = get(T::class)

    @Suppress("UNCHECKED_CAST")
    fun <T : Any> get(type: KClass<T>): T =
        (find(type) ?: throw KiwiException("No component of type ${type.qualifiedName}")) as T

    fun find(type: KClass<*>): Any? {
        val overrides = provided.filter { type.isInstance(it) }
        if (overrides.isNotEmpty()) return overrides.last()

        val candidates = candidates(type)
        val target = when {
            candidates.isEmpty() -> return null
            candidates.size == 1 -> candidates.single()
            else -> candidates.singleOrNull { it.primary } ?: throw KiwiException(
                "Several candidates for ${type.simpleName}: " +
                    "${candidates.joinToString { it.name }}. Mark one with @Primary."
            )
        }
        return target.create()
    }

    private fun candidates(type: KClass<*>): List<Candidate> =
        types.filter { it.isSubclassOf(type) }
            .map { Candidate(it.simpleName.orEmpty(), it.hasAnnotation<Primary>()) { create(it) } } +
            beans.filter { it.type.isSubclassOf(type) }
                .map { Candidate(it.name, it.function.hasAnnotation<Primary>()) { create(it) } }

    private fun findAll(type: KClass<*>): List<Any> =
        provided.filter { type.isInstance(it) } + candidates(type).map { it.create() }

    private fun beanFunctions(owner: KClass<*>): List<BeanFunction> =
        owner.memberFunctions.filter { function ->
            function.hasAnnotation<Bean>() &&
                function.findAnnotation<Profile>()?.let { configuration.matches(*it.value) } != false
        }.sortedBy { it.name }.map { function ->
            val name = "${owner.simpleName}.${function.name}"
            val type = function.returnType.classifier as? KClass<*>
            if (function.visibility == KVisibility.PRIVATE) throw KiwiException("@Bean $name must not be private")
            if (function.isSuspend) throw KiwiException("@Bean $name must not be suspend")
            if (type == null || type == Unit::class || type == List::class || function.returnType.isMarkedNullable) {
                throw KiwiException("@Bean $name must return one non-null object")
            }
            BeanFunction(owner, function, type)
        }

    private fun create(type: KClass<*>): Any =
        instances[type] ?: guarded(type) { instantiate(type).also { instances[type] = it } }

    private fun create(bean: BeanFunction): Any =
        products[bean] ?: guarded(bean) { invoke(bean).also { products[bean] = it } }

    private fun guarded(key: Any, block: () -> Any): Any {
        if (!creating.add(key)) {
            val cycle = (creating.toList().dropWhile { it != key } + key).joinToString(" -> ") {
                if (it is BeanFunction) it.name else (it as KClass<*>).simpleName.orEmpty()
            }
            throw KiwiException("Circular dependency: $cycle")
        }
        try {
            return block()
        } finally {
            creating.remove(key)
        }
    }

    private fun invoke(bean: BeanFunction): Any {
        val owner = create(bean.owner)
        val arguments = arguments(bean.name, bean.function.parameters.filter { it.kind == KParameter.Kind.VALUE })
        val instance = bean.function.parameters.first()
        return try {
            bean.function.callBy(arguments + (instance to owner))!!
        } catch (e: InvocationTargetException) {
            throw KiwiException("@Bean ${bean.name} failed", e.targetException)
        }
    }

    private fun arguments(owner: String, parameters: List<KParameter>): Map<KParameter, Any?> {
        val arguments = LinkedHashMap<KParameter, Any?>()
        for (parameter in parameters) {
            val dependency = dependency(parameter.type)
            when {
                parameter.isOptional && (dependency == null || (dependency as? List<*>)?.isEmpty() == true) -> Unit
                dependency != null -> arguments[parameter] = dependency
                parameter.type.isMarkedNullable -> arguments[parameter] = null
                else -> throw KiwiException("$owner: no component for parameter '${parameter.name}' (${parameter.type})")
            }
        }
        return arguments
    }

    private fun instantiate(type: KClass<*>): Any {
        type.findAnnotation<Config>()?.let { return configuration.bind(type, it.prefix) }

        val constructor = type.primaryConstructor
            ?: throw KiwiException("${type.simpleName} needs a primary constructor")
        if (constructor.visibility == KVisibility.PRIVATE) {
            throw KiwiException("${type.simpleName} has a private constructor")
        }
        val arguments = arguments(type.simpleName.orEmpty(), constructor.parameters)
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
