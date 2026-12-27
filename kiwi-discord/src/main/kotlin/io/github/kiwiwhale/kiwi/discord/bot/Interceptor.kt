package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.discord.context.InteractionContext
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import java.util.*

typealias Interceptor = suspend (InteractionContext, proceed: suspend () -> Any?) -> Any?
