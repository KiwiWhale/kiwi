package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.bot.Discord
import io.github.kiwiwhale.kiwi.discord.bot.discord

/** Anyone holding the token can post, so treat the URL like a password. */
class Webhook(val id: String, internal val token: String) {
    internal val path: String get() = "/webhooks/$id/$token"

    override fun toString() = "Webhook($id)"

    companion object {
        /** Reads the URL copied from a channel's integration settings. */
        fun fromUrl(url: String): Webhook {
            val match = Regex("https://(?:\\w+\\.)?discord(?:app)?\\.com/api/(?:v\\d+/)?webhooks/(\\d+)/([\\w-]+)/?")
                .matchEntire(url.trim()) ?: throw KiwiException("Not a Discord webhook URL")
            return Webhook(match.groupValues[1], match.groupValues[2])
        }
    }
}
