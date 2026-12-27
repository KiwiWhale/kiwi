package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.StageInstance
import io.github.kiwiwhale.kiwi.discord.entity.parseStage
import io.github.kiwiwhale.kiwi.discord.internal.obj
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*

/** Stage channels. */
sealed interface StageApi : DiscordApi {
    /** Lets the bot, or [userId], speak in a stage channel or sends them back to the audience. */
    suspend fun setStageSpeaker(guildId: String, channelId: String, speaker: Boolean, userId: String = "@me") {
        call("PATCH", "/guilds/$guildId/voice-states/$userId", buildJsonObject {
            put("channel_id", channelId)
            put("suppress", !speaker)
        })
    }

    suspend fun stage(channelId: String): StageInstance = parseStage(get("/stage-instances/$channelId"))

    suspend fun startStage(channelId: String, topic: String, reason: String? = null): StageInstance = parseStage(
        obj("POST", "/stage-instances", buildJsonObject {
            put("channel_id", channelId)
            put("topic", topic)
        }, reason),
    )

    suspend fun setStageTopic(channelId: String, topic: String, reason: String? = null) {
        call("PATCH", "/stage-instances/$channelId", buildJsonObject { put("topic", topic) }, reason)
    }

    suspend fun endStage(channelId: String, reason: String? = null) {
        call("DELETE", "/stage-instances/$channelId", reason = reason)
    }
}
