@file:OptIn(ExperimentalContracts::class)

package io.github.kiwiwhale.kiwi.check

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.contract

fun fail(message: String, cause: Throwable? = null): Nothing = throw AssertionError(message, cause)

private fun explain(message: String?, detail: String) = if (message == null) detail else "$message: $detail"

private fun show(value: Any?) = if (value is String) "\"$value\"" else value.toString()

fun <T> assertEquals(expected: T, actual: T, message: String? = null) {
    if (expected != actual) fail(explain(message, "expected ${show(expected)} but was ${show(actual)}"))
}

fun <T> assertNotEquals(unexpected: T, actual: T, message: String? = null) {
    if (unexpected == actual) fail(explain(message, "did not expect ${show(actual)}"))
}

fun assertSame(expected: Any?, actual: Any?, message: String? = null) {
    if (expected !== actual) fail(explain(message, "not the same object: ${show(expected)} and ${show(actual)}"))
}

fun assertTrue(actual: Boolean, message: String? = null) {
    contract { returns() implies actual }
    if (!actual) fail(message ?: "expected true")
}

fun assertFalse(actual: Boolean, message: String? = null) {
    contract { returns() implies !actual }
    if (actual) fail(message ?: "expected false")
}

fun assertNull(actual: Any?, message: String? = null) {
    if (actual != null) fail(explain(message, "expected null but was ${show(actual)}"))
}

fun <T : Any> assertNotNull(actual: T?, message: String? = null): T {
    contract { returns() implies (actual != null) }
    return actual ?: fail(message ?: "expected a value but was null")
}

fun assertContains(text: CharSequence, part: CharSequence, message: String? = null) {
    if (part !in text) fail(explain(message, "${show(part.toString())} is not in ${show(text.toString())}"))
}

fun <T> assertContains(items: Iterable<T>, item: T, message: String? = null) {
    if (item !in items) fail(explain(message, "${show(item)} is not in $items"))
}

/** Runs [block] and returns what it threw, which must be a [T]. */
inline fun <reified T : Throwable> assertFailsWith(block: () -> Unit): T {
    try {
        block()
    } catch (e: Throwable) {
        if (e is T) return e
        fail("expected ${T::class.simpleName} but got $e", e)
    }
    fail("expected ${T::class.simpleName} but nothing was thrown")
}

infix fun <T> T.shouldBe(expected: T) = assertEquals(expected, this)

infix fun <T> T.shouldNotBe(unexpected: T) = assertNotEquals(unexpected, this)

infix fun CharSequence.shouldContain(part: CharSequence) = assertContains(this, part)

infix fun <T> Iterable<T>.shouldContain(item: T) = assertContains(this, item)
