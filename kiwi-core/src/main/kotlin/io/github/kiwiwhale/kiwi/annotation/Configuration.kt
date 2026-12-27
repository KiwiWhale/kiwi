package io.github.kiwiwhale.kiwi.annotation

@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
annotation class Primary

/** A function on a component whose result becomes injectable. Its parameters are injected. */
@Target(AnnotationTarget.FUNCTION)
annotation class Bean

/** Loads a component or bean only under one of these profiles. `"!prod"` means every other one. */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
annotation class Profile(vararg val value: String)

/** Binds `prefix.*` configuration keys to the primary constructor. */
@Target(AnnotationTarget.CLASS)
annotation class Config(val prefix: String)
