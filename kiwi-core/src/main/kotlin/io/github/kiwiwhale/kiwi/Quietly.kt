package io.github.kiwiwhale.kiwi

import io.github.kiwiwhale.kiwi.log.Log
import kotlin.coroutines.cancellation.CancellationException

private val log = Log("kiwi")

/**
 * Runs something whose failure should not stop what comes after: the failure is logged and null
 * returned. [what] names it in the log.
 */
inline fun <T> quietly(what: String = "Ignored", block: () -> T): T? =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        reportQuietly(what, e)
        null
    }

@PublishedApi
internal fun reportQuietly(what: String, failure: Exception) =
    log.warn("$what: ${failure.message ?: failure.javaClass.simpleName}")
