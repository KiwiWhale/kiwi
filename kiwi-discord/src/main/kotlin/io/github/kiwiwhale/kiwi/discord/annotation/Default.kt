package io.github.kiwiwhale.kiwi.discord.annotation

/**
 * What a text input of a form is filled with when it opens. `{name}` is the user's name in this server,
 * `{username}` the account name and `{id}` the user's id.
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
annotation class Default(val value: String)
