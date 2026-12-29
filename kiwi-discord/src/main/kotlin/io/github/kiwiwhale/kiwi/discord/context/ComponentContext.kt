package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.entity.*
import io.github.kiwiwhale.kiwi.discord.form.askForm
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.strings
import io.github.kiwiwhale.kiwi.discord.message.MessageBuilder
import io.github.kiwiwhale.kiwi.discord.message.ModalBuilder
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.discord.message.modal
import kotlin.reflect.KClass
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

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
    val channels: List<Channel> get() = values.mapNotNull { interaction.resolved("channels", it) }.map { parseChannel(it) }

    fun path(name: String): String = path[name] ?: throw KiwiException("No {$name} in this component id")

    /** Edits the message the component is on. */
    suspend fun update(block: MessageBuilder.() -> Unit) = responder.update(message(block))

    suspend fun deferUpdate() = responder.deferUpdate()

    suspend fun showModal(id: String, title: String, block: ModalBuilder.() -> Unit) =
        responder.modal(modal(id, title, block))

    /**
     * Shows a modal and waits for it, without a `@Modal` function. Reply with the returned context.
     * null if it wasn't sent in time: Discord says nothing when someone closes a modal.
     */
    suspend fun awaitModal(title: String, timeout: Duration = 10.minutes, block: ModalBuilder.() -> Unit): ModalContext? =
        awaitModalFrom(interaction, responder, title, timeout, block)

    /**
     * Shows [T] as a modal, one input for each constructor property, and returns what was typed.
     * Replies after this answer the modal. null if it wasn't sent in time or a value didn't fit,
     * in which case the user has been told. See `@Field`, `@Range` and `@Length`.
     */
    suspend inline fun <reified T : Any> form(title: String, initial: T? = null, timeout: Duration = 10.minutes): T? =
        form(T::class, title, initial, timeout)

    suspend fun <T : Any> form(type: KClass<T>, title: String, initial: T? = null, timeout: Duration = 10.minutes): T? =
        askForm(type, title, initial, timeout)

    /**
     * Opens this server's settings in a form, filled with what is saved, and saves what comes back.
     * null when nothing was saved. Guard the command with `@RequirePermission`.
     */
    suspend inline fun <reified T : Any> editSettings(title: String = "Settings", timeout: Duration = 10.minutes): T? =
        editSettings(T::class, title, timeout)

    suspend fun <T : Any> editSettings(type: KClass<T>, title: String = "Settings", timeout: Duration = 10.minutes): T? {
        val guild = guildId ?: throw KiwiException("Settings can only be changed in a server")
        val edited = form(type, title, settings(type), timeout) ?: return null
        return client.guildSettings.update(type, guild) { edited }
    }
}
