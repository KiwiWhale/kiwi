package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.discord.context.InteractionContext

typealias Interceptor = suspend (InteractionContext, proceed: suspend () -> Any?) -> Any?
