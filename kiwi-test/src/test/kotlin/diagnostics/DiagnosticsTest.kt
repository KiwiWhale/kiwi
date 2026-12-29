package diagnostics

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertContains
import io.github.kiwiwhale.kiwi.check.assertFailsWith
import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.discord.bot.DiscordBackend
import io.github.kiwiwhale.kiwi.setupKiwi
import io.github.kiwiwhale.kiwi.store.Store
import io.github.kiwiwhale.kiwi.test.FakeDiscord
import kotlinx.coroutines.runBlocking

@KiwiApplication
class DiagnosedBot

class DiagnosticsTest {
    @Test
    fun `says what to do when the token is refused`() = runBlocking {
        val application = Application(DiagnosedBot::class, Configuration(emptyMap()))
        val discord = FakeDiscord()
        discord.stub("GET", "/applications/@me", """{"message":"401: Unauthorized"}""", status = 401)
        application.provide(DiscordBackend(discord, connectGateway = false))
        application.provide(Store.inMemory())
        try {
            application.setupKiwi {}
            val failure = assertFailsWith<KiwiException> { application.startSuspending() }
            assertContains(failure.message.orEmpty(), "Discord refused DISCORD_TOKEN")
        } finally {
            application.stopSuspending()
        }
    }
}
