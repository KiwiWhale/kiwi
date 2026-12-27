package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.AutoModRule
import io.github.kiwiwhale.kiwi.discord.entity.parseAutoModRule
import io.github.kiwiwhale.kiwi.discord.internal.obj
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*

/** AutoMod rules. */
sealed interface AutoModApi : DiscordApi {
    suspend fun autoModRules(guildId: String): List<AutoModRule> =
        list("/guilds/$guildId/auto-moderation/rules").map(::parseAutoModRule)

    /** Blocks messages containing any of [keywords], and optionally reports them to [alertChannelId]. */
    suspend fun createKeywordRule(
        guildId: String, name: String, keywords: List<String>, alertChannelId: String? = null,
        reason: String? = null,
    ): AutoModRule = parseAutoModRule(
        obj("POST", "/guilds/$guildId/auto-moderation/rules", buildJsonObject {
            put("name", name)
            put("event_type", 1)
            put("trigger_type", 1)
            putJsonObject("trigger_metadata") { putJsonArray("keyword_filter") { keywords.forEach { add(it) } } }
            putJsonArray("actions") {
                addJsonObject { put("type", 1) }
                if (alertChannelId != null) addJsonObject {
                    put("type", 2)
                    putJsonObject("metadata") { put("channel_id", alertChannelId) }
                }
            }
            put("enabled", true)
        }, reason),
    )

    suspend fun setRuleEnabled(guildId: String, ruleId: String, enabled: Boolean, reason: String? = null) {
        val body = buildJsonObject { put("enabled", enabled) }
        call("PATCH", "/guilds/$guildId/auto-moderation/rules/$ruleId", body, reason)
    }

    suspend fun deleteRule(guildId: String, ruleId: String, reason: String? = null) {
        call("DELETE", "/guilds/$guildId/auto-moderation/rules/$ruleId", reason = reason)
    }

    suspend fun autoModRule(guildId: String, ruleId: String): AutoModRule =
        parseAutoModRule(get("/guilds/$guildId/auto-moderation/rules/$ruleId"))

    suspend fun editKeywordRule(
        guildId: String, ruleId: String, name: String? = null, keywords: List<String>? = null, reason: String? = null,
    ) {
        call("PATCH", "/guilds/$guildId/auto-moderation/rules/$ruleId", buildJsonObject {
            name?.let { put("name", it) }
            keywords?.let { words ->
                putJsonObject("trigger_metadata") { putJsonArray("keyword_filter") { words.forEach { add(it) } } }
            }
        }, reason)
    }
}
