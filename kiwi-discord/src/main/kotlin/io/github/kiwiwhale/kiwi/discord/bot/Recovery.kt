package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.action.reply
import io.github.kiwiwhale.kiwi.discord.action.send
import io.github.kiwiwhale.kiwi.discord.command.ErrorHandler
import io.github.kiwiwhale.kiwi.discord.context.CallContext
import io.github.kiwiwhale.kiwi.discord.context.InteractionContext
import io.github.kiwiwhale.kiwi.discord.context.Replies
import io.github.kiwiwhale.kiwi.discord.context.TextContext
import io.github.kiwiwhale.kiwi.discord.context.toMessage
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.log.Log
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.reflect.KClass

/** Turns a failed handler into an answer, through `@ExceptionHandler` functions where there are some. */
internal class Recovery(private val replies: Replies) {
    private val log = Log("kiwi.discord")
    val handlers = ArrayList<ErrorHandler>()
    var listener: (suspend (InteractionContext, Throwable) -> Unit)? = null

    suspend fun recover(context: CallContext, error: Exception) {
        val handler = handlers.filter { it.accepts(context, error) }.minByOrNull { distance(error, it.type) }
        // An error someone wrote a handler for is expected, so it gets no stack trace.
        if (handler == null) log.error("Handler failed", error)
        else log.warn("${handler.name} handles ${error::class.simpleName}: ${error.message}")

        val interaction = (context as? InteractionContext)?.interaction
        val fallback = replies.find(interaction, "error") ?: replies.messages.error
        // How an answer reaches the caller, and how many have so far.
        val send: suspend (OutgoingMessage) -> Unit
        var delivered = { 0 }
        if (context is InteractionContext) {
            send = { context.responder.fail(it) }
            delivered = { context.responder.delivered }
        } else {
            send = { (context as TextContext).reply(it) }
        }
        try {
            if (context is InteractionContext) listener?.invoke(context, error)
            if (handler == null) return send(message { content = fallback })
            val before = delivered()
            val answer = toMessage(handler.handle(context, error))
            when {
                answer != null -> send(answer)
                context is InteractionContext && delivered() == before -> send(message { content = fallback })
            }
        } catch (again: Exception) {
            currentCoroutineContext().ensureActive()
            log.error("Could not report the failure", again)
            if (handler != null) runCatching { send(message { content = fallback }) }
        }
    }

    // Steps up the class hierarchy from the error to the handled type.
    private fun distance(error: Throwable, type: KClass<*>): Int {
        var current: Class<*> = error.javaClass
        var steps = 0
        while (current != type.java) {
            current = current.superclass ?: return Int.MAX_VALUE
            steps++
        }
        return steps
    }
}
