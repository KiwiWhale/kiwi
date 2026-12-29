package io.github.kiwiwhale.kiwi

/** Lets a development tool run `main` again after the code changes. `kiwi-devtools` is one. */
interface Restarter {
    /** Runs `main` over and over and returns true, or returns false to start as usual. */
    fun supervise(): Boolean

    /** Whether this thread runs a `main` that [supervise] started. */
    val supervised: Boolean

    /** True from the second run on, when the banner would only be noise. */
    val restarted: Boolean

    /** The application that has to stop before the next run. */
    fun attach(application: Application)
}
