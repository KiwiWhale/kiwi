package io.github.kiwiwhale.kiwi.check

/** Tests written as blocks. Keep it in a top-level `val` for the runner to find it. */
class Suite internal constructor(val name: String) {
    internal class Case(val name: String, val skip: Boolean, val body: suspend () -> Unit)

    internal val cases = ArrayList<Case>()
    internal val setups = ArrayList<suspend () -> Unit>()
    internal val cleanups = ArrayList<suspend () -> Unit>()

    fun test(name: String, body: suspend () -> Unit) {
        cases += Case(name, false, body)
    }

    /** A test that is left out for now. */
    fun skip(name: String, body: suspend () -> Unit) {
        cases += Case(name, true, body)
    }

    fun setup(body: suspend () -> Unit) {
        setups += body
    }

    fun cleanup(body: suspend () -> Unit) {
        cleanups += body
    }
}

fun tests(name: String, build: Suite.() -> Unit): Suite = Suite(name).apply(build)
