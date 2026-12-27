package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.Webhook
import io.github.kiwiwhale.kiwi.discord.entity.WebhookInfo
import io.github.kiwiwhale.kiwi.discord.entity.parseWebhookInfo
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Webhooks. */
sealed interface WebhookApi : DiscordApi {
    suspend fun guildWebhooks(guildId: String): List<WebhookInfo> =
        list("/guilds/$guildId/webhooks").map(::parseWebhookInfo)

    suspend fun webhookInfo(webhookId: String): WebhookInfo = parseWebhookInfo(get("/webhooks/$webhookId"))

    suspend fun editWebhook(webhookId: String, name: String? = null, channelId: String? = null, reason: String? = null) {
        call("PATCH", "/webhooks/$webhookId", buildJsonObject {
            name?.let { put("name", it) }
            channelId?.let { put("channel_id", it) }
        }, reason)
    }

    /** The webhooks of a channel that can be posted to. */
    suspend fun webhooks(channelId: String): List<Webhook> = list("/channels/$channelId/webhooks")
        .filter { it.stringOrNull("token") != null }
        .map { Webhook(it.string("id"), it.string("token")) }

    suspend fun deleteWebhook(webhook: Webhook) {
        call("DELETE", webhook.path)
    }

    suspend fun createWebhook(channelId: String, name: String, reason: String? = null): Webhook {
        val json = rest.request("POST", "/channels/$channelId/webhooks", buildJsonObject {
            put("name", name)
        }, reason = reason) as JsonObject
        return Webhook(json.string("id"), json.string("token"))
    }
}
