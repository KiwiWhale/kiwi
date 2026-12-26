package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.HandlerAnnotation

/** Slash command. Use spaces for subcommands: "tag add". */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Command(val name: String, val description: String = "No description")

@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class UserCommand(val name: String)

@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class MessageCommand(val name: String)

/** Button click. `{name}` parts of [id] are passed to parameters of the same name. */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Button(val id: String)

@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Select(val id: String)

@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Modal(val id: String)

@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Autocomplete(val command: String, val option: String)

@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Subscribe

/**
 * Runs for every new post in a forum: the function takes a [ThreadChannel].
 * Name forums by name or id, or none for all of them. The bot's own posts are skipped.
 */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Post(vararg val forum: String)

/**
 * Answers when a command, component or modal handler throws. Takes the exception and, if wanted,
 * the context. The most specific exception type wins. A returned text, embed or message is
 * sent privately.
 */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class ExceptionHandler

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Option(val description: String = "", val name: String = "")

/**
 * The name and description shown to users of another language, on a command or one of its options.
 * [locale] is a Discord locale such as "ko" or "ja". For subcommands, [name] renames the last word.
 */
@Repeatable
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.VALUE_PARAMETER)
annotation class Localized(val locale: String, val name: String = "", val description: String = "")

/** Also lets people add the command to their own account and use it anywhere. Global commands only. */
@Target(AnnotationTarget.FUNCTION)
annotation class UserInstall

/** Limits which channels a Channel option offers. */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class ChannelTypes(vararg val value: ChannelType)

/** Bounds for a number option. */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Range(val min: Long = Long.MIN_VALUE, val max: Long = Long.MAX_VALUE)

/** Length limits for a String option. */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Length(val min: Int = 0, val max: Int = 6000)

/** The values a user can pick for a String option. */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Choices(vararg val value: String)

@Target(AnnotationTarget.FUNCTION)
annotation class RequirePermission(vararg val value: Permission)

@Target(AnnotationTarget.FUNCTION)
annotation class GuildOnly

/** Replies and automatic defers are visible only to the caller. */
@Target(AnnotationTarget.FUNCTION)
annotation class Ephemeral

/** Only the person whose interaction created the message may use this button or select menu. */
@Target(AnnotationTarget.FUNCTION)
annotation class InvokerOnly

/** Permissions the bot itself needs in the channel. Also added to the invite link. */
@Target(AnnotationTarget.FUNCTION)
annotation class RequireBotPermission(vararg val value: Permission)

/** Only the users in `discord.owners`. */
@Target(AnnotationTarget.FUNCTION)
annotation class OwnerOnly

/** Per user. */
@Target(AnnotationTarget.FUNCTION)
annotation class Cooldown(val seconds: Int)
