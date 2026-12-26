package io.github.kiwiwhale.kiwi.exposed

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.github.kiwiwhale.kiwi.KiwiException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.TransactionManager
import org.jetbrains.exposed.v1.jdbc.transactions.transaction as blockingTransaction
import java.io.File

/** An Exposed database with a HikariCP pool, for both the DSL and the DAO. */
class ExposedDatabase private constructor(val type: DatabaseType, private val pool: HikariDataSource) : AutoCloseable {
    /** Exposed's own handle, for anything this class doesn't cover. */
    val database: Database = Database.connect(pool)

    // Callers wait here instead of blocking a thread until the pool has a free connection.
    private val permits = Semaphore(pool.maximumPoolSize)

    /** Creates the tables that don't exist yet. It doesn't change existing ones. */
    suspend fun create(vararg tables: Table) = transaction { SchemaUtils.create(*tables) }

    /**
     * Runs [statement] off the calling thread. It commits on return and rolls back on a throw.
     * Exposed runs it again after an SQLException, so keep messages and the like outside.
     */
    suspend fun <T> transaction(statement: JdbcTransaction.() -> T): T = permits.withPermit {
        withContext(Dispatchers.IO) { blockingTransaction(database) { statement() } }
    }

    override fun close() {
        TransactionManager.closeAndUnregister(database)
        pool.close()
    }

    companion object {
        /** [name] is the database, or the file for SQLite and H2. */
        fun connect(
            type: DatabaseType,
            name: String = type.defaultName,
            host: String = "localhost",
            port: Int? = type.defaultPort,
            user: String = "",
            password: String = "",
            poolSize: Int? = null,
            configure: HikariConfig.() -> Unit = {},
        ): ExposedDatabase = connect(type.url(name, host, port), user, password, poolSize, configure)

        /** The kind of database is read from the [url]. */
        fun connect(
            url: String,
            user: String = "",
            password: String = "",
            poolSize: Int? = null,
            configure: HikariConfig.() -> Unit = {},
        ): ExposedDatabase {
            val type = DatabaseType.fromUrl(url)
            if (runCatching { Class.forName(type.driver) }.isFailure) {
                throw KiwiException("Add the $type driver to your build: runtimeOnly(\"${type.dependency}:<version>\")")
            }
            if (type == DatabaseType.SQLITE && ":memory:" !in url) {
                File(url.removePrefix("jdbc:sqlite:")).absoluteFile.parentFile?.mkdirs()
            }
            val config = HikariConfig()
            config.poolName = "kiwi"
            config.jdbcUrl = url
            config.driverClassName = type.driver
            if (user.isNotEmpty()) config.username = user
            if (password.isNotEmpty()) config.password = password
            config.isAutoCommit = false
            // SQLite allows one writer at a time, so more connections would only collide.
            config.maximumPoolSize = poolSize ?: if (type == DatabaseType.SQLITE) 1 else 10
            // An in-memory database is gone once its connection is replaced.
            if (":memory:" in url || ":mem:" in url) config.maxLifetime = 0
            config.configure()
            return ExposedDatabase(type, HikariDataSource(config))
        }
    }
}
