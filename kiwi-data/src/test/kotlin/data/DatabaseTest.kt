package data

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.data.Database
import io.github.kiwiwhale.kiwi.data.migration.migrate
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.time.Instant

@Component
class Notes(val database: Database)

@KiwiApplication
class NotesBot

class DatabaseTest {
    private fun temporary() = "jdbc:sqlite:" + Files.createTempDirectory("kiwi-db").resolve("sub/test.db")

    @Test
    fun `binds arguments and reads rows back`() = runBlocking {
        Database(temporary()).use { database ->
            database.execute("CREATE TABLE note (id INTEGER PRIMARY KEY, text TEXT, at TIMESTAMP, extra TEXT)")
            val hostile = "x'); DROP TABLE note; --"
            val at = Instant.ofEpochMilli(1_700_000_000_123)
            database.execute("INSERT INTO note (text, at, extra) VALUES (?, ?, ?)", hostile, at, null)
            val row = database.queryOne("SELECT * FROM note") { Triple(it.string("text"), it.instant("at"), it.stringOrNull("extra")) }
            assertEquals(Triple(hostile, at, null as String?), row)
        }
    }

    @Test
    fun `rolls back a failed transaction and keeps working`() = runBlocking {
        Database(temporary()).use { database ->
            database.execute("CREATE TABLE n (v INTEGER)")
            val failure = runCatching {
                database.transaction<Unit> {
                    execute("INSERT INTO n VALUES (1)")
                    error("boom")
                }
            }
            assertTrue(failure.isFailure)
            coroutineScope { (1..20).map { async { database.execute("INSERT INTO n VALUES (?)", it) } }.awaitAll() }
            assertEquals(20, database.queryOne("SELECT COUNT(*) AS c FROM n") { it.int("c") })
        }
    }

    @Test
    fun `runs each migration once`() = runBlocking {
        Database(temporary()).use { database ->
            assertEquals(2, database.migrate("testmigration"))
            assertEquals(0, database.migrate("testmigration"))
            assertEquals(listOf("a;b"), database.query("SELECT text FROM item") { it.string("text") })
        }
    }

    @Test
    fun `is injected without any setup`() = runBlocking {
        val application = Application(NotesBot::class, Configuration(mapOf("database.url" to temporary())))
        application.startSuspending()
        assertEquals(1, application.container.get<Notes>().database.queryOne("SELECT 1 AS one") { it.int("one") })
        application.stopSuspending()
        assertTrue(runCatching { application.container.get<Database>().execute("SELECT 1") }.exceptionOrNull() is KiwiException)
    }
}
