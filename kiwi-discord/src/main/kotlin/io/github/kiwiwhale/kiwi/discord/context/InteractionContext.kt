package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.action.delete
import io.github.kiwiwhale.kiwi.discord.action.edit
import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.action.reply
import io.github.kiwiwhale.kiwi.discord.action.send
import io.github.kiwiwhale.kiwi.discord.annotation.Confirm
import io.github.kiwiwhale.kiwi.discord.bot.Discord
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.interaction.Waiters
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.message.ButtonStyle
import io.github.kiwiwhale.kiwi.discord.message.Embed
import io.github.kiwiwhale.kiwi.discord.message.MessageBuilder
import io.github.kiwiwhale.kiwi.discord.message.ModalBuilder
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.embed
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.discord.message.modal
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

abstract class InteractionContext internal constructor(
    internal val interaction: Interaction,
    internal var responder: Responder,
    override val client: DiscordClient,
) : CallContext {
    override val user: User get() = interaction.user
    override val member: Member? get() = interaction.member
    override val guildId: String? get() = interaction.json.stringOrNull("guild_id")
    override val channelId: String? get() = interaction.json.stringOrNull("channel_id")
    val locale: String get() = interaction.json.string("locale")

    /** A text from the lang files in this user's language, with each `{name}` filled in. */
    override fun t(key: String, vararg values: Pair<String, Any?>): String =
        client.translations.get(key, interaction.json.stringOrNull("locale"), *values)

    suspend fun reply(text: String, ephemeral: Boolean = false) = responder.reply(message {
        content = text
        this.ephemeral = ephemeral
    })

    suspend fun reply(message: OutgoingMessage) = responder.reply(message)

    suspend fun reply(block: MessageBuilder.() -> Unit) = responder.reply(message(block))

    suspend fun followUp(block: MessageBuilder.() -> Unit) = responder.followUp(message(block))

    suspend fun defer(ephemeral: Boolean = responder.ephemeralByDefault) = responder.defer(ephemeral)

    /** Changes the first reply. */
    suspend fun edit(block: MessageBuilder.() -> Unit) = responder.edit(message(block))

    suspend fun deleteReply() = responder.delete()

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
     * Asks to pick one of [options], with buttons for up to five and a menu for up to 25.
     * null when not answered in time.
     */
    suspend fun choose(
        question: String, vararg options: String, timeout: Duration = 1.minutes, ephemeral: Boolean = false,
    ): String? {
        if (options.size !in 1..25) throw KiwiException("choose takes 1 to 25 options")
        val id = "kiwi:${interaction.id}:choose"
        val ids = if (options.size <= 5) options.indices.map { "$id:$it" }.toSet() else setOf(id)
        val pending = expect(ids)
        val path = try {
            responder.send(message {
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
            responder.edit(message { content = question }, path)
            return null
        }
        val picked = options[(click.values.firstOrNull() ?: click.customId.substringAfterLast(':')).toInt()]
        click.update { content = "$question **$picked**" }
        return picked
    }

    /** Asks with two buttons. False when cancelled or not answered in time. */
    suspend fun confirm(
        question: String, yes: String = "Confirm", no: String = "Cancel",
        style: ButtonStyle = ButtonStyle.DANGER, timeout: Duration = 30.seconds, ephemeral: Boolean = false,
    ): Boolean {
        val accept = "kiwi:${interaction.id}:yes"
        val pending = expect(setOf(accept, "kiwi:${interaction.id}:no"))
        val path = try {
            responder.send(message {
                content = question
                this.ephemeral = ephemeral
                row {
                    button(accept, yes, style)
                    button("kiwi:${interaction.id}:no", no, ButtonStyle.SECONDARY)
                }
            })
        } catch (e: Throwable) {
            pending.cancel()
            throw e
        }
        val click = pending.await(timeout)
        if (click == null) responder.edit(message { content = question }, path)
        else click.update { content = question }
        return click?.customId == accept
    }

    /** Shows one embed at a time with previous and next buttons. Returns once the buttons expire. */
    suspend fun paginate(pages: List<Embed>, timeout: Duration = 2.minutes, ephemeral: Boolean = false) {
        if (pages.isEmpty()) throw KiwiException("paginate needs at least one page")
        if (timeout > 14.minutes) throw KiwiException("Discord only allows edits for 15 minutes")
        val previous = "kiwi:${interaction.id}:previous"
        val next = "kiwi:${interaction.id}:next"
        var index = 0
        fun page(buttons: Boolean) = message {
            embed(pages[index])
            this.ephemeral = ephemeral
            if (buttons && pages.size > 1) row {
                button(previous, "◀", ButtonStyle.SECONDARY, disabled = index == 0)
                button("kiwi:${interaction.id}:page", "${index + 1} / ${pages.size}", ButtonStyle.SECONDARY, true)
                button(next, "▶", ButtonStyle.SECONDARY, disabled = index == pages.lastIndex)
            }
        }
        var pending = expect(setOf(previous, next))
        val path = try {
            responder.send(page(true))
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
        responder.edit(page(false), path)
    }

    private fun expect(ids: Set<String>): Waiters<ComponentContext>.Pending {
        val userId = user.id
        val channel = channelId
        return interaction.clicks.expect { it.customId in ids && it.user.id == userId && it.channelId == channel }
    }
}

internal suspend fun awaitModalFrom(
    interaction: Interaction, responder: Responder, title: String, timeout: Duration,
    block: ModalBuilder.() -> Unit,
): ModalContext? {
    val id = "kiwi:${interaction.id}:modal"
    val userId = interaction.user.id
    val pending = interaction.submits.expect { it.customId == id && it.user.id == userId }
    try {
        responder.modal(modal(id, title, block))
    } catch (e: Throwable) {
        pending.cancel()
        throw e
    }
    return pending.await(timeout)
}
