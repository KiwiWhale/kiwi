package io.github.kiwiwhale.kiwi.discord.cache

import io.github.kiwiwhale.kiwi.discord.entity.Guild
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.message.KiwiDsl

/** Which members stay in memory. The bot itself always does. */
fun interface MemberCachePolicy {
    fun keep(member: Member, guild: Guild, inVoice: Boolean): Boolean

    infix fun or(other: MemberCachePolicy) =
        MemberCachePolicy { m, g, v -> keep(m, g, v) || other.keep(m, g, v) }

    infix fun and(other: MemberCachePolicy) =
        MemberCachePolicy { m, g, v -> keep(m, g, v) && other.keep(m, g, v) }

    companion object {
        val ALL = MemberCachePolicy { _, _, _ -> true }
        val NONE = MemberCachePolicy { _, _, _ -> false }

        /** Members connected to a voice channel. */
        val VOICE = MemberCachePolicy { _, _, inVoice -> inVoice }
        val OWNER = MemberCachePolicy { member, guild, _ -> member.user.id == guild.ownerId }
    }
}

/** What `bot.cache` keeps. Turning things off saves memory in large bots. */
@KiwiDsl
class CacheConfig {
    var members: MemberCachePolicy = MemberCachePolicy.ALL
    var presences: Boolean = true
    var emojis: Boolean = true
    var stickers: Boolean = true

    /** How many recent messages `bot.cache.message` remembers. 0 turns it off. */
    var messages: Int = 1000
}
