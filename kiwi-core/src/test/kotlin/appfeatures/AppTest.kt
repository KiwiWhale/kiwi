package appfeatures

import io.github.kiwiwhale.kiwi.Application
import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.Cron
import io.github.kiwiwhale.kiwi.annotation.EventListener
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.annotation.Profile
import io.github.kiwiwhale.kiwi.config.Configuration
import io.github.kiwiwhale.kiwi.event.EventPublisher
import io.github.kiwiwhale.kiwi.scheduling.Scheduling
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@KiwiApplication
class FeatureApp

data class LevelUp(val level: Int)

@Component
class Journal {
    val entries = CopyOnWriteArrayList<String>()
}

@Component
class Announcer(private val journal: Journal) {
    @EventListener
    fun level(event: LevelUp) {
        journal.entries.add("level ${event.level}")
    }

    @EventListener
    fun broken(event: LevelUp): Unit = error("must not stop the others")

    @Cron("* * * * * *", zone = "Asia/Seoul")
    fun tick() {
        journal.entries.add("tick")
    }
}

@Component
@Profile("dev")
class DevTools(private val journal: Journal)

class AppTest {
    @Test
    fun `events, cron and profiles in a running application`() = runBlocking {
        val application = Application(FeatureApp::class, Configuration(mapOf("kiwi.profile" to "prod")))
        application.install(Scheduling)
        application.startSuspending()
        application.container.get<EventPublisher>().publish(LevelUp(2))
        delay(1300)
        val entries = application.container.get<Journal>().entries
        assertTrue("level 2" in entries)
        assertTrue("tick" in entries)
        assertEquals(null, application.container.find(DevTools::class))
        application.stopSuspending()
    }
}
