package io.github.kiwiwhale.kiwi.discord.annotation

import io.github.kiwiwhale.kiwi.annotation.HandlerAnnotation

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

/** Also lets people add the command to their own account and use it anywhere. Global commands only. */
@Target(AnnotationTarget.FUNCTION)
annotation class UserInstall

/** Replies and automatic defers are visible only to the caller. */
@Target(AnnotationTarget.FUNCTION)
annotation class Ephemeral

/**
 * A chat command such as `!ping`. Words after the name fill the parameters in order, and a last
 * String parameter takes the rest of the message. Needs the MESSAGE_CONTENT intent.
 */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class TextCommand(val name: String)
