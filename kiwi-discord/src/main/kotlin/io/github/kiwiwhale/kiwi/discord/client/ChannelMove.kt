package io.github.kiwiwhale.kiwi.discord.client

/** Where a channel should go. [syncPermissions] copies the new category's permissions. */
data class ChannelMove(
    val channelId: String,
    val position: Int? = null,
    val parentId: String? = null,
    val syncPermissions: Boolean = false,
)
