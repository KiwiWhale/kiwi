package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.*
import io.github.kiwiwhale.kiwi.discord.message.Embed
import kotlinx.serialization.json.JsonObject
import java.time.Instant

enum class MessageType(internal val code: Int) {
    DEFAULT(0), RECIPIENT_ADD(1), RECIPIENT_REMOVE(2), CALL(3), CHANNEL_NAME_CHANGE(4), CHANNEL_ICON_CHANGE(5),
    PINNED(6), MEMBER_JOIN(7), BOOST(8), BOOST_TIER_1(9), BOOST_TIER_2(10), BOOST_TIER_3(11), CHANNEL_FOLLOW(12),
    THREAD_CREATED(18), REPLY(19), SLASH_COMMAND(20), THREAD_STARTER(21), INVITE_REMINDER(22), CONTEXT_MENU(23),
    AUTO_MODERATION(24), ROLE_SUBSCRIPTION(25), STAGE_START(27), STAGE_END(28), STAGE_SPEAKER(29),
    STAGE_TOPIC(31), PURCHASE(44), POLL_RESULT(46),

    /** A kind kiwi has no name for, see [Message.typeCode]. */
    OTHER(-1);

    companion object {
        fun of(code: Int): MessageType = entries.firstOrNull { it.code == code } ?: OTHER
    }
}

/**
 * One part of a received message. [type] is Discord's number: 1 row, 2 button, 3 and 5 to 8 menus,
 * 9 section, 10 text, 12 gallery, 17 container, 24 collapsible, 25 overflow menu, 26 menu item. Inside a
 * collapsible each item is a part of type 0 with its label.
 */
data class MessageComponent(
    val type: Int,
    val customId: String? = null,
    /** A button's label. */
    val label: String? = null,
    /** A link button's address. */
    val url: String? = null,
    /** The text of a text block. */
    val content: String? = null,
    val disabled: Boolean = false,
    val children: List<MessageComponent> = emptyList(),
) {
    /** A button, or an item of an overflow menu. */
    val isButton: Boolean get() = type == 2 || type == 26
    val isMenu: Boolean get() = type == 3 || type in 5..8

    /** This and everything inside it. */
    fun flatten(): List<MessageComponent> = listOf(this) + children.flatMap { it.flatten() }
}

data class MessageSticker(val id: String, val name: String, val formatType: Int)

/** The copy a forward takes of another message. It has no author or id. */
data class ForwardedMessage(
    val content: String,
    val embeds: List<Embed>,
    val attachments: List<Attachment>,
    val components: List<MessageComponent>,
    val stickers: List<MessageSticker>,
    val createdAt: Instant?,
)

internal fun parseComponent(json: JsonObject): MessageComponent = MessageComponent(
    type = json.int("type") ?: 0,
    customId = json.stringOrNull("custom_id"),
    label = json.stringOrNull("label"),
    url = json.stringOrNull("url"),
    content = json.stringOrNull("content"),
    disabled = json.flag("disabled"),
    children = json.objects("components").map(::parseComponent) +
        listOfNotNull(json.obj("accessory")?.let(::parseComponent)) +
        json.objects("groups").flatMap { it.objects("components") }.map(::parseComponent) +
        // Gallery images are "items" too, but only a collapsible's have components.
        json.objects("items").filter { "components" in it }.map(::parseComponent),
)

internal fun parseMessageSticker(json: JsonObject) =
    MessageSticker(json.string("id"), json.string("name"), json.int("format_type") ?: 1)

internal fun parseForwarded(json: JsonObject) = ForwardedMessage(
    content = json.string("content"),
    embeds = json.objects("embeds").map(::Embed),
    attachments = json.objects("attachments").map(::parseAttachment),
    components = json.objects("components").map(::parseComponent),
    stickers = json.objects("sticker_items").map(::parseMessageSticker),
    createdAt = json.instant("timestamp"),
)
