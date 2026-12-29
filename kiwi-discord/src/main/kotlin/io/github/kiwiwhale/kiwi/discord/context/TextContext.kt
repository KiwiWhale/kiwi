package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.interaction.Waiters
import io.github.kiwiwhale.kiwi.discord.message.MessageBuilder
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.i18n.Translations

class TextContext internal constructor(
    val message: Message,
    override val member: Member?,
    override val client: DiscordClient,
    private val translations: Translations,
    override val clicks: Waiters<ComponentContext>,
) : ChatContext() {
    override val user: User get() = message.author!!
    override val guildId: String? get() = message.guildId
    override val channelId: String get() = message.channelId

    suspend fun reply(text: String): Message = client.reply(message, text)

    suspend fun reply(message: OutgoingMessage): Message = client.reply(this.message, message)

    suspend fun reply(block: MessageBuilder.() -> Unit): Message = reply(message(block))

    override val dialogId: String get() = message.id

    // A chat message has no private answers, so `ephemeral` changes nothing here.
    override suspend fun post(message: OutgoingMessage): suspend (OutgoingMessage) -> Unit {
        val sent = reply(message)
        return { client.edit(sent.channelId, sent.id, it) }
    }

    override fun t(key: String, vararg values: Pair<String, Any?>): String = translations.get(key, null, *values)
}
