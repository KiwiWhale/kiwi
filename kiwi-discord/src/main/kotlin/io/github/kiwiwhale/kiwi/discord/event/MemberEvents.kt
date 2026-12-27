package io.github.kiwiwhale.kiwi.discord.event

import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.User

data class MemberJoin(val guildId: String, val member: Member) : DiscordEvent

data class MemberUpdate(val guildId: String, val member: Member, val old: Member? = null) : DiscordEvent

/** [member] is what was cached before they left. */
data class MemberLeave(val guildId: String, val user: User, val member: Member? = null) : DiscordEvent
