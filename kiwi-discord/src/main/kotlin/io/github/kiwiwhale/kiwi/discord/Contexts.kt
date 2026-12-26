package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import kotlinx.serialization.json.JsonObject

internal class Interaction(val json: JsonObject) {
    val data: JsonObject = json.obj("data") ?: JsonObject(emptyMap())
    private val memberJson = json.obj("member")
    val user: User = parseUser(memberJson?.obj("user") ?: json.obj("user")!!)
    val member: Member? = memberJson?.let { parseMember(it) }

    fun resolved(kind: String, id: String): JsonObject? = data.obj("resolved")?.obj(kind)?.obj(id)
}

abstract class InteractionContext internal constructor(
    internal val interaction: Interaction,
    internal val responder: Responder,
    val client: DiscordClient,
) {
    val user: User get() = interaction.user
    val member: Member? get() = interaction.member
    val guildId: String? get() = interaction.json.stringOrNull("guild_id")
    val channelId: String? get() = interaction.json.stringOrNull("channel_id")
    val locale: String get() = interaction.json.string("locale")

    suspend fun reply(text: String, ephemeral: Boolean = false) = responder.reply(message {
        content = text
        this.ephemeral = ephemeral
    })

    suspend fun reply(message: OutgoingMessage) = responder.reply(message)

    suspend fun reply(block: MessageBuilder.() -> Unit) = responder.reply(message(block))

    suspend fun followUp(block: MessageBuilder.() -> Unit) = responder.followUp(message(block))

    suspend fun defer(ephemeral: Boolean = responder.ephemeralByDefault) = responder.defer(ephemeral)

    suspend fun deleteReply() = responder.delete()
}

class CommandContext internal constructor(
    interaction: Interaction, responder: Responder, client: DiscordClient,
    val commandName: String,
    internal val options: Map<String, JsonObject>,
) : InteractionContext(interaction, responder, client) {
    internal val bound = HashMap<CommandOption<*>, Any?>()

    @Suppress("UNCHECKED_CAST")
    operator fun <T> get(option: CommandOption<T>): T {
        if (option !in bound) throw KiwiException("Option '${option.name}' belongs to another command")
        return bound[option] as T
    }

    val targetUser: User?
        get() = interaction.data.stringOrNull("target_id")
            ?.let { interaction.resolved("users", it) }?.let(::parseUser)

    val targetMessage: Message?
        get() = interaction.data.stringOrNull("target_id")
            ?.let { interaction.resolved("messages", it) }?.let(::parseMessage)

    suspend fun showModal(id: String, title: String, block: ModalBuilder.() -> Unit) =
        responder.modal(modal(id, title, block))
}

/** Button clicks and select menus. */
class ComponentContext internal constructor(
    interaction: Interaction, responder: Responder, client: DiscordClient,
    private val path: Map<String, String>,
) : InteractionContext(interaction, responder, client) {
    val customId: String get() = interaction.data.string("custom_id")
    val values: List<String> get() = interaction.data.strings("values")
    val message: Message? get() = interaction.json.obj("message")?.let(::parseMessage)
    val users: List<User> get() = values.mapNotNull { interaction.resolved("users", it) }.map(::parseUser)
    val roles: List<Role> get() = values.mapNotNull { interaction.resolved("roles", it) }.map(::parseRole)
    val channels: List<Channel> get() = values.mapNotNull { interaction.resolved("channels", it) }.map(::parseChannel)

    fun path(name: String): String = path[name] ?: throw KiwiException("No {$name} in this component id")

    /** Edits the message the component is on. */
    suspend fun update(block: MessageBuilder.() -> Unit) = responder.update(message(block))

    suspend fun deferUpdate() = responder.deferUpdate()

    suspend fun showModal(id: String, title: String, block: ModalBuilder.() -> Unit) =
        responder.modal(modal(id, title, block))
}

class ModalContext internal constructor(
    interaction: Interaction, responder: Responder, client: DiscordClient,
    private val path: Map<String, String>,
    val fields: Map<String, String>,
) : InteractionContext(interaction, responder, client) {
    val customId: String get() = interaction.data.string("custom_id")

    fun field(id: String): String = fields[id] ?: throw KiwiException("No field '$id' in this modal")

    fun path(name: String): String = path[name] ?: throw KiwiException("No {$name} in this modal id")

    suspend fun update(block: MessageBuilder.() -> Unit) = responder.update(message(block))
}

class AutocompleteContext internal constructor(
    val user: User,
    val guildId: String?,
    val input: String,
    private val values: Map<String, String>,
) {
    /** Another option the user has already filled in. */
    fun option(name: String): String? = values[name]
}

data class Choice(val name: String, val value: String = name)
