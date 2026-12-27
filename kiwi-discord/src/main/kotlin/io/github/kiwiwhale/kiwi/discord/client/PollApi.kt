package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.entity.parseMessage
import io.github.kiwiwhale.kiwi.discord.entity.parseUser
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.objects
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.*

/** Polls. */
sealed interface PollApi : DiscordApi {
    suspend fun endPoll(channelId: String, messageId: String): Message =
        parseMessage(obj("POST", "/channels/$channelId/polls/$messageId/expire"))

    suspend fun pollVoters(channelId: String, messageId: String, answerId: Int): List<User> =
        get("/channels/$channelId/polls/$messageId/answers/$answerId").objects("users").map(::parseUser)
}
