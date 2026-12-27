package io.github.kiwiwhale.kiwi.data

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.log.Log
import io.github.kiwiwhale.kiwi.store.StoreBackend
import io.github.kiwiwhale.kiwi.store.StoreProvider
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.SQLException
import java.util.Properties

/**
 * `kiwi.store=database`: the store in the table `kiwi_store` of `database.url`, one row for each key.
 * The first time, what the file store held is copied over.
 */
class DatabaseStoreProvider : StoreProvider {
    override val name = "database"

    override fun create(configuration: Configuration): StoreBackend {
        val url = configuration["database.url"] ?: throw KiwiException("kiwi.store=database needs database.url")
        return DatabaseStore(url, configuration["database.user"], configuration["database.password"]).also {
            it.copyFrom(File("data/store.properties"))
        }
    }
}

/** Nothing is cached, so processes that share a database see each other's changes. */
class DatabaseStore(private val url: String, private val user: String? = null, private val password: String? = null) :
    StoreBackend {
    private var connection: Connection? = null

    init {
        run("CREATE TABLE IF NOT EXISTS kiwi_store (name VARCHAR(255) PRIMARY KEY, data TEXT NOT NULL)") {
            it.executeUpdate()
        }
    }

    override fun get(key: String): String? = run("SELECT data FROM kiwi_store WHERE name = ?", key) {
        it.executeQuery().use { rows -> if (rows.next()) rows.getString(1) else null }
    }

    override fun set(key: String, value: String) {
        if (replace(key, value) > 0) return
        try {
            run("INSERT INTO kiwi_store (name, data) VALUES (?, ?)", key, value) { it.executeUpdate() }
        } catch (e: SQLException) {
            // Another process inserted it in between.
            if (replace(key, value) == 0) throw e
        }
    }

    private fun replace(key: String, value: String): Int =
        run("UPDATE kiwi_store SET data = ? WHERE name = ?", value, key) { it.executeUpdate() }

    override fun remove(key: String) {
        run("DELETE FROM kiwi_store WHERE name = ?", key) { it.executeUpdate() }
    }

    override fun keys(prefix: String): List<String> {
        val pattern = prefix.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%"
        return run("SELECT name FROM kiwi_store WHERE name LIKE ? ESCAPE '!'", pattern) {
            it.executeQuery().use { rows -> buildList { while (rows.next()) add(rows.getString(1)) } }
        }.filter { it.startsWith(prefix) }.sorted()
    }

    internal fun copyFrom(file: File) {
        if (!file.isFile || keys("").isNotEmpty()) return
        val properties = Properties()
        file.bufferedReader().use(properties::load)
        properties.stringPropertyNames().forEach { set(it, properties.getProperty(it)) }
        Log("kiwi.data").info("Copied ${properties.size} value(s) from ${file.path} to the database")
    }

    @Synchronized
    override fun close() {
        try {
            connection?.close()
        } catch (e: SQLException) {
            Log("kiwi.data").warn("Could not close the store connection: ${e.message}")
        }
        connection = null
    }

    @Synchronized
    private fun <T> run(sql: String, vararg arguments: String, use: (PreparedStatement) -> T): T {
        val open = connection?.takeIf { runCatching { it.isValid(2) }.getOrDefault(false) } ?: connect()
        return open.prepareStatement(sql).use { statement ->
            arguments.forEachIndexed { index, value -> statement.setString(index + 1, value) }
            use(statement)
        }
    }

    private fun connect(): Connection {
        if (url.startsWith("jdbc:sqlite:") && ":memory:" !in url) {
            File(url.removePrefix("jdbc:sqlite:")).absoluteFile.parentFile?.mkdirs()
        }
        return DriverManager.getConnection(url, user, password).also { connection = it }
    }
}
