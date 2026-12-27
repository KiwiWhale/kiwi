package io.github.kiwiwhale.kiwi.discord.client

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Fetches one page at a time, only as far as the flow is collected. [fetch] returns the next cursor. */
internal fun <T> paged(start: String?, fetch: suspend (String?) -> Pair<List<T>, String?>): Flow<T> = flow {
    var cursor = start
    do {
        val [items, next] = fetch(cursor)
        items.forEach { emit(it) }
        cursor = next
    } while (next != null)
}
