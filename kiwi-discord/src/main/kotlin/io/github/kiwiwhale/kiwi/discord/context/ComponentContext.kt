package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.entity.*
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.strings
import io.github.kiwiwhale.kiwi.discord.message.MessageBuilder
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.message

/** Button clicks and select menus. */
class ComponentContext internal constructor(
    interaction: Interaction, responder: Responder, client: DiscordClient,
    private val path: Map<String, String>,
) : FormContext(interaction, responder, client) {
    val customId: String get() = interaction.data.string("custom_id")
    val values: List<String> get() = interaction.data.strings("values")
    val message: Message? get() = interaction.json.obj("message")?.let(::parseMessage)
    val users: List<User> get() = values.mapNotNull { interaction.resolved("users", it) }.map(::parseUser)
    val roles: List<Role> get() = values.mapNotNull { interaction.resolved("roles", it) }.map(::parseRole)
    val channels: List<Channel> get() = values.mapNotNull { interaction.resolved("channels", it) }.map { parseChannel(it) }

    fun path(name: String): String = path[name] ?: throw KiwiException("No {$name} in this component id")

    /** Edits the message the component is on. */
    suspend fun update(block: MessageBuilder.() -> Unit) = responder.update(message(block))

    /**
     * Shows [view] in place of the message when that is one only this user sees, and answers with it
     * otherwise. For pages that open from a public message and then turn in private.
     */
    suspend fun updateOrReply(view: OutgoingMessage) {
        if (message?.isEphemeral == true) responder.update(view) else reply(view)
    }

    suspend fun updateOrReply(block: MessageBuilder.() -> Unit) = updateOrReply(message(block))

    suspend fun deferUpdate() = responder.deferUpdate()
}
