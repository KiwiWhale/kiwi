package io.github.kiwiwhale.kiwi.data

import io.github.kiwiwhale.kiwi.KiwiException
import java.sql.ResultSet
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
