package io.github.kiwiwhale.kiwi.lavalink.player

/**
 * Published with `@EventListener` before a player that was playing before a restart starts again:
 * collect its events here. Needs `kiwi.lavalink.restore=true`.
 */
data class PlayerRestored(val guildId: String, val channelId: String, val player: LavalinkPlayer)
