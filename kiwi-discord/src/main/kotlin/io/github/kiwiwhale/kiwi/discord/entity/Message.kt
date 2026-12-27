package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.instant
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.objects
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.internal.strings
import io.github.kiwiwhale.kiwi.discord.message.Embed
import kotlinx.serialization.json.JsonObject
import java.time.Instant

data class Attachment(val id: String, val filename: String, val url: String, val size: Int, val contentType: String?)

data class Message(
    val id: String,
    val channelId: String,
    val guildId: String?,
    val author: User?,
    val content: String,
    val attachments: List<Attachment> = emptyList(),
    val mentions: List<User> = emptyList(),
    /** The message this one replies to. */
    val replyTo: String? = null,
    val editedAt: Instant? = null,
    val pinned: Boolean = false,
    val reactions: List<Reaction> = emptyList(),
    val poll: Poll? = null,
    /** Discord's number for the kind of message, see [type]. */
    val typeCode: Int = 0,
    val flags: Int = 0,
    val embeds: List<Embed> = emptyList(),
    /** Buttons, menus and layout blocks, as a tree. */
    val components: List<MessageComponent> = emptyList(),
    val stickers: List<MessageSticker> = emptyList(),
    /** The message replied to, when Discord sends it along. */
    val referencedMessage: Message? = null,
    /** What a forwarded message carries. */
    val forwarded: List<ForwardedMessage> = emptyList(),
    val mentionedRoleIds: List<String> = emptyList(),
    val mentionsEveryone: Boolean = false,
    val webhookId: String? = null,
    val applicationId: String? = null,
    /** The thread started from this message. */
    val thread: Channel? = null,
) {
    val type: MessageType get() = MessageType.of(typeCode)
    val isEphemeral: Boolean get() = flags and 64 != 0
    val isForward: Boolean get() = forwarded.isNotEmpty()

    /** Every component, including the ones inside rows and containers. */
    fun allComponents(): List<MessageComponent> = components.flatMap { it.flatten() }

    fun mentions(userId: String): Boolean = mentions.any { it.id == userId }

    val createdAt: Instant get() = snowflakeTime(id)

    /** The link that jumps to this message. */
    val url: String get() = "https://discord.com/channels/${guildId ?: "@me"}/$channelId/$id"
}

internal fun parseAttachment(json: JsonObject) = Attachment(
    json.string("id"), json.string("filename"), json.string("url"), json.int("size") ?: 0,
    json.stringOrNull("content_type"),
)

internal fun parseMessage(json: JsonObject): Message = Message(
    json.string("id"), json.string("channel_id"), json.stringOrNull("guild_id"),
    json.obj("author")?.let(::parseUser), json.string("content"),
    attachments = json.objects("attachments").map(::parseAttachment),
    mentions = json.objects("mentions").map(::parseUser),
    replyTo = json.obj("message_reference")?.stringOrNull("message_id"),
    editedAt = json.instant("edited_timestamp"),
    pinned = json.flag("pinned"),
    reactions = json.objects("reactions").map(::parseReaction),
    poll = json.obj("poll")?.let(::parsePoll),
    typeCode = json.int("type") ?: 0,
    flags = json.int("flags") ?: 0,
    embeds = json.objects("embeds").map(::Embed),
    components = json.objects("components").map(::parseComponent),
    stickers = json.objects("sticker_items").map(::parseMessageSticker),
    referencedMessage = json.obj("referenced_message")?.let(::parseMessage),
    forwarded = json.objects("message_snapshots").mapNotNull { it.obj("message") }.map(::parseForwarded),
    mentionedRoleIds = json.strings("mention_roles"),
    mentionsEveryone = json.flag("mention_everyone"),
    webhookId = json.stringOrNull("webhook_id"),
    applicationId = json.stringOrNull("application_id"),
    thread = json.obj("thread")?.let { parseChannel(it) },
)
