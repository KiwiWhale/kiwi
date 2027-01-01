package leases

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertContains
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.data.Database
import io.github.kiwiwhale.kiwi.data.DatabaseLeases
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.Cooldown
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

@KiwiApplication
class LeaseBot

@Component
class LeaseCommands {
    @Command("daily")
    @Cooldown(3600)
    fun daily() = "paid"
}

class LeaseTest {
    private fun url() = "jdbc:sqlite:" + Files.createTempDirectory("kiwi").resolve("leases.db")

    @Test
    fun aDatabaseLeaseIsHeldUntilReleased() = runBlocking {
        Database(url()).use { database ->
            val first = DatabaseLeases(database).also { it.createTable() }
            val second = DatabaseLeases(database)
            assertEquals(Duration.ZERO, first.take("a", 5.minutes))
            assertTrue(second.take("a", 5.minutes) > 4.minutes)
            first.release("a")
            assertEquals(Duration.ZERO, second.take("a", Duration.ZERO))
            assertEquals(Duration.ZERO, first.take("a", 1.minutes))
        }
    }

    @Test
    fun cooldownsSurviveARestart() {
        val configuration = mapOf("database.url" to url(), "kiwi.leases" to "database")
        val user = TestUser()
        kiwiTest<LeaseBot>(configuration) { assertEquals("paid", slash("daily", user = user).content) }
        kiwiTest<LeaseBot>(configuration) { assertContains(slash("daily", user = user).content.orEmpty(), "3600") }
    }
}
