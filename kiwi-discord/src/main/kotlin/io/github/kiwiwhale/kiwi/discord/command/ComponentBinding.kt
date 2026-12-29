package io.github.kiwiwhale.kiwi.discord.command

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.config.convertValue
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.discord.context.*
import io.github.kiwiwhale.kiwi.discord.entity.Attachment
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.interaction.IdPattern
import io.github.kiwiwhale.kiwi.discord.interaction.readData
import kotlin.reflect.KClass
import kotlin.reflect.KParameter

internal class Interactive<C : InteractionContext>(val guards: Guards, val execute: suspend (C) -> Any?)

/** The data class a `@Button` or `@Select` without an id takes. */
internal fun dataClass(handler: Handler, select: Boolean): KClass<*> = handler.parameters
    .filterNot { it.kClass == ComponentContext::class || (select && it.name == "values" && it.kClass == List::class) }
    .singleOrNull()?.kClass
    ?: throw KiwiException("${handler.name}: without an id, take exactly one data class")

internal fun typedHandler(handler: Handler, select: Boolean): Interactive<ComponentContext> {
    handler.checkReturnType()
    val type = dataClass(handler, select)
    return Interactive(handler.guards()) { context ->
        handler.call(handler.parameters.associateWith { parameter ->
            when (parameter.kClass) {
                ComponentContext::class -> context
                type -> readData(type) { context.path(it) }
                else -> context.values
            }
        })
    }
}

internal fun componentHandler(handler: Handler, id: String, select: Boolean): Interactive<ComponentContext> {
    handler.checkReturnType()
    val placeholders = IdPattern(id).names
    handler.parameters.forEach { parameter ->
        val valid = parameter.kClass == ComponentContext::class ||
            parameter.name in placeholders ||
            (select && parameter.name == "values" && parameter.kClass == List::class)
        if (!valid) throw KiwiException("${handler.name}: nothing provides parameter '${parameter.name}'")
    }
    return Interactive(handler.guards()) { context ->
        handler.call(handler.parameters.associateWith { parameter ->
            when {
                parameter.kClass == ComponentContext::class -> context
                parameter.name in placeholders -> convertValue(context.path(parameter.name!!), parameter.type)
                else -> context.values
            }
        })
    }
}

internal fun modalHandler(handler: Handler, id: String): Interactive<ModalContext> {
    handler.checkReturnType()
    handler.rejectInvokerOnly()
    val placeholders = IdPattern(id).names
    return Interactive(handler.guards()) { context ->
        val arguments = HashMap<KParameter, Any?>()
        for (parameter in handler.parameters) {
            val name = parameter.name!!
            val raw = if (name in placeholders) context.path(name) else context.fields[name]
            when {
                parameter.kClass == ModalContext::class -> arguments[parameter] = context
                name !in placeholders && parameter.kClass == List::class ->
                    arguments[parameter] = when (parameter.type.arguments.single().type?.classifier) {
                        Attachment::class -> context.files(name)
                        User::class -> context.users(name)
                        Role::class -> context.roles(name)
                        Channel::class -> context.channels(name)
                        else -> context.values(name)
                    }
                !raw.isNullOrEmpty() -> arguments[parameter] = convertValue(raw, parameter.type)
                parameter.isOptional -> Unit
                parameter.type.isMarkedNullable -> arguments[parameter] = null
                raw != null -> arguments[parameter] = convertValue(raw, parameter.type)
                else -> throw KiwiException("${handler.name}: the modal has no field '$name'")
            }
        }
        handler.call(arguments)
    }
}

internal fun completer(handler: Handler): suspend (AutocompleteContext) -> List<Choice> {
    handler.parameters.forEach {
        if (it.kClass != AutocompleteContext::class && it.kClass != String::class) {
            throw KiwiException("${handler.name}: parameters must be AutocompleteContext or String")
        }
    }
    if (handler.function.returnType.classifier != List::class) throw KiwiException("${handler.name} must return a List")
    return { context ->
        val result = handler.call(handler.parameters.associateWith {
            if (it.kClass == String::class) context.input else context
        }) as List<*>
        result.map { it as? Choice ?: Choice(it.toString()) }
    }
}
