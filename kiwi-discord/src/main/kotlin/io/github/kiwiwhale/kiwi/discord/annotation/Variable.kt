package io.github.kiwiwhale.kiwi.discord.annotation

import io.github.kiwiwhale.kiwi.annotation.HandlerAnnotation

/**
 * A value of your own that texts can name as `{name}`. The function may take a `User` and a `Member?`.
 * It works in `@Placeholder`, `@Default`, form titles, `translate` and `fill`.
 */
@HandlerAnnotation
@Target(AnnotationTarget.FUNCTION)
annotation class Variable(val name: String)
