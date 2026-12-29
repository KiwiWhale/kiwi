package io.github.kiwiwhale.kiwi.check.annotation

/** A test. The function may be `suspend` and takes no parameters. */
@Target(AnnotationTarget.FUNCTION)
annotation class Test

/** Runs before each test of its class. */
@Target(AnnotationTarget.FUNCTION)
annotation class Setup

/** Runs after each test of its class, also after a failed one. */
@Target(AnnotationTarget.FUNCTION)
annotation class Cleanup

/** Leaves a test out. */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
annotation class Skip(val reason: String = "")
