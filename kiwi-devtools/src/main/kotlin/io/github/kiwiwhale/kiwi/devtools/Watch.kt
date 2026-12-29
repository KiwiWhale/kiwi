package io.github.kiwiwhale.kiwi.devtools

import java.io.File

/** What the files under [directories] look like now. Two equal snapshots mean nothing changed. */
internal fun snapshot(directories: List<File>): Map<String, Pair<Long, Long>> = directories.flatMap { root ->
    root.walk().filter { it.isFile }.map { it.path to (it.lastModified() to it.length()) }.toList()
}.toMap()

/** Returns once something differs from [before] and the build has stopped writing. */
internal fun awaitChange(
    directories: List<File>, before: Map<String, Pair<Long, Long>>,
    interval: Long = 500, pause: (Long) -> Unit = Thread::sleep,
): Map<String, Pair<Long, Long>> {
    var last = before
    while (true) {
        pause(interval)
        val now = snapshot(directories)
        // Unchanged since the last look, but not since the start.
        if (now == last && now != before && now.keys.any { it.endsWith(".class") }) return now
        last = now
    }
}
