package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.discord.bot.BotMessages
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.message.Embed
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.discord.message.splitMessage
import io.github.kiwiwhale.kiwi.i18n.Translations

/** What a handler returned, as the message to answer with. */
internal fun toMessage(result: Any?): OutgoingMessage? = when (result) {
    is String -> message { content = result }
    is OutgoingMessage -> result
    is Embed -> message { embed(result) }
    else -> null
}

/** Like [toMessage], with a long text as several messages. */
internal fun toMessages(result: Any?): List<OutgoingMessage> =
    if (result is String && result.length > 2000) splitMessage(result).map { message { content = it } }
    else listOfNotNull(toMessage(result))

/** The texts kiwi itself shows. A lang file wins over [BotMessages], so each user can get their own language. */
internal class Replies(private val translations: Translations, val messages: BotMessages) {
    fun find(interaction: Interaction?, key: String, vararg values: Pair<String, Any?>): String? =
        translations.find("kiwi.$key", interaction?.json?.stringOrNull("locale"), *values)

    fun unknown(interaction: Interaction) = find(interaction, "unknown") ?: messages.unknown

    fun notInvoker(interaction: Interaction) = find(interaction, "notInvoker") ?: messages.notInvoker
}
