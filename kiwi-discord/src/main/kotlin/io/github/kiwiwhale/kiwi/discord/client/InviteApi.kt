package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.entity.Invite
import io.github.kiwiwhale.kiwi.discord.entity.parseInvite
import io.github.kiwiwhale.kiwi.discord.internal.obj
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/** Invites. */
sealed interface InviteApi : DiscordApi {
    suspend fun invites(guildId: String): List<Invite> = list("/guilds/$guildId/invites").map(::parseInvite)

    suspend fun invite(code: String): Invite = parseInvite(get("/invites/$code"))

    /** [maxAge] of zero never expires, and [maxUses] of zero is unlimited. */
    suspend fun createInvite(
        channelId: String, maxAge: Duration = 24.hours, maxUses: Int = 0, temporary: Boolean = false,
        reason: String? = null,
    ): Invite {
        if (maxAge > 7.days) throw KiwiException("An invite lasts 7 days at most, or forever with zero")
        return parseInvite(
            obj("POST", "/channels/$channelId/invites", buildJsonObject {
                put("max_age", maxAge.inWholeSeconds)
                put("max_uses", maxUses)
                put("temporary", temporary)
            }, reason),
        )
    }

    suspend fun deleteInvite(code: String, reason: String? = null) {
        call("DELETE", "/invites/$code", reason = reason)
    }

    suspend fun channelInvites(channelId: String): List<Invite> =
        list("/channels/$channelId/invites").map(::parseInvite)
}
