package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.instant
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.objects
import io.github.kiwiwhale.kiwi.discord.internal.string
import kotlinx.serialization.json.JsonObject
import java.time.Instant

data class PollAnswer(val id: Int, val text: String, val votes: Int)

data class Poll(val question: String, val answers: List<PollAnswer>, val finalized: Boolean, val expiresAt: Instant?)

data class Reaction(val emoji: Emoji, val count: Int, val me: Boolean)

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
