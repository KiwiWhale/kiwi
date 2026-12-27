package io.github.kiwiwhale.kiwi.discord.annotation

import io.github.kiwiwhale.kiwi.annotation.HandlerAnnotation

/**
 * A menu whose choices are read when the form opens. Put it on a function that returns the choices,
 * and on the `String` property of a form that picks one. The function may take a `User` and a `Member?`.
 */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.VALUE_PARAMETER)
annotation class Options(val name: String)
