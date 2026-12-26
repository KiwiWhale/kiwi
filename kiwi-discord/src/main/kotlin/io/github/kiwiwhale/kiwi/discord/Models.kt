package io.github.kiwiwhale.kiwi.discord

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.time.Instant

/** A Unicode emoji (only [name]) or a custom one (with [id]). */
data class Emoji(val name: String, val id: String? = null, val animated: Boolean = false) {
    /** How to write it inside a message. */
    val format: String get() = if (id == null) name else "<${if (animated) "a" else ""}:$name:$id>"

    /** How reactions refer to it. */
    val reaction: String get() = if (id == null) name else "$name:$id"

    companion object {
        private val custom = Regex("<(a?):(\\w+):(\\d+)>")

        /** Reads "🎉", "<:kiwi:123>" or "kiwi:123". */
        fun of(text: String): Emoji {
            custom.matchEntire(text)?.let { return Emoji(it.groupValues[2], it.groupValues[3], it.groupValues[1] == "a") }
            val parts = text.split(':')
            return if (parts.size == 2 && parts[1].all(Char::isDigit)) Emoji(parts[0], parts[1]) else Emoji(text)
        }
    }
}

data class Sticker(val id: String, val name: String, val tags: String, val description: String? = null)

/** A soundboard sound. [guildId] is null for Discord's built-in ones. */
data class SoundboardSound(
    val id: String, val name: String, val volume: Double, val guildId: String?, val emoji: String?,
)

data class Template(val code: String, val name: String, val description: String?, val usageCount: Int)

data class VoiceRegion(val id: String, val name: String, val optimal: Boolean)

enum class EventStatus(internal val code: Int) { SCHEDULED(1), ACTIVE(2), COMPLETED(3), CANCELED(4) }

/** An event in the server's event list. [location] is set for events outside Discord. */
data class ScheduledEvent(
    val id: String,
    val guildId: String,
    val name: String,
    val description: String?,
    val channelId: String?,
    val location: String?,
    val startsAt: Instant?,
    val endsAt: Instant?,
    val status: EventStatus,
    val userCount: Int = 0,
)

data class AutoModRule(
    val id: String,
    val guildId: String,
    val name: String,
    val enabled: Boolean,
    val triggerType: Int,
    val keywords: List<String> = emptyList(),
)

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

data class AuditChange(val key: String, val old: JsonElement?, val new: JsonElement?)

/** [action] is Discord's audit log event number, for example 20 for a kick. */
data class AuditLogEntry(
    val id: String,
    val userId: String?,
    val targetId: String?,
    val action: Int,
    val reason: String?,
    val changes: List<AuditChange>,
)

data class Ban(val user: User, val reason: String?)

data class StageInstance(val id: String, val guildId: String, val channelId: String, val topic: String)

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

data class Entitlement(
    val id: String,
    val skuId: String,
    val userId: String?,
    val guildId: String?,
    val consumed: Boolean,
    val endsAt: Instant?,
)

data class Sku(val id: String, val name: String, val type: Int)

data class Integration(val id: String, val name: String, val type: String, val enabled: Boolean = true)

data class ApplicationInfo(val id: String, val name: String, val description: String, val ownerId: String?)

data class PollAnswer(val id: Int, val text: String, val votes: Int)

data class Poll(val question: String, val answers: List<PollAnswer>, val finalized: Boolean, val expiresAt: Instant?)

data class Reaction(val emoji: Emoji, val count: Int, val me: Boolean)

internal fun parseEmoji(json: JsonObject) = Emoji(json.string("name"), json.stringOrNull("id"), json.flag("animated"))

internal fun parseSticker(json: JsonObject) =
    Sticker(json.string("id"), json.string("name"), json.string("tags"), json.stringOrNull("description"))

internal fun parseSound(json: JsonObject) = SoundboardSound(
    json.string("sound_id"), json.string("name"), json.stringOrNull("volume")?.toDoubleOrNull() ?: 1.0,
    json.stringOrNull("guild_id"), json.stringOrNull("emoji_name"),
)

internal fun parseTemplate(json: JsonObject) = Template(
    json.string("code"), json.string("name"), json.stringOrNull("description"), json.int("usage_count") ?: 0,
)

internal fun parseScheduledEvent(json: JsonObject) = ScheduledEvent(
    json.string("id"), json.string("guild_id"), json.string("name"), json.stringOrNull("description"),
    json.stringOrNull("channel_id"), json.obj("entity_metadata")?.stringOrNull("location"),
    json.instant("scheduled_start_time"), json.instant("scheduled_end_time"),
    EventStatus.entries.firstOrNull { it.code == json.int("status") } ?: EventStatus.SCHEDULED,
    json.int("user_count") ?: 0,
)

internal fun parseAutoModRule(json: JsonObject) = AutoModRule(
    json.string("id"), json.string("guild_id"), json.string("name"), json.flag("enabled"),
    json.int("trigger_type") ?: 0, json.obj("trigger_metadata")?.strings("keyword_filter").orEmpty(),
)

// Gateway events give ids, REST gives objects.
internal fun parseInvite(json: JsonObject) = Invite(
    json.string("code"),
    json.stringOrNull("guild_id") ?: json.obj("guild")?.stringOrNull("id"),
    json.stringOrNull("channel_id") ?: json.obj("channel")?.stringOrNull("id"),
    json.obj("inviter")?.stringOrNull("id"),
    json.int("uses") ?: 0, json.int("max_uses") ?: 0,
)

internal fun parseAuditLogEntry(json: JsonObject) = AuditLogEntry(
    json.string("id"), json.stringOrNull("user_id"), json.stringOrNull("target_id"), json.int("action_type") ?: 0,
    json.stringOrNull("reason"),
    json.objects("changes").map { AuditChange(it.string("key"), it["old_value"], it["new_value"]) },
)

internal fun parseStage(json: JsonObject) =
    StageInstance(json.string("id"), json.string("guild_id"), json.string("channel_id"), json.string("topic"))

internal fun parseVoiceState(json: JsonObject, guildId: String? = null) = VoiceState(
    json.stringOrNull("guild_id") ?: guildId, json.string("user_id"), json.stringOrNull("channel_id"),
    json.flag("mute"), json.flag("deaf"), json.flag("self_mute"), json.flag("self_deaf"), json.flag("self_stream"),
)

internal fun parsePresence(json: JsonObject) = Presence(
    json.obj("user")?.string("id").orEmpty(), json.string("status"), json.objects("activities").map { it.string("name") },
)

internal fun parseEntitlement(json: JsonObject) = Entitlement(
    json.string("id"), json.string("sku_id"), json.stringOrNull("user_id"), json.stringOrNull("guild_id"),
    json.flag("consumed"), json.instant("ends_at"),
)

internal fun parseSku(json: JsonObject) = Sku(json.string("id"), json.string("name"), json.int("type") ?: 0)

internal fun parseIntegration(json: JsonObject) =
    Integration(json.string("id"), json.string("name"), json.string("type"), json.stringOrNull("enabled") != "false")

internal fun parsePoll(json: JsonObject): Poll {
    val results = json.obj("results")
    val votes = results?.objects("answer_counts").orEmpty().associate { it.int("id") to (it.int("count") ?: 0) }
    return Poll(
        json.obj("question")?.string("text").orEmpty(),
        json.objects("answers").map {
            val id = it.int("answer_id") ?: 0
            PollAnswer(id, it.obj("poll_media")?.string("text").orEmpty(), votes[id] ?: 0)
        },
        results?.flag("is_finalized") == true,
        json.instant("expiry"),
    )
}

internal fun parseReaction(json: JsonObject) =
    Reaction(parseEmoji(json.obj("emoji") ?: JsonObject(emptyMap())), json.int("count") ?: 0, json.flag("me"))
