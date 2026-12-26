package io.github.kiwiwhale.kiwi.discord

import io.github.kiwiwhale.kiwi.KiwiException
import kotlinx.serialization.json.JsonObject
import java.time.Instant

data class User(
    val id: String,
    val username: String,
    val globalName: String? = null,
    val bot: Boolean = false,
    /** The image hash, see [avatarUrl]. */
    val avatar: String? = null,
) {
    val displayName: String get() = globalName ?: username
    val mention: String get() = "<@$id>"
    val createdAt: Instant get() = snowflakeTime(id)

    fun avatarUrl(size: Int = 1024): String = avatar?.let { image("avatars/$id", it, size) } ?: defaultAvatar(id)
}

data class Member(
    val user: User,
    val nick: String? = null,
    val roleIds: List<String> = emptyList(),
    /** Filled in by interactions. For anything else, ask the cache with `bot.cache.permissions`. */
    val permissions: Long = 0,
    val joinedAt: Instant? = null,
    val timedOutUntil: Instant? = null,
    /** An avatar for this server only. */
    val avatar: String? = null,
) {
    val displayName: String get() = nick ?: user.displayName
    val mention: String get() = user.mention

    /** The server avatar if there is one, otherwise the account's. */
    fun avatarUrl(guildId: String, size: Int = 1024): String =
        avatar?.let { image("guilds/$guildId/users/${user.id}/avatars", it, size) } ?: user.avatarUrl(size)

    fun has(permission: Permission): Boolean =
        permissions and Permission.ADMINISTRATOR.bit != 0L || permissions and permission.bit != 0L
}

data class Role(
    val id: String,
    val name: String,
    val permissions: Long = 0,
    val color: Int = 0,
    val position: Int = 0,
    val hoist: Boolean = false,
    val mentionable: Boolean = false,
    /** Created by an integration, so it can't be given out by hand. */
    val managed: Boolean = false,
) {
    val mention: String get() = "<@&$id>"
}

/** Allows and denies for one role or member in a channel. */
data class PermissionOverwrite(val id: String, val member: Boolean, val allow: Long = 0, val deny: Long = 0)

data class Channel(
    val id: String,
    val name: String,
    val type: Int,
    val guildId: String? = null,
    /** The category, or for a thread the channel it is in. */
    val parentId: String? = null,
    val topic: String? = null,
    val position: Int = 0,
    val nsfw: Boolean = false,
    val overwrites: List<PermissionOverwrite> = emptyList(),
    val flags: Int = 0,
) {
    val mention: String get() = "<#$id>"

    /**
     * The bot can't see this channel. The gateway still mentions it, but only [id], [type],
     * [position] and [parentId] are real.
     */
    val isHidden: Boolean get() = flags and (1 shl 17) != 0
    val isThread: Boolean get() = type in 10..12
}

enum class ChannelType(internal val code: Int) {
    TEXT(0), DIRECT(1), VOICE(2), CATEGORY(4), ANNOUNCEMENT(5), ANNOUNCEMENT_THREAD(10), PUBLIC_THREAD(11),
    PRIVATE_THREAD(12), STAGE(13), FORUM(15), MEDIA(16),
}

data class Guild(
    val id: String,
    val name: String,
    val ownerId: String,
    /** Approximate when read over REST. */
    val memberCount: Int,
    val description: String? = null,
    val icon: String? = null,
    val boostCount: Int = 0,
) {
    fun iconUrl(size: Int = 1024): String? = icon?.let { image("icons/$id", it, size) }
}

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

/** The value of an option that accepts a user or a role. Exactly one of the two is set. */
data class Mentionable(val user: User?, val role: Role?) {
    val id: String get() = user?.id ?: role!!.id
    val mention: String get() = if (role != null) "<@&$id>" else "<@$id>"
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
    val editedAt: Instant? = null,
    val pinned: Boolean = false,
    val reactions: List<Reaction> = emptyList(),
    val poll: Poll? = null,
) {
    fun mentions(userId: String): Boolean = mentions.any { it.id == userId }

    val createdAt: Instant get() = snowflakeTime(id)

    /** The link that jumps to this message. */
    val url: String get() = "https://discord.com/channels/${guildId ?: "@me"}/$channelId/$id"
}

enum class Permission(shift: Int) {
    CREATE_INVITE(0), KICK_MEMBERS(1), BAN_MEMBERS(2), ADMINISTRATOR(3), MANAGE_CHANNELS(4), MANAGE_GUILD(5),
    ADD_REACTIONS(6), VIEW_AUDIT_LOG(7), PRIORITY_SPEAKER(8), STREAM(9), VIEW_CHANNEL(10), SEND_MESSAGES(11),
    SEND_TTS_MESSAGES(12), MANAGE_MESSAGES(13), EMBED_LINKS(14), ATTACH_FILES(15), READ_MESSAGE_HISTORY(16),
    MENTION_EVERYONE(17), USE_EXTERNAL_EMOJIS(18), VIEW_GUILD_INSIGHTS(19), CONNECT(20), SPEAK(21),
    MUTE_MEMBERS(22), DEAFEN_MEMBERS(23), MOVE_MEMBERS(24), USE_VOICE_ACTIVITY(25), CHANGE_NICKNAME(26),
    MANAGE_NICKNAMES(27), MANAGE_ROLES(28), MANAGE_WEBHOOKS(29), MANAGE_GUILD_EXPRESSIONS(30),
    USE_APPLICATION_COMMANDS(31), REQUEST_TO_SPEAK(32), MANAGE_EVENTS(33), MANAGE_THREADS(34),
    CREATE_PUBLIC_THREADS(35), CREATE_PRIVATE_THREADS(36), USE_EXTERNAL_STICKERS(37), SEND_MESSAGES_IN_THREADS(38),
    USE_EMBEDDED_ACTIVITIES(39), MODERATE_MEMBERS(40), VIEW_MONETIZATION_ANALYTICS(41), USE_SOUNDBOARD(42),
    CREATE_GUILD_EXPRESSIONS(43), CREATE_EVENTS(44), USE_EXTERNAL_SOUNDS(45), SEND_VOICE_MESSAGES(46),
    SET_VOICE_CHANNEL_STATUS(48), SEND_POLLS(49), USE_EXTERNAL_APPS(50), PIN_MESSAGES(51), BYPASS_SLOWMODE(52);

    val bit: Long = 1L shl shift

    companion object {
        val ALL: Set<Permission> = entries.toSet()

        fun of(bits: Long): Set<Permission> = entries.filterTo(LinkedHashSet()) { bits and it.bit != 0L }
    }
}

enum class Intent(shift: Int, val privileged: Boolean = false) {
    GUILDS(0), GUILD_MEMBERS(1, true), GUILD_MODERATION(2), GUILD_EXPRESSIONS(3), GUILD_INTEGRATIONS(4),
    GUILD_WEBHOOKS(5), GUILD_INVITES(6), GUILD_VOICE_STATES(7), GUILD_PRESENCES(8, true), GUILD_MESSAGES(9),
    GUILD_MESSAGE_REACTIONS(10), GUILD_MESSAGE_TYPING(11), DIRECT_MESSAGES(12), DIRECT_MESSAGE_REACTIONS(13),
    DIRECT_MESSAGE_TYPING(14), MESSAGE_CONTENT(15, true), GUILD_SCHEDULED_EVENTS(16),
    AUTO_MODERATION_CONFIGURATION(20), AUTO_MODERATION_EXECUTION(21), GUILD_MESSAGE_POLLS(24),
    DIRECT_MESSAGE_POLLS(25);

    val bit: Int = 1 shl shift
}

internal fun parseUser(json: JsonObject) =
    User(
        json.string("id"), json.string("username"), json.stringOrNull("global_name"), json.flag("bot"),
        json.stringOrNull("avatar"),
    )

internal fun parseMember(json: JsonObject, user: JsonObject? = json.obj("user")) = Member(
    user = user?.let(::parseUser) ?: User("", ""),
    nick = json.stringOrNull("nick"),
    roleIds = json.strings("roles"),
    permissions = json.long("permissions"),
    joinedAt = json.instant("joined_at"),
    timedOutUntil = json.instant("communication_disabled_until"),
    avatar = json.stringOrNull("avatar"),
)

internal fun parseRole(json: JsonObject) = Role(
    json.string("id"), json.string("name"), json.long("permissions"), json.int("color") ?: 0,
    json.int("position") ?: 0, json.flag("hoist"), json.flag("mentionable"), json.flag("managed"),
)

internal fun parseGuild(json: JsonObject) = Guild(
    json.string("id"), json.string("name"), json.string("owner_id"),
    json.int("member_count") ?: json.int("approximate_member_count") ?: 0,
    json.stringOrNull("description"), json.stringOrNull("icon"), json.int("premium_subscription_count") ?: 0,
)

internal fun parseChannel(json: JsonObject, guildId: String? = null) = Channel(
    json.string("id"), json.string("name"), json.int("type") ?: 0,
    guildId = json.stringOrNull("guild_id") ?: guildId,
    parentId = json.stringOrNull("parent_id"),
    topic = json.stringOrNull("topic"),
    position = json.int("position") ?: 0,
    nsfw = json.flag("nsfw"),
    overwrites = json.objects("permission_overwrites").map {
        PermissionOverwrite(it.string("id"), member = it.int("type") == 1, it.long("allow"), it.long("deny"))
    },
    flags = json.int("flags") ?: 0,
)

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
    editedAt = json.instant("edited_timestamp"),
    pinned = json.flag("pinned"),
    reactions = json.objects("reactions").map(::parseReaction),
    poll = json.obj("poll")?.let(::parsePoll),
)
