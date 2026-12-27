package io.github.kiwiwhale.kiwi.di

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.lang.reflect.InvocationTargetException
import kotlin.reflect.KFunction
import kotlin.reflect.KParameter
import kotlin.reflect.full.callSuspendBy
import kotlin.reflect.full.instanceParameter
import kotlin.reflect.full.valueParameters
import kotlin.reflect.jvm.isAccessible

class Handler(val instance: Any, val function: KFunction<*>, val annotation: Annotation) {
    val name: String = "${instance::class.simpleName}.${function.name}"

    init {
        function.isAccessible = true
    }

    val parameters: List<KParameter> get() = function.valueParameters

    /** Parameters left out of [arguments] fall back to their Kotlin default values. */
    suspend fun call(arguments: Map<KParameter, Any?> = emptyMap()): Any? {
        val all = HashMap(arguments)
        all[function.instanceParameter!!] = instance
        return try {
            if (function.isSuspend) function.callSuspendBy(all)
            else withContext(Dispatchers.IO) { function.callBy(all) }
        } catch (e: InvocationTargetException) {
            throw e.targetException
        }
    }
}
