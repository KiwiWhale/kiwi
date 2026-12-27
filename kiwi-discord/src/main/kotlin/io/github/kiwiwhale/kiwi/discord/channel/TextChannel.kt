package io.github.kiwiwhale.kiwi.discord.channel

import io.github.kiwiwhale.kiwi.discord.action.currentClient
import io.github.kiwiwhale.kiwi.discord.entity.Channel

/** A text or announcement channel. */
class TextChannel(channel: Channel) : MessageChannel(channel) {
    val topic: String? get() = channel.topic
    val slowmodeSeconds: Int get() = channel.slowmodeSeconds
    val nsfw: Boolean get() = channel.nsfw

    suspend fun createThread(name: String, private: Boolean = false): ThreadChannel =
        ThreadChannel(currentClient().createThread(id, name, private))
}
