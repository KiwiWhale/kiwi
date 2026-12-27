package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.instant
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.objects
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.internal.strings
import kotlinx.serialization.json.JsonObject
import java.time.Instant

/** A command as Discord has it registered. */
data class RegisteredCommand(
    val id: String, val name: String, val description: String, val type: Int, val guildId: String?,
)

/** A webhook without its token. [DiscordClient.webhooks] returns the ones that can post. */
data class WebhookInfo(val id: String, val name: String, val channelId: String?, val guildId: String?)

data class StickerPack(val id: String, val name: String, val description: String, val stickers: List<Sticker>)

data class SkuSubscription(
    val id: String, val userId: String, val skuIds: List<String>, val periodEnd: Instant?, val canceledAt: Instant?,
)

internal fun parseCommand(json: JsonObject) = RegisteredCommand(
    json.string("id"), json.string("name"), json.string("description"), json.int("type") ?: 1,
    json.stringOrNull("guild_id"),
)

internal fun parseWebhookInfo(json: JsonObject) = WebhookInfo(
    json.string("id"), json.string("name"), json.stringOrNull("channel_id"), json.stringOrNull("guild_id"),
)

internal fun parseStickerPack(json: JsonObject) = StickerPack(
    json.string("id"), json.string("name"), json.string("description"), json.objects("stickers").map(::parseSticker),
)

internal fun parseSubscription(json: JsonObject) = SkuSubscription(
    json.string("id"), json.string("user_id"), json.strings("sku_ids"),
    json.instant("current_period_end"), json.instant("canceled_at"),
)
