package io.github.kiwiwhale.kiwi.discord.bot

import io.github.kiwiwhale.kiwi.discord.context.CallContext

/** One of the bots that can be sent into a voice channel. */
class Worker internal constructor(val bot: DiscordBot, val number: Int) {
    internal val reserved = java.util.concurrent.ConcurrentHashMap<String, String>()

    val id: String? get() = bot.cache.self?.id
    val name: String get() = bot.cache.self?.username ?: "worker $number"

    /** The voice channel this worker is in, or is about to join, in a server. */
    fun channelIn(guildId: String): String? =
        id?.let { bot.cache.voiceState(guildId, it)?.channelId } ?: reserved[guildId]

    /** Frees a worker claimed with [Workers.claim]. kiwi-voice calls it when the worker leaves. */
    fun release(guildId: String) {
        reserved.remove(guildId)
    }
}

/**
 * Hands out the bots listed in `discord.workers`, one per voice channel. Commands stay on the
 * main bot. Without workers the main bot is the only one.
 */
class Workers internal constructor(private val main: DiscordBot) {
    val all: List<Worker> =
        main.workerBots.ifEmpty { listOf(main) }.mapIndexed { index, bot -> Worker(bot, index + 1) }

    /** The voice channel of whoever made the call. */
    fun channelOf(context: CallContext): String? =
        context.guildId?.let { main.cache.voiceState(it, context.user.id)?.channelId }

    fun find(guildId: String, channelId: String): Worker? = all.firstOrNull { it.channelIn(guildId) == channelId }

    fun find(context: CallContext): Worker? = channelOf(context)?.let { find(context.guildId!!, it) }

    /** The worker already in the channel, else a free one now reserved for it, else null. */
    @Synchronized
    fun claim(guildId: String, channelId: String): Worker? {
        find(guildId, channelId)?.let { return it }
        val free = all.firstOrNull { it.channelIn(guildId) == null && it.bot.isIn(guildId) } ?: return null
        free.reserved[guildId] = channelId
        return free
    }

    /** Claims for the caller's channel. Null if they aren't in one or every worker is busy. */
    fun claim(context: CallContext): Worker? = channelOf(context)?.let { claim(context.guildId!!, it) }
}
