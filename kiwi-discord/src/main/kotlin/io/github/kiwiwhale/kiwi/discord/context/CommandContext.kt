package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.channel.ThreadChannel
import io.github.kiwiwhale.kiwi.discord.channel.lookUp
import io.github.kiwiwhale.kiwi.discord.channel.typed
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.command.CommandOption
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.entity.parseMessage
import io.github.kiwiwhale.kiwi.discord.entity.parseUser
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.serialization.json.JsonObject

class CommandContext internal constructor(
    interaction: Interaction, responder: Responder, client: DiscordClient,
    val commandName: String,
    internal val options: Map<String, JsonObject>,
) : FormContext(interaction, responder, client) {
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

    /** The thread or forum post this was used in, or null somewhere else. */
    suspend fun thread(): ThreadChannel? = channelId?.let { lookUp(it).typed as? ThreadChannel }
}
