package io.github.kiwiwhale.kiwi.discord.settings

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.store.Store
import io.github.kiwiwhale.kiwi.store.decodeData
import io.github.kiwiwhale.kiwi.store.encodeData
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass

/**
 * Settings that differ from server to server, kept in the [Store]. Describe them with a data class
 * whose constructor properties all have defaults.
 */
class GuildSettings internal constructor(private val store: Store) {
    private val names = ConcurrentHashMap<String, KClass<*>>()

    inline fun <reified T : Any> get(guildId: String?): T = get(T::class, guildId)

    fun <T : Any> get(type: KClass<T>, guildId: String?): T =
        decodeData(type, guildId?.let { store[key(type, it)] })

    inline fun <reified T : Any> update(guildId: String, noinline change: (T) -> T): T = update(T::class, guildId, change)

    /** Reads, changes and writes in one step. */
    fun <T : Any> update(type: KClass<T>, guildId: String, change: (T) -> T): T {
        var result: T? = null
        store.update(key(type, guildId)) { saved -> encodeData(type, change(decodeData(type, saved)).also { result = it }) }
        return result!!
    }

    inline fun <reified T : Any> reset(guildId: String) = reset(T::class, guildId)

    fun reset(type: KClass<*>, guildId: String) = store.remove(key(type, guildId))

    private fun key(type: KClass<*>, guildId: String): String {
        val name = type.simpleName ?: throw KiwiException("Settings need a named class")
        val other = names.putIfAbsent(name, type)
        if (other != null && other != type) throw KiwiException("Two settings classes are called $name")
        return "guild.$guildId.$name"
    }
}
