package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.form.askForm
import io.github.kiwiwhale.kiwi.discord.message.ModalBuilder
import io.github.kiwiwhale.kiwi.discord.message.modal
import kotlin.reflect.KClass
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** A slash command or a component: the two that can open a modal. */
abstract class FormContext internal constructor(
    interaction: Interaction, responder: Responder, client: DiscordClient,
) : InteractionContext(interaction, responder, client) {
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
    suspend inline fun <reified T : Any> editSettings(title: String? = null, timeout: Duration = 10.minutes): T? =
        editSettings(T::class, title, timeout)

    suspend fun <T : Any> editSettings(type: KClass<T>, title: String? = null, timeout: Duration = 10.minutes): T? {
        val guild = guildId ?: throw KiwiException("Settings can only be changed in a server")
        val heading = title ?: client.translations.find("kiwi.settings", locale) ?: if (locale == "ko") "설정" else "Settings"
        val edited = form(type, heading, settings(type), timeout) ?: return null
        return client.guildSettings.update(type, guild) { edited }
    }
}
