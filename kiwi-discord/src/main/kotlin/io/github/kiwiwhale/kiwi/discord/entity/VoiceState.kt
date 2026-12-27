package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.objects
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.serialization.json.JsonObject

data class VoiceState(
    val guildId: String?,
    val userId: String,
    val channelId: String?,
    val muted: Boolean = false,
    val deafened: Boolean = false,
    val selfMuted: Boolean = false,
    val selfDeafened: Boolean = false,
    val streaming: Boolean = false,
)

/** [status] is "online", "idle", "dnd" or "offline". */
data class Presence(val userId: String, val status: String, val activities: List<String>)

internal fun parseVoiceState(json: JsonObject, guildId: String? = null) = VoiceState(
    json.stringOrNull("guild_id") ?: guildId, json.string("user_id"), json.stringOrNull("channel_id"),
    json.flag("mute"), json.flag("deaf"), json.flag("self_mute"), json.flag("self_deaf"), json.flag("self_stream"),
)

internal fun parsePresence(json: JsonObject) = Presence(
    json.obj("user")?.string("id").orEmpty(), json.string("status"), json.objects("activities").map { it.string("name") },
)
