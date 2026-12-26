package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.Translations
import kotlinx.serialization.json.JsonObject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class Interaction(
    val json: JsonObject, val clicks: Waiters<ComponentContext> = Waiters(),
    val submits: Waiters<ModalContext> = Waiters(),
) {
    val id: String = json.string("id")
    val data: JsonObject = json.obj("data") ?: JsonObject(emptyMap())
    private val memberJson = json.obj("member")
    val user: User = parseUser(memberJson?.obj("user") ?: json.obj("user")!!)
    val guildId: String? = json.stringOrNull("guild_id")
    val member: Member? = memberJson?.let { parseMember(it, guildId = guildId) }

    /** Who started the interaction behind this message. Discord fills it in, unlike anything a custom_id carries. */
    val invokerId: String?
        get() = json.obj("message")?.obj("interaction_metadata")?.obj("user")?.stringOrNull("id")

    fun resolved(kind: String, id: String): JsonObject? = data.obj("resolved")?.obj(kind)?.obj(id)
}

abstract class InteractionContext internal constructor(
    internal val interaction: Interaction,
    internal val responder: Responder,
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

private suspend fun awaitModalFrom(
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

    /** The thread or forum post this was used in, or null somewhere else. */
    suspend fun thread(): ThreadChannel? = channelId?.let { lookUp(it).typed as? ThreadChannel }

    suspend fun showModal(id: String, title: String, block: ModalBuilder.() -> Unit) =
        responder.modal(modal(id, title, block))

    /**
     * Shows a modal and waits for it, without a `@Modal` function. Reply with the returned context.
     * null if it wasn't sent in time: Discord says nothing when someone closes a modal.
     */
    suspend fun awaitModal(title: String, timeout: Duration = 10.minutes, block: ModalBuilder.() -> Unit): ModalContext? =
        awaitModalFrom(interaction, responder, title, timeout, block)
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
}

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

class AutocompleteContext internal constructor(
    val user: User,
    val guildId: String?,
    val input: String,
    private val values: Map<String, String>,
    val locale: String?,
    private val translations: Translations,
) {
    fun t(key: String, vararg values: Pair<String, Any?>): String = translations.get(key, locale, *values)

    /** Another option the user has already filled in. */
    fun option(name: String): String? = values[name]
}

data class Choice(val name: String, val value: String = name)
