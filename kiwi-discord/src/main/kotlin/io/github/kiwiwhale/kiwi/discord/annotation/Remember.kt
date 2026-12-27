package io.github.kiwiwhale.kiwi.discord.annotation

/**
 * Fills a form with what this user sent last time. On a class it covers every input that can be
 * typed or ticked, on a property just that one. Menus of users, roles, channels and files start empty.
 */
@Target(AnnotationTarget.CLASS, AnnotationTarget.VALUE_PARAMETER)
annotation class Remember
