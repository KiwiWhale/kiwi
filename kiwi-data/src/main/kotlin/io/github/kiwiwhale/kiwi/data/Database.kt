package io.github.kiwiwhale.kiwi.data

import io.github.kiwiwhale.kiwi.KiwiException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

/**
 * A small coroutine-friendly layer over JDBC. Add the driver of your database to the build and set
 * `database.url`, `database.user` and `database.password`.
 */
class Database(
    private val url: String?,
    private val user: String? = null,
    private val password: String? = null,
    poolSize: Int? = null,
) : AutoCloseable {
    // SQLite allows one writer at a time, so more connections would only collide.
    private val permits = Semaphore(poolSize ?: if (url?.startsWith("jdbc:sqlite") == true) 1 else 4)
    private val idle = ArrayDeque<Connection>()

    @Volatile
    private var closed = false

    suspend fun execute(sql: String, vararg arguments: Any?): Int = transaction { execute(sql, *arguments) }

    suspend fun <T> query(sql: String, vararg arguments: Any?, map: (Row) -> T): List<T> =
        transaction { query(sql, *arguments, map = map) }

    suspend fun <T> queryOne(sql: String, vararg arguments: Any?, map: (Row) -> T): T? =
        transaction { queryOne(sql, *arguments, map = map) }

    /** Commits when [block] returns and rolls back when it throws. */
    suspend fun <T> transaction(block: Transaction.() -> T): T = permits.withPermit {
        withContext(Dispatchers.IO) {
            val connection = borrow()
            var reusable = false
            try {
                val value = Transaction(connection).block()
                connection.commit()
                reusable = true
                value
            } catch (e: Throwable) {
                reusable = runCatching { connection.rollback() }.isSuccess
                throw e
            } finally {
                giveBack(connection, reusable)
            }
        }
    }

    private fun borrow(): Connection {
        val url = url ?: throw KiwiException("Set database.url, for example jdbc:sqlite:data/kiwi.db")
        if (closed) throw KiwiException("The database is closed")
        while (true) {
            val pooled = synchronized(idle) { idle.removeLastOrNull() } ?: break
            if (runCatching { pooled.isValid(2) }.getOrDefault(false)) return pooled
            val _ = runCatching { pooled.close() }
        }
        if (url.startsWith("jdbc:sqlite:") && ":memory:" !in url) {
            File(url.removePrefix("jdbc:sqlite:")).absoluteFile.parentFile?.mkdirs()
        }
        val connection = DriverManager.getConnection(url, user, password)
        connection.autoCommit = false
        return connection
    }

    private fun giveBack(connection: Connection, reusable: Boolean) {
        synchronized(idle) {
            if (reusable && !closed) return idle.addLast(connection)
        }
        val _ = runCatching { connection.close() }
    }

    override fun close() {
        closed = true
        val open = synchronized(idle) { idle.toList().also { idle.clear() } }
        open.forEach { val _ = runCatching { it.close() } }
    }
}
