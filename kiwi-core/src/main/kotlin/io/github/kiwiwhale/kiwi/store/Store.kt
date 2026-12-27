package io.github.kiwiwhale.kiwi.store

import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.*
import kotlin.io.path.bufferedReader
import kotlin.io.path.bufferedWriter
import kotlin.io.path.exists

/**
 * A small persistent key-value store, injectable into any component. It is kept in a file unless
 * `kiwi.store` names another backend: every change rewrites the file, so use a database for busy data.
 */
class Store(private val backend: StoreBackend) : AutoCloseable {
    constructor(path: Path?) : this(FileStore(path))

    @Synchronized
    operator fun get(key: String): String? = backend[key]

    fun getInt(key: String, default: Int = 0): Int = get(key)?.toIntOrNull() ?: default

    fun getLong(key: String, default: Long = 0): Long = get(key)?.toLongOrNull() ?: default

    fun getBoolean(key: String, default: Boolean = false): Boolean = get(key)?.toBooleanStrictOrNull() ?: default

    @Synchronized
    operator fun set(key: String, value: Any) {
        backend[key] = value.toString()
    }

    @Synchronized
    fun remove(key: String) = backend.remove(key)

    /** Reads and writes in one step, so concurrent commands don't lose updates. */
    @Synchronized
    fun update(key: String, transform: (String?) -> String): String = transform(get(key)).also { set(key, it) }

    @Synchronized
    fun increment(key: String, by: Long = 1): Long = update(key) { ((it?.toLongOrNull() ?: 0) + by).toString() }.toLong()

    @Synchronized
    fun keys(prefix: String = ""): List<String> = backend.keys(prefix)

    override fun close() = backend.close()

    companion object {
        fun inMemory() = Store(null as Path?)
    }
}

/** A properties file, or only memory when [path] is null. */
class FileStore(private val path: Path?) : StoreBackend {
    private val values by lazy {
        Properties().also { properties ->
            if (path != null && path.exists()) path.bufferedReader().use(properties::load)
        }
    }

    override fun get(key: String): String? = values.getProperty(key)

    override fun set(key: String, value: String) {
        values.setProperty(key, value)
        save()
    }

    override fun remove(key: String) {
        if (values.remove(key) != null) save()
    }

    override fun keys(prefix: String): List<String> =
        values.stringPropertyNames().filter { it.startsWith(prefix) }.sorted()

    private fun save() {
        val target = path?.toAbsolutePath() ?: return
        Files.createDirectories(target.parent)
        val temporary = Files.createTempFile(target.parent, "store", ".tmp")
        temporary.bufferedWriter().use { values.store(it, null) }
        try {
            Files.move(temporary, target, ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temporary, target, REPLACE_EXISTING)
        }
    }
}
