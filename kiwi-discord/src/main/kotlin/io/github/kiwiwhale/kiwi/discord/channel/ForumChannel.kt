package io.github.kiwiwhale.kiwi.discord.channel

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.action.currentClient
import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.ForumTag
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.message
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** A forum or media channel. It holds posts, not messages. */
class ForumChannel(channel: Channel) : TypedChannel(channel) {
    val tags: List<ForumTag> get() = channel.availableTags

    /** [tagNames] are looked up in [tags]. */
    suspend fun post(name: String, message: OutgoingMessage, vararg tagNames: String): ThreadChannel {
        val ids = tagIds(tagNames)
        return ThreadChannel(currentClient().createPost(id, name, message, ids))
    }

    suspend fun post(name: String, text: String, vararg tagNames: String): ThreadChannel =
        post(name, message { content = text }, *tagNames)

    /** The posts that are open now, optionally of one person. */
    suspend fun openPosts(userId: String? = null): List<ThreadChannel> = currentClient()
        .activeThreads(guildId ?: throw KiwiException("This forum doesn't say which server it is in"))
        .filter { it.parentId == id && (userId == null || it.ownerId == userId) }
        .map { ThreadChannel(it) }

    /** Every post: the open ones, then the closed ones from the latest back. */
    fun posts(): Flow<ThreadChannel> = flow {
        openPosts().forEach { emit(it) }
        emitAll(currentClient().archivedThreadsFlow(id).map { ThreadChannel(it) })
    }

    suspend fun addTag(name: String, emoji: String? = null, moderated: Boolean = false) {
        val current = currentClient().channel(id).availableTags
        currentClient().setForumTags(id, current + ForumTag("", name, moderated, emoji))
    }

    suspend fun removeTag(name: String) {
        val current = currentClient().channel(id).availableTags
        currentClient().setForumTags(id, current.filterNot { it.name.equals(name, ignoreCase = true) })
    }

    internal fun tagIds(names: Array<out String>): List<String> = names.map { wanted ->
        tags.firstOrNull { it.name.equals(wanted, ignoreCase = true) }?.id
            ?: throw KiwiException("The forum has no tag '$wanted'")
    }
}
