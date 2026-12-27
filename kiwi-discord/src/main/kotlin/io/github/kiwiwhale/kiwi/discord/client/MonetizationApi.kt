package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.Entitlement
import io.github.kiwiwhale.kiwi.discord.entity.Sku
import io.github.kiwiwhale.kiwi.discord.entity.SkuSubscription
import io.github.kiwiwhale.kiwi.discord.entity.parseEntitlement
import io.github.kiwiwhale.kiwi.discord.entity.parseSku
import io.github.kiwiwhale.kiwi.discord.entity.parseSubscription
import io.github.kiwiwhale.kiwi.discord.internal.obj
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*

/** SKUs, entitlements and subscriptions. */
sealed interface MonetizationApi : DiscordApi {
    suspend fun skus(): List<Sku> = list("/applications/$applicationId/skus").map(::parseSku)

    suspend fun entitlements(userId: String? = null, guildId: String? = null): List<Entitlement> =
        list("/applications/$applicationId/entitlements${query("user_id" to userId, "guild_id" to guildId)}")
            .map(::parseEntitlement)

    /** Marks a one-time purchase as used. */
    suspend fun consumeEntitlement(entitlementId: String) {
        call("POST", "/applications/$applicationId/entitlements/$entitlementId/consume")
    }

    /** A free entitlement for trying out a paid feature. */
    suspend fun createTestEntitlement(skuId: String, ownerId: String, ownerIsGuild: Boolean = false): Entitlement =
        parseEntitlement(
            obj("POST", "/applications/$applicationId/entitlements", buildJsonObject {
                put("sku_id", skuId)
                put("owner_id", ownerId)
                put("owner_type", if (ownerIsGuild) 1 else 2)
            }),
        )

    suspend fun deleteTestEntitlement(entitlementId: String) {
        call("DELETE", "/applications/$applicationId/entitlements/$entitlementId")
    }

    suspend fun entitlement(entitlementId: String): Entitlement =
        parseEntitlement(get("/applications/$applicationId/entitlements/$entitlementId"))

    suspend fun subscriptions(skuId: String, userId: String): List<SkuSubscription> =
        list("/skus/$skuId/subscriptions" + query("user_id" to userId)).map(::parseSubscription)
}
