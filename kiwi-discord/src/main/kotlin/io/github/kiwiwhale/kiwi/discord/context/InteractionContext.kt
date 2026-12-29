package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.interaction.Waiters
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.message.*
import kotlin.time.Duration

abstract class InteractionContext internal constructor(
    internal val interaction: Interaction,
    internal var responder: Responder,
    override val client: DiscordClient,
) : ChatContext() {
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

    override val dialogId: String get() = interaction.id
    override val clicks: Waiters<ComponentContext> get() = interaction.clicks

    override suspend fun post(message: OutgoingMessage): suspend (OutgoingMessage) -> Unit {
        val path = responder.send(message)
        return { responder.edit(it, path) }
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
