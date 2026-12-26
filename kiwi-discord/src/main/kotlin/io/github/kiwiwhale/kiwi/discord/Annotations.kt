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

@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Option(val description: String = "", val name: String = "")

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

/** Per user. */
@Target(AnnotationTarget.FUNCTION)
annotation class Cooldown(val seconds: Int)
