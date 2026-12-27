package io.github.kiwiwhale.kiwi.discord.command

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.bot.Discord
import io.github.kiwiwhale.kiwi.discord.context.Interaction
import io.github.kiwiwhale.kiwi.discord.entity.Mentionable
import io.github.kiwiwhale.kiwi.discord.entity.parseAttachment
import io.github.kiwiwhale.kiwi.discord.entity.parseChannel
import io.github.kiwiwhale.kiwi.discord.entity.parseMember
import io.github.kiwiwhale.kiwi.discord.entity.parseRole
import io.github.kiwiwhale.kiwi.discord.entity.parseUser
import io.github.kiwiwhale.kiwi.discord.internal.string
import kotlinx.serialization.json.JsonObject

internal fun optionValue(interaction: Interaction, kind: ValueKind, option: JsonObject): Any {
    val raw = option.string("value")
    fun resolved(map: String) =
        interaction.resolved(map, raw) ?: throw KiwiException("Discord did not include $map/$raw")
    return when (kind) {
        ValueKind.STRING -> raw
        ValueKind.INT -> raw.toInt()
        ValueKind.LONG -> raw.toLong()
        ValueKind.NUMBER -> raw.toDouble()
        ValueKind.BOOLEAN -> raw.toBooleanStrict()
        ValueKind.USER -> parseUser(resolved("users"))
        ValueKind.MEMBER -> parseMember(resolved("members"), resolved("users"), interaction.guildId)
        ValueKind.ROLE -> parseRole(resolved("roles"))
        ValueKind.MENTIONABLE -> interaction.resolved("roles", raw)?.let { Mentionable(null, parseRole(it)) }
            ?: Mentionable(parseUser(resolved("users")), null)
        ValueKind.CHANNEL -> parseChannel(resolved("channels"), interaction.guildId)
        ValueKind.ATTACHMENT -> parseAttachment(resolved("attachments"))
    }
}
