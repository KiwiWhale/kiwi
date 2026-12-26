package io.github.kiwiwhale.kiwi.discord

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

data class Role(val id: String, val name: String)

data class Channel(val id: String, val name: String, val type: Int)

data class Attachment(val id: String, val filename: String, val url: String, val size: Int, val contentType: String?)

data class Message(
    val id: String,
    val channelId: String,
    val guildId: String?,
    val author: User?,
    val content: String,
)

enum class Permission(shift: Int) {
    CREATE_INVITE(0), KICK_MEMBERS(1), BAN_MEMBERS(2), ADMINISTRATOR(3), MANAGE_CHANNELS(4), MANAGE_GUILD(5),
    ADD_REACTIONS(6), VIEW_AUDIT_LOG(7), VIEW_CHANNEL(10), SEND_MESSAGES(11), MANAGE_MESSAGES(13),
    EMBED_LINKS(14), ATTACH_FILES(15), READ_MESSAGE_HISTORY(16), MENTION_EVERYONE(17), MANAGE_NICKNAMES(27),
    MANAGE_ROLES(28), MANAGE_WEBHOOKS(29), MANAGE_THREADS(34), MODERATE_MEMBERS(40);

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

internal fun parseRole(json: JsonObject) = Role(json.string("id"), json.string("name"))

internal fun parseChannel(json: JsonObject) = Channel(json.string("id"), json.string("name"), json.int("type") ?: 0)

internal fun parseAttachment(json: JsonObject) = Attachment(
    json.string("id"), json.string("filename"), json.string("url"), json.int("size") ?: 0,
    json.stringOrNull("content_type"),
)

internal fun parseMessage(json: JsonObject) = Message(
    json.string("id"), json.string("channel_id"), json.stringOrNull("guild_id"),
    json.obj("author")?.let(::parseUser), json.string("content"),
)
