package io.github.kiwiwhale.kiwi.discord

import kotlin.reflect.KClass

/** Only members with one of these roles, given by id or name. Administrators always pass. */
@Target(AnnotationTarget.FUNCTION)
annotation class RequireRole(vararg val value: String)

/** Asks the caller with buttons before a command runs, and does nothing unless they agree. */
@Target(AnnotationTarget.FUNCTION)
annotation class Confirm(val question: String, val yes: String = "Confirm", val no: String = "Cancel")

/** Turns an annotation of yours into a rule for handlers, decided by [check], which is a `@Component`. */
@Target(AnnotationTarget.ANNOTATION_CLASS)
annotation class Guard(val check: KClass<out GuardCheck<*>>)

interface GuardCheck<A : Annotation> {
    /** Why this caller may not continue, or null to let them. [annotation] is the one on the handler. */
    suspend fun refuse(context: CallContext, annotation: A): String?
}
