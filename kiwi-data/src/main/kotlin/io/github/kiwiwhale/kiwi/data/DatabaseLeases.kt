package io.github.kiwiwhale.kiwi.data

import io.github.kiwiwhale.kiwi.store.Leases
import io.github.kiwiwhale.kiwi.time.KiwiTime
import java.sql.SQLException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * `kiwi.leases=database`: cooldowns and locks in the table `kiwi_lease`, so that they survive a restart
 * and count across every process of the bot. The clocks of those machines should agree.
 */
class DatabaseLeases(private val database: Database, private val time: () -> KiwiTime = { KiwiTime.System }) : Leases {
    suspend fun createTable() {
        database.execute("CREATE TABLE IF NOT EXISTS kiwi_lease (name VARCHAR(255) PRIMARY KEY, expires BIGINT NOT NULL)")
    }

    override suspend fun take(key: String, duration: Duration): Duration {
        var attempt = 0
        while (true) {
            val now = time().now().toEpochMilli()
            try {
                database.transaction {
                    execute("DELETE FROM kiwi_lease WHERE name = ? AND expires <= ?", key, now)
                    execute("INSERT INTO kiwi_lease (name, expires) VALUES (?, ?)", key, now + duration.inWholeMilliseconds)
                }
                return Duration.ZERO
            } catch (e: SQLException) {
                // Usually the primary key: someone holds it.
                val expires = database.queryOne("SELECT expires FROM kiwi_lease WHERE name = ?", key) {
                    it.long("expires")
                }
                if (expires != null && expires > now) return (expires - now).milliseconds
                // It ran out or was released in between. Anything else fails the same way twice.
                if (++attempt > 1) throw e
            }
        }
    }

    override suspend fun release(key: String) {
        database.execute("DELETE FROM kiwi_lease WHERE name = ?", key)
    }
}
