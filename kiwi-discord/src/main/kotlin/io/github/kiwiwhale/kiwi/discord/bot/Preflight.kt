package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.discord.entity.Intent
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.Presence

// The application flags that say a privileged intent is switched on, verified bots and others.
private val SWITCHES = mapOf(
    Intent.GUILD_PRESENCES to Pair((1 shl 12) or (1 shl 13), "Presence Intent"),
    Intent.GUILD_MEMBERS to Pair((1 shl 14) or (1 shl 15), "Server Members Intent"),
    Intent.MESSAGE_CONTENT to Pair((1 shl 18) or (1 shl 19), "Message Content Intent"),
)

/** What to switch on before Discord will accept the connection, or null when all is well. */
internal fun missingSwitches(applicationId: String, flags: Int, intents: Set<Intent>): String? {
    val missing = SWITCHES.filter { (intent, switch) -> intent in intents && flags and switch.first == 0 }
    if (missing.isEmpty()) return null
    return "Switch these on before the bot can connect:\n" +
        missing.entries.joinToString("\n") { (intent, switch) -> "  - ${switch.second} (for ${intent.name})" } +
        "\nhttps://discord.com/developers/applications/$applicationId/bot  ->  Privileged Gateway Intents"
}
