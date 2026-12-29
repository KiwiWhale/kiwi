package gaps

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.action.createRole
import io.github.kiwiwhale.kiwi.discord.annotation.Subscribe
import io.github.kiwiwhale.kiwi.discord.entity.Guild
import io.github.kiwiwhale.kiwi.discord.event.ThreadMemberUpdate
import io.github.kiwiwhale.kiwi.discord.event.VoiceStatusUpdate
import io.github.kiwiwhale.kiwi.test.kiwiTest
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CopyOnWriteArrayList
import java.util.logging.Handler
import java.util.logging.LogRecord
import java.util.logging.Logger
import kotlin.time.Duration.Companion.milliseconds

val heard = CopyOnWriteArrayList<String>()

@KiwiApplication
class GapsBot

@Component
class Listeners {
    @Subscribe
    fun thread(event: ThreadMemberUpdate) {
        heard.add("thread ${event.threadId} ${event.userId}")
    }

    @Subscribe
    fun status(event: VoiceStatusUpdate) {
        heard.add("status ${event.status}")
    }
}

class GapsTest {
    @Test
    fun hearsTheNewEvents() = kiwiTest<GapsBot> {
        heard.clear()
        dispatch("THREAD_MEMBER_UPDATE", """{"guild_id":"1","id":"2","user_id":"3"}""")
        dispatch("VOICE_CHANNEL_STATUS_UPDATE", """{"guild_id":"1","id":"2","status":"busy"}""")
        withTimeout(5000.milliseconds) { while (heard.size < 2) delay(5.milliseconds) }
        assertEquals(setOf("thread 2 3", "status busy"), heard.toSet())
    }

    @Test
    fun aServerActsOnItself() = kiwiTest<GapsBot> {
        discord.stub("POST", "/guilds/1/roles", """{"id":"9","name":"Kiwi"}""")
        val guild = Guild("1", "Home", "2", 1)
        assertEquals("9", guild.createRole("Kiwi").id)
    }

    @Test
    fun debugLinesAreThereOnlyWhenAskedFor() {
        val lines = CopyOnWriteArrayList<String>()
        val spy = object : Handler() {
            override fun publish(record: LogRecord) {
                lines.add(record.message)
            }

            override fun flush() = Unit

            override fun close() = Unit
        }
        val logger = Logger.getLogger("kiwi")
        logger.addHandler(spy)
        try {
            kiwiTest<GapsBot> {
                dispatch("THREAD_MEMBER_UPDATE", """{"guild_id":"1","id":"2","user_id":"3"}""")
            }
            assertTrue(lines.none { "Event THREAD" in it })
            kiwiTest<GapsBot>(mapOf("kiwi.debug" to "true")) {
                dispatch("THREAD_MEMBER_UPDATE", """{"guild_id":"1","id":"2","user_id":"3"}""")
                withTimeout(5000.milliseconds) { while (lines.none { "Event THREAD" in it }) delay(5.milliseconds) }
            }
        } finally {
            logger.removeHandler(spy)
            logger.level = null
        }
    }
}
