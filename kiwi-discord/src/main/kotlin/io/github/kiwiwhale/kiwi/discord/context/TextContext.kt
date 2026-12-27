package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.action.reply
import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.i18n.Translations

class TextContext internal constructor(
    val message: Message,
    override val member: Member?,
    override val client: DiscordClient,
    private val translations: Translations,
) : CallContext {
    override val user: User get() = message.author!!
    override val guildId: String? get() = message.guildId
    override val channelId: String get() = message.channelId

    suspend fun reply(text: String): Message = client.reply(message, text)

    suspend fun reply(message: OutgoingMessage): Message = client.reply(this.message, message)

    override fun t(key: String, vararg values: Pair<String, Any?>): String = translations.get(key, null, *values)
}
