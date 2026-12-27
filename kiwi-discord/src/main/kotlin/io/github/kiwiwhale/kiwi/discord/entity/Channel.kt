package io.github.kiwiwhale.kiwi.discord.entity

import io.github.kiwiwhale.kiwi.discord.internal.flag
import io.github.kiwiwhale.kiwi.discord.internal.int
import io.github.kiwiwhale.kiwi.discord.internal.long
import io.github.kiwiwhale.kiwi.discord.internal.obj
import io.github.kiwiwhale.kiwi.discord.internal.objects
import io.github.kiwiwhale.kiwi.discord.internal.string
import io.github.kiwiwhale.kiwi.discord.internal.stringOrNull
import io.github.kiwiwhale.kiwi.discord.internal.strings
import kotlinx.serialization.json.JsonObject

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
    /** Bits per second, for voice and stage channels. */
    val bitrate: Int? = null,
    /** 0 means no limit. */
    val userLimit: Int? = null,
    /** The wait between a member's messages. */
    val slowmodeSeconds: Int = 0,
    /** Who started the thread. */
    val ownerId: String? = null,
    val lastMessageId: String? = null,
    /** Voice region, null for automatic. */
    val rtcRegion: String? = null,
    /** Approximate, for threads. */
    val messageCount: Int? = null,
    /** Approximate, for threads. */
    val memberCount: Int? = null,
    val archived: Boolean = false,
    val locked: Boolean = false,
    val autoArchiveMinutes: Int? = null,
    /** The tags a forum or media channel offers. */
    val availableTags: List<ForumTag> = emptyList(),
    /** The tags put on a forum post. */
    val appliedTagIds: List<String> = emptyList(),
) {
    val mention: String get() = "<#$id>"

    /**
     * The bot can't see this channel. The gateway still mentions it, but only [id], [type],
     * [position] and [parentId] are real.
     */
    val isHidden: Boolean get() = flags and (1 shl 17) != 0
    val isThread: Boolean get() = type in 10..12
}

/** A label for posts in a forum. A [moderated] one needs MANAGE_THREADS to apply. */
data class ForumTag(
    val id: String, val name: String, val moderated: Boolean = false, val emoji: String? = null,
    val emojiId: String? = null,
)

enum class ChannelType(internal val code: Int) {
    TEXT(0), DIRECT(1), VOICE(2), CATEGORY(4), ANNOUNCEMENT(5), ANNOUNCEMENT_THREAD(10), PUBLIC_THREAD(11),
    PRIVATE_THREAD(12), STAGE(13), FORUM(15), MEDIA(16),
}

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
    bitrate = json.int("bitrate"),
    userLimit = json.int("user_limit"),
    slowmodeSeconds = json.int("rate_limit_per_user") ?: 0,
    ownerId = json.stringOrNull("owner_id"),
    lastMessageId = json.stringOrNull("last_message_id"),
    rtcRegion = json.stringOrNull("rtc_region"),
    messageCount = json.int("message_count"),
    memberCount = json.int("member_count"),
    archived = json.obj("thread_metadata")?.flag("archived") == true,
    locked = json.obj("thread_metadata")?.flag("locked") == true,
    autoArchiveMinutes = json.obj("thread_metadata")?.int("auto_archive_duration"),
    availableTags = json.objects("available_tags").map {
        ForumTag(
            it.string("id"), it.string("name"), it.flag("moderated"), it.stringOrNull("emoji_name"),
            it.stringOrNull("emoji_id")?.takeUnless { id -> id == "0" },
        )
    },
    appliedTagIds = json.strings("applied_tags"),
)
