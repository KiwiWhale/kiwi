package io.github.kiwiwhale.kiwi.discord.channel

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.discord.action.currentClient
import io.github.kiwiwhale.kiwi.discord.action.message
import io.github.kiwiwhale.kiwi.discord.action.pin
import io.github.kiwiwhale.kiwi.discord.action.unpin
import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlin.time.Duration.Companion.milliseconds

class ThreadChannel(channel: Channel) : MessageChannel(channel) {
    val parentId: String? get() = channel.parentId
    val archived: Boolean get() = channel.archived
    val locked: Boolean get() = channel.locked
    val appliedTagIds: List<String> get() = channel.appliedTagIds

    /** Who started the thread or wrote the post. */
    val ownerId: String? get() = channel.ownerId

    /** The forum this post is in, or null if this is an ordinary thread. */
    suspend fun forum(): ForumChannel? = parentId?.let { lookUp(it).typed as? ForumChannel }

    /** The names of the tags on this post. */
    suspend fun tags(): List<String> = forum()?.tags.orEmpty().filter { it.id in now().appliedTagIds }.map { it.name }

    /** Puts tags of the forum on this post, by name. A post holds at most five. */
    suspend fun tag(vararg names: String, reason: String? = null) {
        val ids = requireForum().tagIds(names)
        currentClient().editThread(id, tagIds = (now().appliedTagIds + ids).distinct(), reason = reason)
    }

    suspend fun untag(vararg names: String, reason: String? = null) {
        val ids = requireForum().tagIds(names)
        currentClient().editThread(id, tagIds = now().appliedTagIds - ids.toSet(), reason = reason)
    }

    /** The first message of a post. */
    suspend fun starter(): Message {
        // Discord can announce a post a moment before its first message can be read.
        repeat(3) {
            try {
                return currentClient().message(id, id)
            } catch (e: DiscordHttpException) {
                if (e.status != 404) throw e
                delay(500.milliseconds)
            }
        }
        return currentClient().message(id, id)
    }

    /** Closes the thread. Send what you have to say first: a later message opens it again. */
    suspend fun close(lock: Boolean = false, reason: String? = null) =
        currentClient().editThread(id, archived = true, locked = if (lock) true else null, reason = reason)

    suspend fun reopen(reason: String? = null) =
        currentClient().editThread(id, archived = false, locked = false, reason = reason)

    /** A forum shows one pinned post at the top. */
    suspend fun pin(reason: String? = null) = currentClient().editThread(id, pinned = true, reason = reason)

    suspend fun unpin(reason: String? = null) = currentClient().editThread(id, pinned = false, reason = reason)

    private suspend fun requireForum(): ForumChannel =
        forum() ?: throw KiwiException("$name is not a forum post, so it has no tags")

    private suspend fun now(): Channel = currentClient().channel(id)

    suspend fun join() = currentClient().joinThread(id)

    suspend fun leave() = currentClient().leaveThread(id)

    suspend fun addMember(userId: String) = currentClient().addThreadMember(id, userId)

    suspend fun removeMember(userId: String) = currentClient().removeThreadMember(id, userId)

    suspend fun archive(reason: String? = null) = currentClient().editThread(id, archived = true, reason = reason)

    suspend fun lock(reason: String? = null) = currentClient().editThread(id, locked = true, reason = reason)
}
