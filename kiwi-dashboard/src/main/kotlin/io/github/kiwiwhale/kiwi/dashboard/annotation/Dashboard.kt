package io.github.kiwiwhale.kiwi.dashboard.annotation

/** Settings that server managers can edit in the browser. For a data class used with `settings<T>()`. */
@Target(AnnotationTarget.CLASS)
annotation class Dashboard(val title: String = "")
