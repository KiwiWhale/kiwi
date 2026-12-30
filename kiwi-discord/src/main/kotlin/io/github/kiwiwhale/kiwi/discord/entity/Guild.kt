package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.internal.strings
import kotlinx.serialization.json.JsonObject

data class Guild(
    val id: String,
    val name: String,
    val ownerId: String,
    /** Approximate when read over REST. */
    val memberCount: Int,
    val description: String? = null,
    val icon: String? = null,
    val boostCount: Int = 0,
    val features: Set<String> = emptySet(),
    /** 0 to 3. */
    val boostTier: Int = 0,
    /** 0 (none) to 4 (phone number). */
    val verificationLevel: Int = 0,
    val banner: String? = null,
    val splash: String? = null,
    val vanityCode: String? = null,
    val locale: String? = null,
    val systemChannelId: String? = null,
    val rulesChannelId: String? = null,
    val afkChannelId: String? = null,
) {
    fun bannerUrl(size: Int = 1024): String? = banner?.let { image("banners/$id", it, size) }

    fun bannerUrl(format: ImageFormat, size: Int = 1024): String? = banner?.let { image("banners/$id", it, size, format) }

    fun iconUrl(size: Int = 1024): String? = icon?.let { image("icons/$id", it, size) }

    fun iconUrl(format: ImageFormat, size: Int = 1024): String? = icon?.let { image("icons/$id", it, size, format) }
}

internal fun parseGuild(json: JsonObject) = Guild(
    json.string("id"), json.string("name"), json.string("owner_id"),
    json.int("member_count") ?: json.int("approximate_member_count") ?: 0,
    json.stringOrNull("description"), json.stringOrNull("icon"), json.int("premium_subscription_count") ?: 0,
    features = json.strings("features").toSet(),
    boostTier = json.int("premium_tier") ?: 0,
    verificationLevel = json.int("verification_level") ?: 0,
    banner = json.stringOrNull("banner"),
    splash = json.stringOrNull("splash"),
    vanityCode = json.stringOrNull("vanity_url_code"),
    locale = json.stringOrNull("preferred_locale"),
    systemChannelId = json.stringOrNull("system_channel_id"),
    rulesChannelId = json.stringOrNull("rules_channel_id"),
    afkChannelId = json.stringOrNull("afk_channel_id"),
)
