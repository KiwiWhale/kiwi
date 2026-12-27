package io.github.kiwiwhale.kiwi.discord.guard

import io.github.kiwiwhale.kiwi.discord.context.CallContext

interface GuardCheck<A : Annotation> {
    /** Why this caller may not continue, or null to let them. [annotation] is the one on the handler. */
    suspend fun refuse(context: CallContext, annotation: A): String?
}
