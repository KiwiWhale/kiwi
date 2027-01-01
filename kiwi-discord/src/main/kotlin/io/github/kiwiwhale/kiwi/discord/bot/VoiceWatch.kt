package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.discord.cache.Cache
import io.github.kiwiwhale.kiwi.discord.event.VoiceEmpty
import io.github.kiwiwhale.kiwi.quietly
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration

/** Notices when only bots are left with the bot in a voice channel. */
internal class VoiceWatch(
    private val cache: Cache,
    private val scope: CoroutineScope,
    private val wait: Duration,
    private val empty: suspend (VoiceEmpty) -> Unit,
) {
    private val waiting = ConcurrentHashMap<String, Job>()

    fun check(guildId: String) {
        if (alone(guildId) == null) {
            waiting.remove(guildId)?.cancel()
            return
        }
        waiting.computeIfAbsent(guildId) {
            scope.launch {
                // Someone who only switches channels and back doesn't count.
                delay(wait)
                // Removed first: leaving raises another event.
                waiting.remove(guildId)
                alone(guildId)?.let { channelId -> quietly("Voice") { empty(VoiceEmpty(guildId, channelId)) } }
            }
        }
    }

    /** The bot's channel, when nobody but bots is in it. */
    private fun alone(guildId: String): String? {
        val self = cache.self?.id ?: return null
        val channel = cache.voiceState(guildId, self)?.channelId ?: return null
        return channel.takeIf { cache.voiceMembers(it).none { member -> !member.user.bot } }
    }
}
