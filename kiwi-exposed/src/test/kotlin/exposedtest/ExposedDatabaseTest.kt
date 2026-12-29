package exposedtest

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.exposed.DatabaseType
import io.github.kiwiwhale.kiwi.exposed.ExposedDatabase
import io.github.kiwiwhale.kiwi.exposed.annotation.Table
import io.github.kiwiwhale.kiwi.exposed.entity.MemberEntity
import io.github.kiwiwhale.kiwi.exposed.entity.MemberEntityClass
import io.github.kiwiwhale.kiwi.exposed.entity.SnowflakeEntity
import io.github.kiwiwhale.kiwi.exposed.entity.SnowflakeEntityClass
import io.github.kiwiwhale.kiwi.exposed.table.ExposedTable
import io.github.kiwiwhale.kiwi.exposed.table.MemberTable
import io.github.kiwiwhale.kiwi.exposed.table.SnowflakeTable
import kotlinx.coroutines.*
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.nio.file.Files
import kotlin.time.Duration.Companion.milliseconds

object Notes : ExposedTable("note") {
    val id = integer("id").autoIncrement()
    val text = varchar("text", 200)

    override val primaryKey = PrimaryKey(id)
}

@Table
object Servers : SnowflakeTable("server") {
    val prefix = varchar("prefix", 10).default("!")
}

class Server(id: EntityID<Long>) : SnowflakeEntity(id, Servers) {
    var prefix by Servers.prefix

    companion object : SnowflakeEntityClass<Server>(Servers)
}

object Wallets : MemberTable("wallet") {
    val coins = integer("coins").default(0)
}

class Wallet(id: EntityID<Long>) : MemberEntity(id, Wallets) {
    var coins by Wallets.coins

    companion object : MemberEntityClass<Wallet>(Wallets)
}

@KiwiApplication
class TableBot

class ExposedDatabaseTest {
    private fun temporary() = Files.createTempDirectory("kiwi-exposed").resolve("sub/test.db").toString()

    private fun sqlite() = ExposedDatabase.connect(DatabaseType.SQLITE, temporary())

    @Test
    fun `saves rows with the DSL`(): Unit = runBlocking {
        sqlite().use { database ->
            database.create(Notes)
            database.create(Notes)
            coroutineScope {
                (1..5).map { number -> async { database.transaction { Notes.insert { it[text] = "note $number" } } } }
                    .awaitAll()
            }
            val texts = database.transaction { Notes.selectAll().map { it[Notes.text] } }
            assertEquals((1..5).map { "note $it" }, texts.sorted())
        }
    }

    @Test
    fun `keys a row by a Discord id`(): Unit = runBlocking {
        sqlite().use { database ->
            database.create(Servers)
            database.transaction { Server.getOrCreate("123456789012345678").prefix = "?" }
            val saved = database.transaction { Server.getOrCreate("123456789012345678").let { it.snowflake to it.prefix } }
            assertEquals("123456789012345678" to "?", saved)
        }
    }

    @Test
    fun `keeps one row per member and notes when it changed`(): Unit = runBlocking {
        sqlite().use { database ->
            database.create(Wallets)
            val first = database.transaction { Wallet.getOrCreate("1", "2").updatedAt }
            delay(20.milliseconds)
            database.transaction { Wallet.getOrCreate("1", "2").coins += 100 }
            database.transaction { Wallet.getOrCreate("1", "3") }
            val [coins, changed, members] = database.transaction {
                val wallet = Wallet.getOrCreate("1", "2")
                Triple(wallet.coins, wallet.updatedAt, Wallet.inGuild("1").size)
            }
            assertEquals(100, coins)
            assertTrue(changed > first)
            assertEquals(2, members)
        }
    }

    @Test
    fun `runs on H2`(): Unit = runBlocking {
        ExposedDatabase.connect(DatabaseType.H2, "mem:kiwi").use { database ->
            database.create(Wallets)
            database.transaction { Wallet.getOrCreate("1", "2") { coins = 5 } }
            assertEquals(5, database.transaction { Wallet.findMember("1", "2")?.coins })
        }
    }

    @Test
    fun `creates @Table tables at startup`(): Unit = runBlocking {
        val url = "jdbc:sqlite:${temporary()}"
        val application = Application(TableBot::class, Configuration(mapOf("database.url" to url)))
        application.startSuspending()
        try {
            val database = application.container.get<ExposedDatabase>()
            assertEquals(0, database.transaction { Servers.selectAll().count() })
        } finally {
            application.stopSuspending()
        }
    }

    @Test
    fun `builds the address of each database`() {
        assertEquals("jdbc:postgresql://localhost:5432/kiwi", DatabaseType.POSTGRESQL.url())
        assertEquals("jdbc:mysql://db:3307/bot", DatabaseType.MYSQL.url("bot", "db", 3307))
        assertEquals("jdbc:mariadb://localhost:3306/kiwi", DatabaseType.MARIADB.url())
        assertEquals(DatabaseType.POSTGRESQL, DatabaseType.of("postgres"))
        assertEquals(DatabaseType.MARIADB, DatabaseType.fromUrl("jdbc:mariadb://localhost/kiwi"))
        val unknown = runCatching { DatabaseType.of("oracle") }.exceptionOrNull()
        assertTrue(unknown is KiwiException)
    }
}
