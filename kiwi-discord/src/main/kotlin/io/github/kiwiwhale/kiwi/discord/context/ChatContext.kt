package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.discord.entity.Intent
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.form.enumTitle
import io.github.kiwiwhale.kiwi.discord.interaction.Waiters
import io.github.kiwiwhale.kiwi.discord.message.ButtonStyle
import io.github.kiwiwhale.kiwi.discord.message.Embed
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.message
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** What slash commands, components, modals and `!` commands all can do: ask, and wait for the answer. */
abstract class ChatContext internal constructor() : CallContext {
    /** Sets the ids of one use's buttons apart from another's. */
    internal abstract val dialogId: String
    internal abstract val clicks: Waiters<ComponentContext>

    /** Sends [message] and returns how to change it later. */
    internal abstract suspend fun post(message: OutgoingMessage): suspend (OutgoingMessage) -> Unit

    /**
     * Runs [send], then waits for this user to use one of [ids]. Returns null on timeout.
     * Put something unique in the ids if the command can run twice at once.
     */
    suspend fun awaitComponent(
        vararg ids: String, timeout: Duration = 1.minutes, send: suspend () -> Unit,
    ): ComponentContext? {
        val pending = expect(ids.toSet())
        try {
            send()
        } catch (e: Throwable) {
            pending.cancel()
            throw e
        }
        return pending.await(timeout)
    }

    /**
     * Sends [question] and waits for this user's next message in the channel. null when not answered in time.
     * In a server this needs the GUILD_MESSAGES and MESSAGE_CONTENT intents.
     */
    suspend fun ask(question: String, timeout: Duration = 1.minutes): String? {
        val channel = channelId ?: throw KiwiException("There is no channel to ask in")
        val wanted = if (guildId == null) emptyList() else listOf(Intent.GUILD_MESSAGES, Intent.MESSAGE_CONTENT)
        val missing = wanted.filter { it !in client.intents }
        if (missing.isNotEmpty()) throw KiwiException("ask needs these intents: ${missing.joinToString()}")
        val userId = user.id
        // Registered first, so that a quick answer isn't missed.
        val answer = client.channelReplies.expect { it.channelId == channel && it.author?.id == userId }
        try {
            post(message { content = question })
        } catch (e: Throwable) {
            answer.cancel()
            throw e
        }
        return answer.await(timeout)?.content
    }

    /**
     * Asks until [parse] accepts the answer, up to [tries] times, showing [retry] after a wrong one.
     * `ask("How old are you?", retry = "A number, please.") { it.toIntOrNull() }`
     */
    suspend fun <T : Any> ask(
        question: String, retry: String = question, tries: Int = 3, timeout: Duration = 1.minutes,
        parse: (String) -> T?,
    ): T? {
        var prompt = question
        repeat(tries) {
            parse(ask(prompt, timeout) ?: return null)?.let { return it }
            prompt = retry
        }
        return null
    }

    /**
     * Asks to pick one of [options], with buttons for up to five and a menu for up to 25.
     * null when not answered in time.
     */
    suspend fun choose(
        question: String, vararg options: String, timeout: Duration = 1.minutes, ephemeral: Boolean = false,
    ): String? {
        if (options.size !in 1..25) throw KiwiException("choose takes 1 to 25 options")
        val id = "kiwi:$dialogId:choose"
        val ids = if (options.size <= 5) options.indices.map { "$id:$it" }.toSet() else setOf(id)
        val pending = expect(ids)
        val change = try {
            post(message {
                content = question
                this.ephemeral = ephemeral
                if (options.size <= 5) row {
                    options.forEachIndexed { index, label -> button("$id:$index", label, ButtonStyle.SECONDARY) }
                } else stringSelect(id) {
                    options.forEachIndexed { index, label -> option(label, "$index") }
                }
            })
        } catch (e: Throwable) {
            pending.cancel()
            throw e
        }
        val click = pending.await(timeout)
        if (click == null) {
            change(message { content = question })
            return null
        }
        val picked = options[(click.values.firstOrNull() ?: click.customId.substringAfterLast(':')).toInt()]
        click.update { content = "$question **$picked**" }
        return picked
    }

    /** Asks to pick a value of [E], such as `choose<Color>("Which one?")`. null when not answered in time. */
    suspend inline fun <reified E : Enum<E>> choose(
        question: String, timeout: Duration = 1.minutes, ephemeral: Boolean = false,
    ): E? {
        val values = enumValues<E>()
        val labels = values.map { enumTitle(it) }
        val picked = choose(question, *labels.toTypedArray(), timeout = timeout, ephemeral = ephemeral)
        return picked?.let { values[labels.indexOf(it)] }
    }

    /** Asks with two buttons. False when cancelled or not answered in time. */
    suspend fun confirm(
        question: String, yes: String = "Confirm", no: String = "Cancel",
        style: ButtonStyle = ButtonStyle.DANGER, timeout: Duration = 30.seconds, ephemeral: Boolean = false,
    ): Boolean {
        val accept = "kiwi:$dialogId:yes"
        val pending = expect(setOf(accept, "kiwi:$dialogId:no"))
        val change = try {
            post(message {
                content = question
                this.ephemeral = ephemeral
                row {
                    button(accept, yes, style)
                    button("kiwi:$dialogId:no", no, ButtonStyle.SECONDARY)
                }
            })
        } catch (e: Throwable) {
            pending.cancel()
            throw e
        }
        val click = pending.await(timeout)
        if (click == null) change(message { content = question })
        else click.update { content = question }
        return click?.customId == accept
    }

    /** Shows one embed at a time with previous and next buttons. Returns once the buttons expire. */
    suspend fun paginate(pages: List<Embed>, timeout: Duration = 2.minutes, ephemeral: Boolean = false) {
        if (pages.isEmpty()) throw KiwiException("paginate needs at least one page")
        if (timeout > 14.minutes) throw KiwiException("Discord only allows edits for 15 minutes")
        val previous = "kiwi:$dialogId:previous"
        val next = "kiwi:$dialogId:next"
        var index = 0
        fun page(buttons: Boolean) = message {
            embed(pages[index])
            this.ephemeral = ephemeral
            if (buttons && pages.size > 1) row {
                button(previous, "◀", ButtonStyle.SECONDARY, disabled = index == 0)
                button("kiwi:$dialogId:page", "${index + 1} / ${pages.size}", ButtonStyle.SECONDARY, true)
                button(next, "▶", ButtonStyle.SECONDARY, disabled = index == pages.lastIndex)
            }
        }
        var pending = expect(setOf(previous, next))
        val change = try {
            post(page(true))
        } catch (e: Throwable) {
            pending.cancel()
            throw e
        }
        if (pages.size == 1) return pending.cancel()
        while (true) {
            val click = pending.await(timeout) ?: break
            index = (index + if (click.customId == next) 1 else -1).coerceIn(0, pages.lastIndex)
            pending = expect(setOf(previous, next))
            click.responder.update(page(true))
        }
        change(page(false))
    }

    private fun expect(ids: Set<String>): Waiters<ComponentContext>.Pending {
        val userId = user.id
        val channel = channelId
        return clicks.expect { it.customId in ids && it.user.id == userId && it.channelId == channel }
    }
}
