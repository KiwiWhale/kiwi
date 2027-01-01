package io.github.kiwiwhale.kiwi.discord.command

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.discord.context.CallContext
import kotlin.reflect.KClass
import kotlin.reflect.full.isSubclassOf

internal class ErrorHandler(
    val type: KClass<*>,
    private val context: KClass<*>,
    val name: String,
    val handle: suspend (CallContext, Throwable) -> Any?,
) {
    fun accepts(context: CallContext, error: Throwable) =
        type.isInstance(error) && this.context.isInstance(context)
}

internal fun errorHandler(handler: Handler): ErrorHandler {
    handler.checkReturnType(streams = false)
    val errors = handler.parameters.filter { it.kClass.isSubclassOf(Throwable::class) }
    val contexts = handler.parameters.filter { it.kClass.isSubclassOf(CallContext::class) }
    if (errors.size != 1 || contexts.size > 1 || errors.size + contexts.size != handler.parameters.size) {
        throw KiwiException("${handler.name}: parameters must be one exception and optionally the context")
    }
    val context = contexts.singleOrNull()
    return ErrorHandler(errors.single().kClass, context?.kClass ?: CallContext::class, handler.name) { on, error ->
        handler.call(listOfNotNull(errors.single() to error, context?.let { it to on }).toMap())
    }
}
