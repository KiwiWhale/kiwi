package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.objects
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.internal.strings
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

data class AutoModRule(
    val id: String,
    val guildId: String,
    val name: String,
    val enabled: Boolean,
    val triggerType: Int,
    val keywords: List<String> = emptyList(),
)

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

internal fun parseAutoModRule(json: JsonObject) = AutoModRule(
    json.string("id"), json.string("guild_id"), json.string("name"), json.flag("enabled"),
    json.int("trigger_type") ?: 0, json.obj("trigger_metadata")?.strings("keyword_filter").orEmpty(),
)

internal fun parseAuditLogEntry(json: JsonObject) = AuditLogEntry(
    json.string("id"), json.stringOrNull("user_id"), json.stringOrNull("target_id"), json.int("action_type") ?: 0,
    json.stringOrNull("reason"),
    json.objects("changes").map { AuditChange(it.string("key"), it["old_value"], it["new_value"]) },
)
