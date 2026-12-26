package io.github.kiwiwhale.kiwi

import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.Properties
import kotlin.io.path.bufferedReader
import kotlin.io.path.bufferedWriter
import kotlin.io.path.exists

/**
 * A small persistent key-value store, injectable into any component.
 * Every change rewrites the file, so use a database for large or busy data.
 */
class Store(private val path: Path?) {
    private val values by lazy {
        Properties().also { properties ->
            if (path != null && path.exists()) path.bufferedReader().use(properties::load)
        }
    }

    @Synchronized
    operator fun get(key: String): String? = values.getProperty(key)

    fun getInt(key: String, default: Int = 0): Int = get(key)?.toIntOrNull() ?: default

    fun getLong(key: String, default: Long = 0): Long = get(key)?.toLongOrNull() ?: default

    fun getBoolean(key: String, default: Boolean = false): Boolean = get(key)?.toBooleanStrictOrNull() ?: default

    @Synchronized
    operator fun set(key: String, value: Any) {
        values.setProperty(key, value.toString())
        save()
    }

    @Synchronized
    fun remove(key: String) {
        if (values.remove(key) != null) save()
    }

    /** Reads and writes in one step, so concurrent commands don't lose updates. */
    @Synchronized
    fun update(key: String, transform: (String?) -> String): String =
        transform(values.getProperty(key)).also { set(key, it) }

    @Synchronized
    fun increment(key: String, by: Long = 1): Long = update(key) { ((it?.toLongOrNull() ?: 0) + by).toString() }.toLong()

    @Synchronized
    fun keys(prefix: String = ""): List<String> =
        values.stringPropertyNames().filter { it.startsWith(prefix) }.sorted()

    private fun save() {
        val target = path?.toAbsolutePath() ?: return
        Files.createDirectories(target.parent)
        val temporary = Files.createTempFile(target.parent, "store", ".tmp")
        temporary.bufferedWriter().use { values.store(it, null) }
        try {
            Files.move(temporary, target, ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(temporary, target, REPLACE_EXISTING)
        }
    }

    companion object {
        fun inMemory() = Store(null)
    }
}
