package io.github.kiwiwhale.kiwi.discord.channel

import io.github.kiwiwhale.kiwi.discord.entity.Channel
import io.github.kiwiwhale.kiwi.discord.entity.ChannelType

/** A voice or stage channel. To play or record in it, use kiwi-voice or kiwi-lavalink. */
class VoiceChannel(channel: Channel) : MessageChannel(channel) {
    val bitrate: Int? get() = channel.bitrate
    val userLimit: Int get() = channel.userLimit ?: 0
    val region: String? get() = channel.rtcRegion
    val isStage: Boolean get() = channel.type == ChannelType.STAGE.code
}
