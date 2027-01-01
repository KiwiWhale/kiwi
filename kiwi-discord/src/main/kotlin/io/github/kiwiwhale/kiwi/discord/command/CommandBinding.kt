package io.github.kiwiwhale.kiwi.discord.command

import kotlinx.coroutines.flow.Flow
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.config.boxValue
import io.github.kiwiwhale.kiwi.config.convertValue
import io.github.kiwiwhale.kiwi.config.valueType
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.discord.annotation.*
import io.github.kiwiwhale.kiwi.discord.channel.*
import io.github.kiwiwhale.kiwi.discord.context.Choice
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.InteractionContext
import io.github.kiwiwhale.kiwi.discord.entity.*
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.message.Embed
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import kotlin.reflect.KAnnotatedElement
import kotlin.reflect.KClass
import kotlin.reflect.KParameter
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.findAnnotations
import kotlin.reflect.full.hasAnnotation
import kotlin.reflect.full.isSubclassOf
import kotlin.time.Duration

internal val KParameter.kClass: KClass<*> get() = type.classifier as KClass<*>

internal fun Handler.guards(): Guards {
    val annotations = function.annotations
    val cooldown = annotations.filterIsInstance<Cooldown>().firstOrNull()?.seconds
    return Guards(
        permissions = annotations.filterIsInstance<RequirePermission>().firstOrNull()?.value?.toSet().orEmpty(),
        guildOnly = annotations.any { it is GuildOnly },
        ephemeral = annotations.any { it is Ephemeral },
        cooldown = cooldown?.let { Duration.parse("${it}s") },
        invokerOnly = annotations.any { it is InvokerOnly },
        botPermissions = annotations.filterIsInstance<RequireBotPermission>().firstOrNull()?.value?.toSet().orEmpty(),
        ownerOnly = annotations.any { it is OwnerOnly },
        roles = annotations.filterIsInstance<RequireRole>().firstOrNull()?.value?.toSet().orEmpty(),
        custom = annotations.filter { it.annotationClass.hasAnnotation<Guard>() },
        confirm = annotations.filterIsInstance<Confirm>().firstOrNull(),
        sameVoice = annotations.any { it is SameVoice },
        timeout = annotations.filterIsInstance<Timeout>().firstOrNull()?.let { timeoutOf(it.value) },
        lock = annotations.filterIsInstance<Lock>().firstOrNull()?.name,
    )
}

private fun KAnnotatedElement.localizations(): List<Localization> =
    findAnnotations(Localized::class).map { Localization(it.locale, it.name, it.description) }

private val Handler.userInstall: Boolean get() = function.annotations.any { it is UserInstall }

internal fun Handler.rejectInvokerOnly() {
    if (function.annotations.any { it is InvokerOnly }) {
        throw KiwiException("$name: @InvokerOnly only works on @Button and @Select")
    }
}

/** With [streams], a `Flow` of the other kinds is allowed too. */
internal fun Handler.checkReturnType(streams: Boolean = true) {
    val returned = function.returnType
    val type = if (streams && returned.classifier == Flow::class) returned.arguments.single().type?.classifier
    else returned.classifier
    if (type !in setOf(Unit::class, String::class, OutgoingMessage::class, Embed::class)) {
        throw KiwiException("$name must return Unit, String, OutgoingMessage or Embed")
    }
}

private fun snakeCase(name: String) = name.replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").lowercase()

private val WRAPPABLE = setOf(String::class, Int::class, Long::class, Double::class, Boolean::class)

/** What Discord is asked for: the parameter's class, or the one inside its `value class`. */
private fun optionClass(handler: Handler, parameter: KParameter): KClass<*> {
    val type = parameter.kClass
    // Duration is a value class too, but it is read from text.
    if (!type.isValue || type == Duration::class) return type
    return (valueType(type).classifier as KClass<*>).also {
        if (it !in WRAPPABLE || type.qualifiedName?.startsWith("kotlin.") == true) throw KiwiException("${handler.name}: ${type.simpleName} must wrap a String, number or Boolean")
    }
}

private fun valueKind(handler: Handler, parameter: KParameter): ValueKind = when (val type = optionClass(handler, parameter)) {
    Duration::class -> ValueKind.DURATION
    String::class -> ValueKind.STRING
    Int::class -> ValueKind.INT
    Long::class -> ValueKind.LONG
    Double::class -> ValueKind.NUMBER
    Boolean::class -> ValueKind.BOOLEAN
    User::class -> ValueKind.USER
    Member::class -> ValueKind.MEMBER
    Role::class -> ValueKind.ROLE
    Channel::class, TextChannel::class, VoiceChannel::class, ThreadChannel::class, ForumChannel::class,
    CategoryChannel::class, MessageChannel::class -> ValueKind.CHANNEL
    Attachment::class -> ValueKind.ATTACHMENT
    Mentionable::class -> ValueKind.MENTIONABLE
    else -> if (type.java.isEnum) ValueKind.STRING else throw KiwiException(
        "${handler.name}: unsupported parameter type ${parameter.type}"
    )
}

internal fun slashCommand(handler: Handler, annotation: Command): CommandDefinition {
    handler.checkReturnType()
    handler.rejectInvokerOnly()
    val bindings = handler.parameters.map { parameter ->
        if (parameter.kClass.isSubclassOf(InteractionContext::class)) {
            if (parameter.kClass != CommandContext::class && parameter.kClass != InteractionContext::class) {
                throw KiwiException("${handler.name}: use CommandContext")
            }
            parameter to null
        } else {
            val meta = parameter.findAnnotation<Option>()
            val optionName = meta?.name?.ifEmpty { null } ?: snakeCase(parameter.name!!)
            val option = CommandOption<Any?>(
                optionName, meta?.description ?: if (parameter.kClass == Duration::class) "Such as 10m or 1h 30m" else "",
                valueKind(handler, parameter),
                required = !parameter.isOptional && !parameter.type.isMarkedNullable,
            )
            option.localized = parameter.localizations()
            channelKinds(parameter.kClass)?.let { option.channelTypes = it }
            parameter.findAnnotation<ChannelTypes>()?.let {
                if (option.kind != ValueKind.CHANNEL) throw KiwiException("${handler.name}: @ChannelTypes is for Channel")
                option.channelTypes = it.value.toList()
            }
            parameter.findAnnotation<Range>()?.let { range ->
                if (option.kind == ValueKind.STRING) throw KiwiException("${handler.name}: use @Length for text")
                if (option.kind == ValueKind.DURATION) throw KiwiException("${handler.name}: @Range is for numbers")
                option.min = range.min.takeIf { it != Long.MIN_VALUE }
                option.max = range.max.takeIf { it != Long.MAX_VALUE }
            }
            parameter.findAnnotation<Length>()?.let { length ->
                if (option.kind != ValueKind.STRING) throw KiwiException("${handler.name}: @Length is for String")
                option.min = length.min.toLong()
                option.max = length.max.toLong()
            }
            parameter.findAnnotation<Choices>()?.let { choices ->
                if (optionClass(handler, parameter) != String::class) throw KiwiException("${handler.name}: @Choices is for String")
                option.choices = choices.value.map { Choice(it) }
            }
            if (parameter.kClass.java.isEnum) {
                option.choices = parameter.kClass.java.enumConstants.map {
                    val constant = (it as Enum<*>).name
                    Choice(constant.lowercase(), constant)
                }
            }
            parameter to option
        }
    }
    return CommandDefinition(
        annotation.name, annotation.description, 1, bindings.mapNotNull { it.second }, handler.guards(),
        handler.function.localizations(), handler.userInstall,
    ) { context ->
        val arguments = HashMap<KParameter, Any?>()
        for ([parameter, option] in bindings) {
            if (option == null) {
                arguments[parameter] = context
                continue
            }
            val value = context.options[option.name]
            when {
                value != null -> arguments[parameter] =
                    if (parameter.kClass.java.isEnum) convertValue(value.string("value"), parameter.type)
                    else optionValue(context.interaction, option.kind, value).let {
                        when {
                            // Discord sends only part of a channel with a command; the cache has the rest.
                            channelKinds(parameter.kClass) != null ->
                                (it as Channel).let { sent -> (context.client.cache?.channel(sent.id) ?: sent).typed }
                            parameter.kClass.isValue && parameter.kClass != Duration::class -> try {
                                boxValue(parameter.kClass, it)
                            } catch (_: IllegalArgumentException) {
                                throw InvalidOption(option.name)
                            }
                            else -> it
                        }
                    }
                parameter.isOptional -> Unit
                parameter.type.isMarkedNullable -> arguments[parameter] = null
                else -> throw KiwiException("Missing option '${option.name}'")
            }
        }
        handler.call(arguments)
    }
}

/** User and message context menu commands. */
internal fun menuCommand(handler: Handler, name: String, type: Int): CommandDefinition {
    handler.checkReturnType()
    handler.rejectInvokerOnly()
    val target = if (type == 2) User::class else Message::class
    handler.parameters.forEach {
        if (it.kClass != CommandContext::class && it.kClass != target) {
            throw KiwiException("${handler.name}: parameters must be CommandContext or ${target.simpleName}")
        }
    }
    return CommandDefinition(
        name, "", type, emptyList(), handler.guards(), handler.function.localizations(), handler.userInstall,
    ) { context ->
        handler.call(handler.parameters.associateWith {
            when {
                it.kClass == CommandContext::class -> context
                type == 2 -> context.targetUser
                else -> context.targetMessage
            }
        })
    }
}

private fun timeoutOf(value: String): Duration = Duration.parseOrNull(value)?.takeIf { it.isPositive() }
    ?: throw KiwiException("@Timeout(\"$value\"): write a time such as 10s or 2m")
