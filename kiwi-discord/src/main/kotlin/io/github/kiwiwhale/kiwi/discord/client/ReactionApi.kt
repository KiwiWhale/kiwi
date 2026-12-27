package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.Emoji
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.entity.parseUser
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.*

/** Reactions on messages. */
sealed interface ReactionApi : DiscordApi {
    /** Everyone who reacted with [emoji]. */
    fun reactionUsersFlow(channelId: String, messageId: String, emoji: String): Flow<User> = paged(null) { after ->
        val path = "/channels/$channelId/messages/$messageId/reactions/${reaction(emoji)}"
        val page = list(path + query("limit" to 100, "after" to after)).map(::parseUser)
        page to page.lastOrNull()?.id.takeIf { page.size == 100 }
    }

    suspend fun react(channelId: String, messageId: String, emoji: String) {
        rest.request("PUT", "/channels/$channelId/messages/$messageId/reactions/${reaction(emoji)}/@me")
    }

    suspend fun unreact(channelId: String, messageId: String, emoji: String) {
        rest.request("DELETE", "/channels/$channelId/messages/$messageId/reactions/${reaction(emoji)}/@me")
    }

    suspend fun reactionUsers(channelId: String, messageId: String, emoji: String, limit: Int = 25): List<User> =
        list("/channels/$channelId/messages/$messageId/reactions/${reaction(emoji)}?limit=$limit").map(::parseUser)

    /** Removes someone else's reaction. */
    suspend fun removeReaction(channelId: String, messageId: String, emoji: String, userId: String) {
        call("DELETE", "/channels/$channelId/messages/$messageId/reactions/${reaction(emoji)}/$userId")
    }

    /** Removes every reaction, or every reaction with [emoji]. */
    suspend fun clearReactions(channelId: String, messageId: String, emoji: String? = null) {
        val one = if (emoji == null) "" else "/${reaction(emoji)}"
        call("DELETE", "/channels/$channelId/messages/$messageId/reactions$one")
    }

    private fun reaction(emoji: String) = encode(Emoji.of(emoji).reaction)
}
