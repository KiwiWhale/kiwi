package io.github.kiwiwhale.kiwi.data

import io.github.kiwiwhale.kiwi.KiwiException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant

/** One row of a result. Columns are read by name. */
class Row internal constructor(private val result: ResultSet) {
    fun string(column: String): String = required(column, result.getString(column))
    fun stringOrNull(column: String): String? = result.getString(column)
    fun int(column: String): Int = result.getInt(column).also { present(column) }
    fun intOrNull(column: String): Int? = result.getInt(column).takeUnless { result.wasNull() }
    fun long(column: String): Long = result.getLong(column).also { present(column) }
    fun longOrNull(column: String): Long? = result.getLong(column).takeUnless { result.wasNull() }
    fun double(column: String): Double = result.getDouble(column).also { present(column) }
    fun boolean(column: String): Boolean = result.getBoolean(column).also { present(column) }
    fun bytes(column: String): ByteArray = required(column, result.getBytes(column))
    fun instant(column: String): Instant = required(column, result.getTimestamp(column)).toInstant()
    fun instantOrNull(column: String): Instant? = result.getTimestamp(column)?.toInstant()

    private fun <T : Any> required(column: String, value: T?): T =
        value ?: throw KiwiException("Column '$column' is null")

    private fun present(column: String) {
        if (result.wasNull()) throw KiwiException("Column '$column' is null")
    }
}

/**
 * Statements that run on one connection. Arguments are bound to the `?` marks, never pasted into
 * the text, so user input is safe to pass.
 */
class Transaction internal constructor(private val connection: Connection) {
    /** Returns how many rows changed. */
    fun execute(sql: String, vararg arguments: Any?): Int = prepare(sql, arguments).use { it.executeUpdate() }

    fun <T> query(sql: String, vararg arguments: Any?, map: (Row) -> T): List<T> =
        prepare(sql, arguments).use { statement ->
            statement.executeQuery().use { result ->
                val row = Row(result)
                buildList { while (result.next()) add(map(row)) }
            }
        }

    fun <T> queryOne(sql: String, vararg arguments: Any?, map: (Row) -> T): T? =
        query(sql, *arguments, map = map).firstOrNull()

    private fun prepare(sql: String, arguments: Array<out Any?>): PreparedStatement {
        val statement = connection.prepareStatement(sql)
        try {
            arguments.forEachIndexed { index, value ->
                statement.setObject(index + 1, when (value) {
                    is Instant -> Timestamp.from(value)
                    is Enum<*> -> value.name
                    else -> value
                })
            }
        } catch (e: Throwable) {
            statement.close()
            throw e
        }
        return statement
    }
}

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
            runCatching { pooled.close() }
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
        runCatching { connection.close() }
    }

    override fun close() {
        closed = true
        val open = synchronized(idle) { idle.toList().also { idle.clear() } }
        open.forEach { runCatching { it.close() } }
    }
}
