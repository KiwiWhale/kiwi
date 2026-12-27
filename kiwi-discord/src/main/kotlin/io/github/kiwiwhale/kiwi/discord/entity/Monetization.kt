package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.instant
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.serialization.json.JsonObject
import java.time.Instant

data class Entitlement(
    val id: String,
    val skuId: String,
    val userId: String?,
    val guildId: String?,
    val consumed: Boolean,
    val endsAt: Instant?,
)

data class Sku(val id: String, val name: String, val type: Int)

internal fun parseEntitlement(json: JsonObject) = Entitlement(
    json.string("id"), json.string("sku_id"), json.stringOrNull("user_id"), json.stringOrNull("guild_id"),
    json.flag("consumed"), json.instant("ends_at"),
)

internal fun parseSku(json: JsonObject) = Sku(json.string("id"), json.string("name"), json.int("type") ?: 0)
