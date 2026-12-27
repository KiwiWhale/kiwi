package io.github.kiwiwhale.kiwi.discord.context

import io.github.kiwiwhale.kiwi.discord.client.DiscordClient
import io.github.kiwiwhale.kiwi.discord.entity.Member
import io.github.kiwiwhale.kiwi.discord.entity.User
import io.github.kiwiwhale.kiwi.discord.message.OutgoingMessage
import kotlin.reflect.KClass
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** Who is using the bot and where, whether by a slash command, a component or a `!command`. */
interface CallContext {
    val user: User
    val member: Member?
    val guildId: String?
    val channelId: String?
    val client: DiscordClient

    /** A text from the lang files, with each `{name}` filled in. */
    fun t(key: String, vararg values: Pair<String, Any?>): String
}

/** This server's settings. The defaults of [T] apply where nothing was saved, and in direct messages. */
inline fun <reified T : Any> CallContext.settings(): T = settings(T::class)

fun <T : Any> CallContext.settings(type: KClass<T>): T = client.guildSettings.get(type, guildId)

/** Changes and saves this server's settings. */
inline fun <reified T : Any> CallContext.updateSettings(noinline change: (T) -> T): T =
    updateSettings(T::class, change)

fun <T : Any> CallContext.updateSettings(type: KClass<T>, change: (T) -> T): T {
    val guild = guildId ?: throw io.github.kiwiwhale.kiwi.KiwiException("Settings can only be changed in a server")
    return client.guildSettings.update(type, guild, change)
}

/** Sends a direct message to [to], the caller unless said otherwise. false when they don't accept it. */
suspend fun CallContext.dm(text: String, to: User = user): Boolean = client.tryDirectMessage(to.id, text) != null

suspend fun CallContext.dm(message: OutgoingMessage, to: User = user): Boolean =
    client.tryDirectMessage(to.id, message) != null

/** Asks by direct message and returns the text of the answer, or null when none comes. */
suspend fun CallContext.askDm(question: String, timeout: Duration = 5.minutes, to: User = user): String? =
    client.askDirectMessage(to.id, question, timeout)?.content
