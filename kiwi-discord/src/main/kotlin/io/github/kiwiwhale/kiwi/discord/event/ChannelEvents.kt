package io.github.kiwiwhale.kiwi.discord.event

import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.StageInstance

data class ChannelCreate(val channel: Channel) : DiscordEvent

data class ChannelUpdate(val channel: Channel, val old: Channel? = null) : DiscordEvent

data class ChannelDelete(val channel: Channel) : DiscordEvent

data class ChannelPinsUpdate(val channelId: String, val guildId: String?) : DiscordEvent

/** A thread was created, or the bot was added to one. */
/** [newlyCreated] is false when the bot was only added to an existing thread. */
data class ThreadCreate(val thread: Channel, val newlyCreated: Boolean = false) : DiscordEvent

data class ThreadUpdate(val thread: Channel, val old: Channel? = null) : DiscordEvent

data class ThreadDelete(val id: String, val guildId: String, val parentId: String?) : DiscordEvent

data class ThreadMembersUpdate(val threadId: String, val guildId: String, val added: List<String>, val removed: List<String>) : DiscordEvent

/** [channelId] is null when the user left voice. */
data class VoiceStateUpdate(
    val guildId: String?,
    val userId: String,
    val channelId: String?,
    val oldChannelId: String? = null,
    val sessionId: String = "",
) : DiscordEvent

/** Where to connect for voice. [endpoint] is null while Discord moves the voice server. */
data class VoiceServerUpdate(val guildId: String, val token: String, val endpoint: String?) : DiscordEvent

data class VoiceChannelEffect(
    val guildId: String, val channelId: String, val userId: String, val emoji: String?, val soundId: String?,
) : DiscordEvent

data class StageInstanceCreate(val stage: StageInstance) : DiscordEvent

data class StageInstanceUpdate(val stage: StageInstance) : DiscordEvent

data class StageInstanceDelete(val stage: StageInstance) : DiscordEvent

/** Only bots are left with this one in its voice channel, and have been for `discord.aloneAfter`. */
data class VoiceEmpty(val guildId: String, val channelId: String) : DiscordEvent
