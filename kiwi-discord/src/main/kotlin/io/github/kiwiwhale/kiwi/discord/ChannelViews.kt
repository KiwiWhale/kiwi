package io.github.kiwiwhale.kiwi.discord

import kotlinx.coroutines.flow.Flow
import kotlin.reflect.KClass

/**
 * A channel seen as its kind, with what that kind can do. Take one as a command parameter and Discord only
 * offers channels of that kind, or get one with [Channel.typed].
 */
sealed class TypedChannel(val channel: Channel) {
    val id: String get() = channel.id
    val name: String get() = channel.name
    val guildId: String? get() = channel.guildId
    val mention: String get() = channel.mention

    suspend fun delete(reason: String? = null) = channel.delete(reason)

    override fun equals(other: Any?) = other is TypedChannel && other.channel == channel

    override fun hashCode() = channel.hashCode()

    override fun toString() = "${this::class.simpleName}($name)"
}

/** A channel with a chat: text, announcement, voice, stage, thread or direct. */
sealed class MessageChannel(channel: Channel) : TypedChannel(channel) {
    suspend fun send(text: String): Message = channel.send(text)

    suspend fun send(message: OutgoingMessage): Message = channel.send(message)

    suspend fun send(block: MessageBuilder.() -> Unit): Message = channel.send(block)

    suspend fun message(messageId: String): Message = channel.message(messageId)

    fun history(): Flow<Message> = channel.history()

    suspend fun purge(count: Int, matching: (Message) -> Boolean = { true }): Int = channel.purge(count, matching)
}

/** A text or announcement channel. */
class TextChannel(channel: Channel) : MessageChannel(channel) {
    val topic: String? get() = channel.topic
    val slowmodeSeconds: Int get() = channel.slowmodeSeconds
    val nsfw: Boolean get() = channel.nsfw

    suspend fun createThread(name: String, private: Boolean = false): ThreadChannel =
        ThreadChannel(currentClient().createThread(id, name, private))
}

/** A voice or stage channel. To play or record in it, use kiwi-voice or kiwi-lavalink. */
class VoiceChannel(channel: Channel) : MessageChannel(channel) {
    val bitrate: Int? get() = channel.bitrate
    val userLimit: Int get() = channel.userLimit ?: 0
    val region: String? get() = channel.rtcRegion
    val isStage: Boolean get() = channel.type == ChannelType.STAGE.code
}

class ThreadChannel(channel: Channel) : MessageChannel(channel) {
    val parentId: String? get() = channel.parentId
    val archived: Boolean get() = channel.archived
    val locked: Boolean get() = channel.locked
    val appliedTagIds: List<String> get() = channel.appliedTagIds

    suspend fun join() = currentClient().joinThread(id)

    suspend fun leave() = currentClient().leaveThread(id)

    suspend fun addMember(userId: String) = currentClient().addThreadMember(id, userId)

    suspend fun removeMember(userId: String) = currentClient().removeThreadMember(id, userId)

    suspend fun archive(reason: String? = null) = currentClient().editThread(id, archived = true, reason = reason)

    suspend fun lock(reason: String? = null) = currentClient().editThread(id, locked = true, reason = reason)
}

class DirectChannel(channel: Channel) : MessageChannel(channel)

/** A forum or media channel. It holds posts, not messages. */
class ForumChannel(channel: Channel) : TypedChannel(channel) {
    val tags: List<ForumTag> get() = channel.availableTags

    /** [tagNames] are looked up in [tags]. */
    suspend fun post(name: String, message: OutgoingMessage, vararg tagNames: String): ThreadChannel {
        val ids = tagNames.map { wanted ->
            tags.firstOrNull { it.name.equals(wanted, ignoreCase = true) }?.id
                ?: throw io.github.kiwiwhale.kiwi.KiwiException("The forum has no tag '$wanted'")
        }
        return ThreadChannel(currentClient().createPost(id, name, message, ids))
    }

    suspend fun post(name: String, text: String, vararg tagNames: String): ThreadChannel =
        post(name, message { content = text }, *tagNames)
}

class CategoryChannel(channel: Channel) : TypedChannel(channel)

/** The channel as its kind, or null for a kind kiwi doesn't know. */
val Channel.typed: TypedChannel?
    get() = when (type) {
        0, 5 -> TextChannel(this)
        1, 3 -> DirectChannel(this)
        2, 13 -> VoiceChannel(this)
        4 -> CategoryChannel(this)
        10, 11, 12 -> ThreadChannel(this)
        15, 16 -> ForumChannel(this)
        else -> null
    }

/** `channel.asKind<VoiceChannel>()`, null if the channel is something else. */
inline fun <reified T : TypedChannel> Channel.asKind(): T? = typed as? T

/** The channel types Discord may offer for a parameter of this class, or null if it isn't a channel kind. */
internal fun channelKinds(kind: KClass<*>): List<ChannelType>? = when (kind) {
    TextChannel::class -> listOf(ChannelType.TEXT, ChannelType.ANNOUNCEMENT)
    VoiceChannel::class -> listOf(ChannelType.VOICE, ChannelType.STAGE)
    ThreadChannel::class ->
        listOf(ChannelType.ANNOUNCEMENT_THREAD, ChannelType.PUBLIC_THREAD, ChannelType.PRIVATE_THREAD)
    ForumChannel::class -> listOf(ChannelType.FORUM, ChannelType.MEDIA)
    CategoryChannel::class -> listOf(ChannelType.CATEGORY)
    MessageChannel::class -> listOf(
        ChannelType.TEXT, ChannelType.ANNOUNCEMENT, ChannelType.VOICE, ChannelType.STAGE,
        ChannelType.ANNOUNCEMENT_THREAD, ChannelType.PUBLIC_THREAD, ChannelType.PRIVATE_THREAD,
    )
    else -> null
}
