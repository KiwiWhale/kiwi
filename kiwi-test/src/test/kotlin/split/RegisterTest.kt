package split

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.discord.bot.DiscordBackend
import io.github.kiwiwhale.kiwi.setupKiwi
import io.github.kiwiwhale.kiwi.store.Store
import io.github.kiwiwhale.kiwi.test.FakeDiscord
import kotlinx.coroutines.runBlocking

class RegisterTest {
    @Test
    fun aServersCommandsAreSentAgainOnlyWhenGone() = runBlocking {
        val store = Store.inMemory()
        suspend fun start(registered: String): Int {
            val discord = FakeDiscord()
            discord.stub("GET", "/commands", registered)
            val application = Application(SplitApp::class, Configuration(mapOf("discord.devGuild" to "5")))
            application.provide(DiscordBackend(discord, connectGateway = false))
            application.provide(store)
            application.setupKiwi {}
            application.startSuspending()
            application.stopSuspending()
            return discord.calls.count { it.method == "PUT" }
        }
        assertEquals(1, start("[]"))
        assertEquals(0, start("""[{"name":"ping","type":1}]"""))
        assertEquals(1, start("[]"))
    }
}
