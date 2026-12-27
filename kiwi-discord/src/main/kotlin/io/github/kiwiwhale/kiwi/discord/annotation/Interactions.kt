package io.github.kiwiwhale.kiwi.discord.annotation

import io.github.kiwiwhale.kiwi.annotation.HandlerAnnotation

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
