package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import kotlinx.serialization.json.JsonObject

data class User(val id: String, val username: String, val globalName: String? = null, val bot: Boolean = false) {
    val displayName: String get() = globalName ?: username
    val mention: String get() = "<@$id>"
}

data class Member(
    val user: User,
    val nick: String? = null,
    val roleIds: List<String> = emptyList(),
    val permissions: Long = 0,
) {
    val displayName: String get() = nick ?: user.displayName

    fun has(permission: Permission): Boolean =
        permissions and Permission.ADMINISTRATOR.bit != 0L || permissions and permission.bit != 0L
}

data class Role(val id: String, val name: String, val permissions: Long = 0)

data class Channel(val id: String, val name: String, val type: Int) {
    val mention: String get() = "<#$id>"
}

enum class ChannelType(internal val code: Int) { TEXT(0), VOICE(2), CATEGORY(4), ANNOUNCEMENT(5), FORUM(15) }

/** [memberCount] is approximate. */
data class Guild(val id: String, val name: String, val ownerId: String, val memberCount: Int)

/** Anyone holding the token can post, so treat the URL like a password. */
class Webhook(val id: String, internal val token: String) {
    internal val path: String get() = "/webhooks/$id/$token"

    override fun toString() = "Webhook($id)"

    companion object {
        /** Reads the URL copied from a channel's integration settings. */
        fun fromUrl(url: String): Webhook {
            val match = Regex("https://(?:\\w+\\.)?discord(?:app)?\\.com/api/(?:v\\d+/)?webhooks/(\\d+)/([\\w-]+)/?")
                .matchEntire(url.trim()) ?: throw KiwiException("Not a Discord webhook URL")
            return Webhook(match.groupValues[1], match.groupValues[2])
        }
    }
}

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
) {
    fun mentions(userId: String): Boolean = mentions.any { it.id == userId }
}

enum class Permission(shift: Int) {
    CREATE_INVITE(0), KICK_MEMBERS(1), BAN_MEMBERS(2), ADMINISTRATOR(3), MANAGE_CHANNELS(4), MANAGE_GUILD(5),
    ADD_REACTIONS(6), VIEW_AUDIT_LOG(7), VIEW_CHANNEL(10), SEND_MESSAGES(11), MANAGE_MESSAGES(13),
    EMBED_LINKS(14), ATTACH_FILES(15), READ_MESSAGE_HISTORY(16), MENTION_EVERYONE(17), MANAGE_NICKNAMES(27),
    MANAGE_ROLES(28), MANAGE_WEBHOOKS(29), MANAGE_GUILD_EXPRESSIONS(30), USE_APPLICATION_COMMANDS(31),
    MANAGE_EVENTS(33), MANAGE_THREADS(34), CREATE_PUBLIC_THREADS(35), CREATE_PRIVATE_THREADS(36),
    SEND_MESSAGES_IN_THREADS(38), MODERATE_MEMBERS(40), SEND_POLLS(49), PIN_MESSAGES(51), BYPASS_SLOWMODE(52);

    val bit: Long = 1L shl shift
}

enum class Intent(shift: Int, val privileged: Boolean = false) {
    GUILDS(0), GUILD_MEMBERS(1, true), GUILD_MODERATION(2), GUILD_VOICE_STATES(7), GUILD_PRESENCES(8, true),
    GUILD_MESSAGES(9), GUILD_MESSAGE_REACTIONS(10), DIRECT_MESSAGES(12), DIRECT_MESSAGE_REACTIONS(13),
    MESSAGE_CONTENT(15, true);

    val bit: Int = 1 shl shift
}

internal fun parseUser(json: JsonObject) =
    User(json.string("id"), json.string("username"), json.stringOrNull("global_name"), json.flag("bot"))

internal fun parseMember(json: JsonObject, user: JsonObject? = json.obj("user")) = Member(
    user = user?.let(::parseUser) ?: User("", ""),
    nick = json.stringOrNull("nick"),
    roleIds = json.strings("roles"),
    permissions = json.stringOrNull("permissions")?.toLongOrNull() ?: 0,
)

internal fun parseRole(json: JsonObject) =
    Role(json.string("id"), json.string("name"), json.stringOrNull("permissions")?.toLongOrNull() ?: 0)

internal fun parseGuild(json: JsonObject) = Guild(
    json.string("id"), json.string("name"), json.string("owner_id"), json.int("approximate_member_count") ?: 0,
)

internal fun parseChannel(json: JsonObject) = Channel(json.string("id"), json.string("name"), json.int("type") ?: 0)

internal fun parseAttachment(json: JsonObject) = Attachment(
    json.string("id"), json.string("filename"), json.string("url"), json.int("size") ?: 0,
    json.stringOrNull("content_type"),
)

internal fun parseMessage(json: JsonObject) = Message(
    json.string("id"), json.string("channel_id"), json.stringOrNull("guild_id"),
    json.obj("author")?.let(::parseUser), json.string("content"),
    attachments = json.objects("attachments").map(::parseAttachment),
    mentions = json.objects("mentions").map(::parseUser),
    replyTo = json.obj("message_reference")?.stringOrNull("message_id"),
)
