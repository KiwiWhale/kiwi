package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.Translations
import io.github.kiwiwhale.kiwi.discord.http.DiscordHttpException
import io.github.kiwiwhale.kiwi.discord.http.RestClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaDuration

private val CANNOT_MESSAGE = Regex("\"code\"\\s*:\\s*50007\\b")

/** REST actions. Inject it into any component. `reason` shows up in the server's audit log. */
class DiscordClient internal constructor(rest: RestClient) : ManageApi(rest) {
    internal lateinit var translations: Translations

    /** The main bot's cache, where it has one. */
    internal var cache: Cache? = null

    @PublishedApi
    internal lateinit var guildSettings: GuildSettings

    internal val directReplies = Waiters<Message>()

    // Messages

    suspend fun send(channelId: String, text: String): Message = send(channelId, message { content = text })

    suspend fun send(channelId: String, message: OutgoingMessage): Message =
        post("/channels/$channelId/messages", message.json, message.files)

    suspend fun send(channelId: String, block: MessageBuilder.() -> Unit): Message = send(channelId, message(block))

    /** Answers a message with Discord's reply feature. */
    suspend fun reply(to: Message, text: String): Message = reply(to, message { content = text })

    suspend fun reply(to: Message, message: OutgoingMessage): Message {
        val reference = buildJsonObject { put("message_id", to.id) }
        return post(
            "/channels/${to.channelId}/messages",
            JsonObject(message.json + ("message_reference" to reference)),
            message.files,
        )
    }

    suspend fun message(channelId: String, messageId: String): Message =
        parseMessage(get("/channels/$channelId/messages/$messageId"))

    @Deprecated("The same as message", ReplaceWith("message(channelId, messageId)"))
    suspend fun fetchMessage(channelId: String, messageId: String): Message = message(channelId, messageId)

    /** Newest first. [historyFlow] goes further back than 100. */
    suspend fun history(channelId: String, limit: Int = 50, before: String? = null): List<Message> {
        if (limit !in 1..100) throw KiwiException("history limit must be 1-100")
        val query = "limit=$limit" + if (before == null) "" else "&before=$before"
        return list("/channels/$channelId/messages?$query").map(::parseMessage)
    }

    suspend fun edit(channelId: String, messageId: String, message: OutgoingMessage) {
        rest.request("PATCH", "/channels/$channelId/messages/$messageId", message.editJson, message.files)
    }

    suspend fun delete(channelId: String, messageId: String) {
        rest.request("DELETE", "/channels/$channelId/messages/$messageId")
    }

    /** Every message of a channel from the newest back, fetched as the flow is collected. */
    fun historyFlow(channelId: String, before: String? = null): Flow<Message> = paged(before) { cursor ->
        val page = history(channelId, 100, cursor)
        page to page.lastOrNull()?.id.takeIf { page.size == 100 }
    }

    /**
     * Deletes up to [count] recent messages that match, and returns how many.
     * Messages older than two weeks are left, as Discord won't bulk delete them.
     */
    suspend fun purge(channelId: String, count: Int, matching: (Message) -> Boolean = { true }): Int {
        if (count < 1) throw KiwiException("purge needs a count of at least 1")
        val oldest = Instant.now().minus(14.days.toJavaDuration()).plusSeconds(60)
        val ids = historyFlow(channelId).takeWhile { it.createdAt > oldest }.filter(matching).take(count)
            .map { it.id }.toList()
        ids.chunked(100).forEach {
            if (it.size == 1) delete(channelId, it.single()) else bulkDelete(channelId, it)
        }
        return ids.size
    }

    /** Everyone who reacted with [emoji]. */
    fun reactionUsersFlow(channelId: String, messageId: String, emoji: String): Flow<User> = paged(null) { after ->
        val path = "/channels/$channelId/messages/$messageId/reactions/${reaction(emoji)}"
        val page = list(path + query("limit" to 100, "after" to after)).map(::parseUser)
        page to page.lastOrNull()?.id.takeIf { page.size == 100 }
    }

    suspend fun pin(channelId: String, messageId: String) {
        rest.request("PUT", "/channels/$channelId/messages/pins/$messageId")
    }

    suspend fun unpin(channelId: String, messageId: String) {
        rest.request("DELETE", "/channels/$channelId/messages/pins/$messageId")
    }

    suspend fun react(channelId: String, messageId: String, emoji: String) {
        rest.request("PUT", "/channels/$channelId/messages/$messageId/reactions/${reaction(emoji)}/@me")
    }

    suspend fun unreact(channelId: String, messageId: String, emoji: String) {
        rest.request("DELETE", "/channels/$channelId/messages/$messageId/reactions/${reaction(emoji)}/@me")
    }

    /** Shows "is typing" for a few seconds. */
    suspend fun typing(channelId: String) {
        rest.request("POST", "/channels/$channelId/typing")
    }

    suspend fun directMessage(userId: String, text: String): Message = directMessage(userId, message { content = text })

    suspend fun directMessage(userId: String, message: OutgoingMessage): Message {
        val channel = rest.request("POST", "/users/@me/channels", buildJsonObject { put("recipient_id", userId) })
        return send((channel as JsonObject).string("id"), message)
    }

    /** Like [directMessage], but null when the user doesn't accept direct messages from the bot. */
    suspend fun tryDirectMessage(userId: String, text: String): Message? =
        tryDirectMessage(userId, message { content = text })

    suspend fun tryDirectMessage(userId: String, message: OutgoingMessage): Message? = try {
        directMessage(userId, message)
    } catch (e: DiscordHttpException) {
        if (e.status != 403 || !CANNOT_MESSAGE.containsMatchIn(e.response)) throw e
        null
    }

    /** The next direct message this user sends to the bot, or null after [timeout]. */
    suspend fun awaitDirectMessage(userId: String, timeout: Duration = 5.minutes): Message? =
        directReplies.expect { it.author?.id == userId }.await(timeout)

    /** Sends [question] and waits for the answer. null when the user can't be reached or doesn't answer. */
    suspend fun askDirectMessage(userId: String, question: String, timeout: Duration = 5.minutes): Message? {
        // Registered first, so that a quick answer isn't missed.
        val answer = directReplies.expect { it.author?.id == userId }
        return try {
            if (tryDirectMessage(userId, question) == null) null else answer.await(timeout)
        } finally {
            answer.cancel()
        }
    }

    /** The newest direct messages between the bot and this user, newest first. */
    suspend fun directHistory(userId: String, limit: Int = 50): List<Message> {
        val channel = rest.request("POST", "/users/@me/channels", buildJsonObject { put("recipient_id", userId) })
        return history((channel as JsonObject).string("id"), limit)
    }

    suspend fun pins(channelId: String): List<Message> =
        get("/channels/$channelId/messages/pins").objects("items").mapNotNull { it.obj("message") }.map(::parseMessage)

    /** Deletes 2 to 100 messages at once. Discord refuses ones older than two weeks. */
    suspend fun bulkDelete(channelId: String, messageIds: List<String>, reason: String? = null) {
        if (messageIds.size !in 2..100) throw KiwiException("bulkDelete takes 2 to 100 messages")
        call("POST", "/channels/$channelId/messages/bulk-delete", buildJsonObject {
            putJsonArray("messages") { messageIds.forEach { add(it) } }
        }, reason)
    }

    /** Publishes a message of an announcement channel to the servers following it. */
    suspend fun crosspost(channelId: String, messageId: String) {
        call("POST", "/channels/$channelId/messages/$messageId/crosspost")
    }

    suspend fun forward(fromChannelId: String, messageId: String, toChannelId: String): Message =
        post("/channels/$toChannelId/messages", buildJsonObject {
            putJsonObject("message_reference") {
                put("type", 1)
                put("channel_id", fromChannelId)
                put("message_id", messageId)
            }
        }, emptyList())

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

    suspend fun endPoll(channelId: String, messageId: String): Message =
        parseMessage(obj("POST", "/channels/$channelId/polls/$messageId/expire"))

    suspend fun pollVoters(channelId: String, messageId: String, answerId: Int): List<User> =
        get("/channels/$channelId/polls/$messageId/answers/$answerId").objects("users").map(::parseUser)

    // Webhooks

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

    suspend fun send(webhook: Webhook, text: String, username: String? = null, avatarUrl: String? = null): Message =
        send(webhook, message { content = text }, username, avatarUrl)

    /** Posts through a webhook, optionally under another name and avatar, or into one of its channel's threads. */
    suspend fun send(
        webhook: Webhook, message: OutgoingMessage, username: String? = null, avatarUrl: String? = null,
        threadId: String? = null,
    ): Message {
        val json = JsonObject(buildMap {
            putAll(message.json)
            username?.let { put("username", JsonPrimitive(it)) }
            avatarUrl?.let { put("avatar_url", JsonPrimitive(it)) }
        })
        val thread = if (threadId == null) "" else "&thread_id=$threadId"
        return post("${webhook.path}?wait=true&with_components=true$thread", json, message.files)
    }

    suspend fun edit(webhook: Webhook, messageId: String, message: OutgoingMessage) {
        val path = "${webhook.path}/messages/$messageId?with_components=true"
        rest.request("PATCH", path, message.editJson, message.files)
    }

    suspend fun delete(webhook: Webhook, messageId: String) {
        rest.request("DELETE", "${webhook.path}/messages/$messageId")
    }

    // Channels and threads

    suspend fun channel(channelId: String): Channel = parseChannel(get("/channels/$channelId"))

    suspend fun channels(guildId: String): List<Channel> = list("/guilds/$guildId/channels").map { parseChannel(it) }

    suspend fun createChannel(
        guildId: String, name: String, type: ChannelType = ChannelType.TEXT,
        parentId: String? = null, topic: String? = null, reason: String? = null,
        nsfw: Boolean = false, overwrites: List<PermissionOverwrite> = emptyList(),
    ): Channel = parseChannel(
        obj("POST", "/guilds/$guildId/channels", buildJsonObject {
            put("name", name)
            put("type", type.code)
            parentId?.let { put("parent_id", it) }
            topic?.let { put("topic", it) }
            if (nsfw) put("nsfw", true)
            if (overwrites.isNotEmpty()) putJsonArray("permission_overwrites") {
                overwrites.forEach {
                    addJsonObject {
                        put("id", it.id)
                        put("type", if (it.member) 1 else 0)
                        put("allow", it.allow.toString())
                        put("deny", it.deny.toString())
                    }
                }
            }
        }, reason),
    )

    /** [slowmodeSeconds] is the wait between a member's messages, and [userLimit] applies to voice channels. */
    suspend fun editChannel(
        channelId: String, name: String? = null, topic: String? = null, reason: String? = null,
        nsfw: Boolean? = null, parentId: String? = null, slowmodeSeconds: Int? = null, userLimit: Int? = null,
    ) {
        call("PATCH", "/channels/$channelId", buildJsonObject {
            name?.let { put("name", it) }
            topic?.let { put("topic", it) }
            nsfw?.let { put("nsfw", it) }
            parentId?.let { put("parent_id", it) }
            slowmodeSeconds?.let { put("rate_limit_per_user", it) }
            userLimit?.let { put("user_limit", it) }
        }, reason)
    }

    suspend fun moveChannel(guildId: String, channelId: String, position: Int) {
        call("PATCH", "/guilds/$guildId/channels", positions(channelId, position))
    }

    /** Allows and denies permissions for one role, or one member, in a channel. */
    suspend fun setPermissions(
        channelId: String, id: String, member: Boolean = false, allow: Set<Permission> = emptySet(),
        deny: Set<Permission> = emptySet(), reason: String? = null,
    ) {
        call("PUT", "/channels/$channelId/permissions/$id", buildJsonObject {
            put("type", if (member) 1 else 0)
            put("allow", bits(allow).toString())
            put("deny", bits(deny).toString())
        }, reason)
    }

    suspend fun removePermissions(channelId: String, id: String, reason: String? = null) {
        call("DELETE", "/channels/$channelId/permissions/$id", reason = reason)
    }

    /** Copies posts of an announcement channel into [targetChannelId]. */
    suspend fun follow(channelId: String, targetChannelId: String) {
        call("POST", "/channels/$channelId/followers", buildJsonObject { put("webhook_channel_id", targetChannelId) })
    }

    /** Reorders channels, or moves them between categories, in one request. */
    suspend fun moveChannels(guildId: String, moves: List<ChannelMove>, reason: String? = null) {
        val body = buildJsonArray {
            moves.forEach { move ->
                addJsonObject {
                    put("id", move.channelId)
                    move.position?.let { put("position", it) }
                    move.parentId?.let { put("parent_id", it) }
                    if (move.syncPermissions) put("lock_permissions", true)
                }
            }
        }
        rest.request("PATCH", "/guilds/$guildId/channels", body, reason = reason)
    }

    suspend fun deleteChannel(channelId: String, reason: String? = null) {
        rest.request("DELETE", "/channels/$channelId", reason = reason)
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

    // Servers, members and roles

    suspend fun guild(guildId: String): Guild = parseGuild(get("/guilds/$guildId?with_counts=true"))

    suspend fun user(userId: String): User = parseUser(get("/users/$userId"))

    suspend fun member(guildId: String, userId: String): Member = parseMember(get("/guilds/$guildId/members/$userId"), guildId = guildId)

    suspend fun roles(guildId: String): List<Role> = list("/guilds/$guildId/roles").map(::parseRole)

    suspend fun createRole(
        guildId: String, name: String, permissions: Set<Permission> = emptySet(), reason: String? = null,
    ): Role = parseRole(
        rest.request("POST", "/guilds/$guildId/roles", buildJsonObject {
            put("name", name)
            put("permissions", permissions.fold(0L) { all, p -> all or p.bit }.toString())
        }, reason = reason) as JsonObject,
    )

    suspend fun deleteRole(guildId: String, roleId: String, reason: String? = null) {
        rest.request("DELETE", "/guilds/$guildId/roles/$roleId", reason = reason)
    }

    suspend fun addRole(guildId: String, userId: String, roleId: String, reason: String? = null) {
        rest.request("PUT", "/guilds/$guildId/members/$userId/roles/$roleId", reason = reason)
    }

    suspend fun removeRole(guildId: String, userId: String, roleId: String, reason: String? = null) {
        rest.request("DELETE", "/guilds/$guildId/members/$userId/roles/$roleId", reason = reason)
    }

    // Moderation

    suspend fun kick(guildId: String, userId: String, reason: String? = null) {
        rest.request("DELETE", "/guilds/$guildId/members/$userId", reason = reason)
    }

    suspend fun ban(guildId: String, userId: String, reason: String? = null, deleteMessages: Duration = Duration.ZERO) {
        if (deleteMessages > 7.days) throw KiwiException("Only the last 7 days of messages can be deleted")
        rest.request("PUT", "/guilds/$guildId/bans/$userId", buildJsonObject {
            put("delete_message_seconds", deleteMessages.inWholeSeconds)
        }, reason = reason)
    }

    suspend fun unban(guildId: String, userId: String, reason: String? = null) {
        rest.request("DELETE", "/guilds/$guildId/bans/$userId", reason = reason)
    }

    /** Stops a member from talking for [duration], 28 days at most. */
    suspend fun timeout(guildId: String, userId: String, duration: Duration, reason: String? = null) {
        if (duration > 28.days) throw KiwiException("A timeout is 28 days at most")
        val until = Instant.now().plus(duration.toJavaDuration()).toString()
        editMember(guildId, userId, "communication_disabled_until", JsonPrimitive(until), reason)
    }

    suspend fun removeTimeout(guildId: String, userId: String, reason: String? = null) {
        editMember(guildId, userId, "communication_disabled_until", JsonNull, reason)
    }

    /** null restores the username. */
    suspend fun setNickname(guildId: String, userId: String, nick: String?, reason: String? = null) {
        editMember(guildId, userId, "nick", nick?.let(::JsonPrimitive) ?: JsonNull, reason)
    }

    /** Any endpoint that has no helper yet. */
    suspend fun request(method: String, path: String, body: JsonElement? = null): JsonElement? =
        rest.request(method, path, body)

    private suspend fun post(path: String, body: JsonObject, files: List<Upload>): Message =
        parseMessage(rest.request("POST", path, body, files) as JsonObject)

    private fun reaction(emoji: String) = encode(Emoji.of(emoji).reaction)
}
