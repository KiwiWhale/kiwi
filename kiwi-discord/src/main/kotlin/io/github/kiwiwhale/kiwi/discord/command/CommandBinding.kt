package io.github.kiwiwhale.kiwi.discord.command

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.config.convertValue
import io.github.kiwiwhale.kiwi.di.Handler
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.ChannelTypes
import io.github.kiwiwhale.kiwi.discord.annotation.Choices
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Confirm
import io.github.kiwiwhale.kiwi.discord.annotation.Cooldown
import io.github.kiwiwhale.kiwi.discord.annotation.Ephemeral
import io.github.kiwiwhale.kiwi.discord.annotation.Guard
import io.github.kiwiwhale.kiwi.discord.annotation.GuildOnly
import io.github.kiwiwhale.kiwi.discord.annotation.InvokerOnly
import io.github.kiwiwhale.kiwi.discord.annotation.Length
import io.github.kiwiwhale.kiwi.discord.annotation.Localized
import io.github.kiwiwhale.kiwi.discord.annotation.Option
import io.github.kiwiwhale.kiwi.discord.annotation.OwnerOnly
import io.github.kiwiwhale.kiwi.discord.annotation.Range
import io.github.kiwiwhale.kiwi.discord.annotation.RequireBotPermission
import io.github.kiwiwhale.kiwi.discord.annotation.RequirePermission
import io.github.kiwiwhale.kiwi.discord.annotation.RequireRole
import io.github.kiwiwhale.kiwi.discord.annotation.Select
import io.github.kiwiwhale.kiwi.discord.annotation.UserInstall
import io.github.kiwiwhale.kiwi.discord.channel.CategoryChannel
import io.github.kiwiwhale.kiwi.discord.channel.ForumChannel
import io.github.kiwiwhale.kiwi.discord.channel.MessageChannel
import io.github.kiwiwhale.kiwi.discord.channel.TextChannel
import io.github.kiwiwhale.kiwi.discord.channel.ThreadChannel
import io.github.kiwiwhale.kiwi.discord.channel.VoiceChannel
import io.github.kiwiwhale.kiwi.discord.channel.channelKinds
import io.github.kiwiwhale.kiwi.discord.channel.typed
import io.github.kiwiwhale.kiwi.discord.context.Choice
import io.github.kiwiwhale.kiwi.discord.context.CommandContext
import io.github.kiwiwhale.kiwi.discord.context.InteractionContext
import io.github.kiwiwhale.kiwi.discord.entity.Attachment
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.Mentionable
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.entity.User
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

internal val KParameter.kClass: KClass<*> get() = type.classifier as KClass<*>

internal fun Handler.guards(): Guards {
    val annotations = function.annotations
    val cooldown = annotations.filterIsInstance<Cooldown>().firstOrNull()?.seconds
    return Guards(
        permissions = annotations.filterIsInstance<RequirePermission>().firstOrNull()?.value?.toSet().orEmpty(),
        guildOnly = annotations.any { it is GuildOnly },
        ephemeral = annotations.any { it is Ephemeral },
        cooldown = cooldown?.let { kotlin.time.Duration.parse("${it}s") },
        invokerOnly = annotations.any { it is InvokerOnly },
        botPermissions = annotations.filterIsInstance<RequireBotPermission>().firstOrNull()?.value?.toSet().orEmpty(),
        ownerOnly = annotations.any { it is OwnerOnly },
        roles = annotations.filterIsInstance<RequireRole>().firstOrNull()?.value?.toSet().orEmpty(),
        custom = annotations.filter { it.annotationClass.hasAnnotation<Guard>() },
        confirm = annotations.filterIsInstance<Confirm>().firstOrNull(),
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

internal fun Handler.checkReturnType() {
    val type = function.returnType.classifier
    if (type !in setOf(Unit::class, String::class, OutgoingMessage::class, Embed::class)) {
        throw KiwiException("$name must return Unit, String, OutgoingMessage or Embed")
    }
}

private fun snakeCase(name: String) = name.replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").lowercase()

private fun valueKind(handler: Handler, parameter: KParameter): ValueKind = when (parameter.kClass) {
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
    else -> if (parameter.kClass.java.isEnum) ValueKind.STRING else throw KiwiException(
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
                optionName, meta?.description.orEmpty(), valueKind(handler, parameter),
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
                option.min = range.min.takeIf { it != Long.MIN_VALUE }
                option.max = range.max.takeIf { it != Long.MAX_VALUE }
            }
            parameter.findAnnotation<Length>()?.let { length ->
                if (option.kind != ValueKind.STRING) throw KiwiException("${handler.name}: @Length is for String")
                option.min = length.min.toLong()
                option.max = length.max.toLong()
            }
            parameter.findAnnotation<Choices>()?.let { choices ->
                if (parameter.kClass != String::class) throw KiwiException("${handler.name}: @Choices is for String")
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
        for ((parameter, option) in bindings) {
            if (option == null) {
                arguments[parameter] = context
                continue
            }
            val value = context.options[option.name]
            when {
                value != null -> arguments[parameter] =
                    if (parameter.kClass.java.isEnum) convertValue(value.string("value"), parameter.type)
                    else optionValue(context.interaction, option.kind, value).let {
                        // Discord sends only part of a channel with a command; the cache has the rest.
                        if (channelKinds(parameter.kClass) == null) it
                        else (it as Channel).let { sent -> (context.client.cache?.channel(sent.id) ?: sent).typed }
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
