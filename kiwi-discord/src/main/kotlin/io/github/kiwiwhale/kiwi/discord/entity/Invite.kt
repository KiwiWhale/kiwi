package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.serialization.json.JsonObject

data class Invite(
    val code: String,
    val guildId: String?,
    val channelId: String?,
    val inviterId: String?,
    val uses: Int = 0,
    val maxUses: Int = 0,
) {
    val url: String get() = "https://discord.gg/$code"
}

// Gateway events give ids, REST gives objects.
internal fun parseInvite(json: JsonObject) = Invite(
    json.string("code"),
    json.stringOrNull("guild_id") ?: json.obj("guild")?.stringOrNull("id"),
    json.stringOrNull("channel_id") ?: json.obj("channel")?.stringOrNull("id"),
    json.obj("inviter")?.stringOrNull("id"),
    json.int("uses") ?: 0, json.int("max_uses") ?: 0,
)
