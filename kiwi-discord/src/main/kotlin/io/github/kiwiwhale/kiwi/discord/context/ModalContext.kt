package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.entity.Attachment
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Role
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.entity.parseAttachment
import io.github.kiwiwhale.kiwi.discord.entity.parseChannel
import io.github.kiwiwhale.kiwi.discord.entity.parseRole
import io.github.kiwiwhale.kiwi.discord.entity.parseUser
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.message.MessageBuilder
import io.github.kiwiwhale.kiwi.discord.message.message

class ModalContext internal constructor(
    interaction: Interaction, responder: Responder, client: DiscordClient,
    private val path: Map<String, String>,
    private val answers: Map<String, List<String>>,
) : InteractionContext(interaction, responder, client) {
    val customId: String get() = interaction.data.string("custom_id")

    /** Every field as text. A field with several answers joins them with commas. */
    val fields: Map<String, String> get() = answers.mapValues { it.value.joinToString(",") }

    fun field(id: String): String = fields[id] ?: throw KiwiException("No field '$id' in this modal")

    /** The picks of a select menu or checkbox group. */
    fun values(id: String): List<String> = answers[id].orEmpty()

    /** Whether a checkbox was ticked. */
    fun checked(id: String): Boolean = answers[id]?.singleOrNull() == "true"

    fun files(id: String): List<Attachment> = resolved(id, "attachments").map(::parseAttachment)

    fun users(id: String): List<User> = resolved(id, "users").map(::parseUser)

    fun roles(id: String): List<Role> = resolved(id, "roles").map(::parseRole)

    fun channels(id: String): List<Channel> = resolved(id, "channels").map { parseChannel(it, interaction.guildId) }

    fun path(name: String): String = path[name] ?: throw KiwiException("No {$name} in this modal id")

    private fun resolved(id: String, kind: String) = values(id).mapNotNull { interaction.resolved(kind, it) }

    suspend fun update(block: MessageBuilder.() -> Unit) = responder.update(message(block))
}
