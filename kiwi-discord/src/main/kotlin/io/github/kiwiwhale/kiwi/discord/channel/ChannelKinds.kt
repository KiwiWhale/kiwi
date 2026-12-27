package io.github.kiwiwhale.kiwi.discord.channel

import io.github.kiwiwhale.kiwi.discord.entity.ChannelType
import kotlin.reflect.KClass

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
