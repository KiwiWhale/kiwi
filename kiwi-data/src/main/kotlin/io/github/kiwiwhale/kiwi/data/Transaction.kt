package io.github.kiwiwhale.kiwi.data

import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.Timestamp
import java.time.Instant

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
