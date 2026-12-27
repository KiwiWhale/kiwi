package io.github.kiwiwhale.kiwi.discord.annotation

import io.github.kiwiwhale.kiwi.annotation.HandlerAnnotation

@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Subscribe

/**
 * Runs for every new post in a forum: the function takes a [io.github.kiwiwhale.kiwi.discord.channel.ThreadChannel].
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
