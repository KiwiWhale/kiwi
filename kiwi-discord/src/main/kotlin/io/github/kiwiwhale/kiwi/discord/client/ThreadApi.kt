package io.github.kiwiwhale.kiwi.discord.client

import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.ForumTag
import io.github.kiwiwhale.kiwi.discord.entity.parseChannel
import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.objects
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import io.github.kiwiwhale.kiwi.discord.message.message
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.*

/** Threads and forum posts. */
sealed interface ThreadApi : DiscordApi {
    /** Threads of a forum or text channel whose name matches. */
    suspend fun searchThreads(
        channelId: String, name: String? = null, archived: Boolean? = null, limit: Int = 25,
    ): List<Channel> {
        val path = "/channels/$channelId/threads/search" +
            query("name" to name, "archived" to archived, "limit" to limit)
        return get(path).objects("threads").map { parseChannel(it) }
    }

    /** Most recently archived first. */
    fun archivedThreadsFlow(channelId: String, private: Boolean = false): Flow<Channel> = paged(null) { before ->
        val kind = if (private) "private" else "public"
        val reply = get("/channels/$channelId/threads/archived/$kind" + query("limit" to 100, "before" to before))
        val threads = reply.objects("threads")
        val oldest = threads.lastOrNull()?.obj("thread_metadata")?.stringOrNull("archive_timestamp")
        threads.map { parseChannel(it) } to oldest.takeIf { reply.flag("has_more") }
    }

    /** A public thread on an existing message. */
    suspend fun startThread(channelId: String, messageId: String, name: String): Channel = parseChannel(
        rest.request("POST", "/channels/$channelId/messages/$messageId/threads", buildJsonObject {
            put("name", name)
        }) as JsonObject,
    )

    /** A thread without a starting message. */
    suspend fun createThread(channelId: String, name: String, private: Boolean = false): Channel = parseChannel(
        obj("POST", "/channels/$channelId/threads", buildJsonObject {
            put("name", name)
            put("type", if (private) 12 else 11)
        }),
    )

    /** A post in a forum or media channel. */
    suspend fun createPost(
        forumId: String, name: String, message: OutgoingMessage, tagIds: List<String> = emptyList(),
    ): Channel {
        val body = buildJsonObject {
            put("name", name)
            put("message", message.json)
            if (tagIds.isNotEmpty()) putJsonArray("applied_tags") { tagIds.forEach { add(it) } }
        }
        return parseChannel(rest.request("POST", "/channels/$forumId/threads", body, message.files) as JsonObject)
    }

    suspend fun editThread(
        threadId: String, name: String? = null, archived: Boolean? = null, locked: Boolean? = null,
        reason: String? = null, tagIds: List<String>? = null, pinned: Boolean? = null,
    ) {
        call("PATCH", "/channels/$threadId", buildJsonObject {
            name?.let { put("name", it) }
            archived?.let { put("archived", it) }
            locked?.let { put("locked", it) }
            tagIds?.let { ids -> putJsonArray("applied_tags") { ids.forEach { add(it) } } }
            pinned?.let { put("flags", if (it) 2 else 0) }
        }, reason)
    }

    /** Replaces a forum's tags. Keep the ids of the ones that stay, and leave the id of a new one empty. */
    suspend fun setForumTags(forumId: String, tags: List<ForumTag>, reason: String? = null) {
        call("PATCH", "/channels/$forumId", buildJsonObject {
            putJsonArray("available_tags") {
                tags.forEach { tag ->
                    addJsonObject {
                        if (tag.id.isNotEmpty()) put("id", tag.id)
                        put("name", tag.name)
                        put("moderated", tag.moderated)
                        if (tag.emojiId != null) put("emoji_id", tag.emojiId)
                        else tag.emoji?.let { put("emoji_name", it) }
                    }
                }
            }
        }, reason)
    }

    suspend fun joinThread(threadId: String) {
        call("PUT", "/channels/$threadId/thread-members/@me")
    }

    suspend fun leaveThread(threadId: String) {
        call("DELETE", "/channels/$threadId/thread-members/@me")
    }

    suspend fun addThreadMember(threadId: String, userId: String) {
        call("PUT", "/channels/$threadId/thread-members/$userId")
    }

    suspend fun removeThreadMember(threadId: String, userId: String) {
        call("DELETE", "/channels/$threadId/thread-members/$userId")
    }

    suspend fun threadMemberIds(threadId: String): List<String> =
        list("/channels/$threadId/thread-members").map { it.string("user_id") }

    suspend fun activeThreads(guildId: String): List<Channel> =
        get("/guilds/$guildId/threads/active").objects("threads").map { parseChannel(it) }

    suspend fun archivedThreads(channelId: String, private: Boolean = false): List<Channel> {
        val kind = if (private) "private" else "public"
        return get("/channels/$channelId/threads/archived/$kind").objects("threads").map { parseChannel(it) }
    }
}
