package release32

import io.github.kiwiwhale.kiwi.annotation.Component
import io.github.kiwiwhale.kiwi.discord.annotation.Subscribe
import io.github.kiwiwhale.kiwi.annotation.KiwiApplication
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.action.deleteAfter
import io.github.kiwiwhale.kiwi.discord.annotation.Button
import io.github.kiwiwhale.kiwi.discord.annotation.Command
import io.github.kiwiwhale.kiwi.discord.annotation.SameVoice
import io.github.kiwiwhale.kiwi.discord.context.ComponentContext
import io.github.kiwiwhale.kiwi.discord.entity.Message
import io.github.kiwiwhale.kiwi.discord.event.VoiceEmpty
import io.github.kiwiwhale.kiwi.discord.message.message
import io.github.kiwiwhale.kiwi.quietly
import io.github.kiwiwhale.kiwi.store.load
import io.github.kiwiwhale.kiwi.store.save
import io.github.kiwiwhale.kiwi.store.Store
import io.github.kiwiwhale.kiwi.test.TestUser
import io.github.kiwiwhale.kiwi.test.kiwiTest
import io.github.kiwiwhale.kiwi.discord.annotation.Lock
import io.github.kiwiwhale.kiwi.discord.annotation.Timeout
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

enum class Mode { LOUD, SOFT }

data class Saved(val channel: String, val ids: List<String> = emptyList(), val mode: Mode = Mode.SOFT, val wait: Duration = 1.minutes)

@KiwiApplication
class ReleaseBot

@Component
class Things(val scope: CoroutineScope) {
    val emptied = ArrayList<VoiceEmpty>()

    @Command("play", "Play here")
    @SameVoice
    fun play() = "playing"

    @Button("page")
    suspend fun page(context: ComponentContext) = context.updateOrReply(message { content = "page 2" })

    @Command("count", "Count down")
    fun count(): Flow<String> = flow {
        emit("3")
        delay(40.milliseconds)
        emit("go")
    }

    @Command("slow", "Too slow")
    @Timeout("20ms")
    suspend fun slow(): String {
        delay(5000.milliseconds)
        return "never"
    }

    val gate = CompletableDeferred<Unit>()

    @Command("pay", "Pay once")
    @Lock
    suspend fun pay(): String {
        gate.await()
        return "paid"
    }

    @Subscribe
    fun empty(event: VoiceEmpty) {
        emptied += event
    }
}

private suspend fun until(done: () -> Boolean) = withTimeout(5000.milliseconds) { while (!done()) delay(5.milliseconds) }

class ReleaseTest {
    @Test
    fun `images in resources become the bot's emojis`() = kiwiTest<ReleaseBot> {
        assertTrue(discord.calls.any { it.path == "/applications/1/emojis" })
    }

    @Test
    fun `a component gets a scope that ends with the application`() {
        var job: kotlinx.coroutines.Job? = null
        kiwiTest<ReleaseBot> {
            job = component<Things>().scope.launch { delay(60_000.milliseconds) }
        }
        assertTrue(job!!.isCancelled)
    }

    @Test
    fun `the caller must be in a voice channel`() = kiwiTest<ReleaseBot> {
        val user = TestUser()
        assertTrue("voice channel" in slash("play", user = user).content.orEmpty())
        joinVoice("500", user)
        assertEquals("playing", slash("play", user = user).content)
    }

    @Test
    fun `leaves once only bots are left`() = kiwiTest<ReleaseBot>(setup = {
        leaveWhenAlone = true
        aloneAfter = 20.milliseconds
    }) {
        val user = TestUser()
        dispatch("READY", """{"user":{"id":"42","username":"kiwi","bot":true},"session_id":"s","guilds":[]}""")
        joinVoice("500", user)
        dispatch("VOICE_STATE_UPDATE", """{"guild_id":"${user.guildId}","user_id":"42","channel_id":"500","session_id":"b","member":{"user":{"id":"42","username":"kiwi","bot":true}}}""")
        joinVoice(null, user)
        until { component<Things>().emptied.isNotEmpty() }
        assertEquals("500", component<Things>().emptied.single().channelId)
    }

    @Test
    fun `updates a private message and replies to a public one`() = kiwiTest<ReleaseBot> {
        assertEquals("page 2", click("page").content)
    }

    @Test
    fun `keeps one live message for a key`() = kiwiTest<ReleaseBot> {
        val live = bot.liveMessages
        val first = live.show("music", "300", message { content = "a" })
        live.show("music", "300", message { content = "b" })
        assertEquals(1, discord.calls.count { it.method == "POST" && it.path == "/channels/300/messages" })
        assertEquals(1, discord.calls.count { it.method == "PATCH" && it.path == "/channels/300/messages/$first" })
        // Deleted by someone.
        discord.stub("PATCH", "/channels/300/messages/$first", """{"code":10008,"message":"Unknown Message"}""", 404)
        live.show("music", "300", message { content = "c" })
        assertEquals(2, discord.calls.count { it.method == "POST" && it.path == "/channels/300/messages" })
        live.remove("music")
        assertEquals(null, live.find("music"))
    }

    @Test
    fun `deletes a message later`() = kiwiTest<ReleaseBot> {
        Message("901", "300", null, null, "bye").deleteAfter(10.milliseconds, bot.client)
        until { discord.calls.any { it.method == "DELETE" && it.path == "/channels/300/messages/901" } }
    }

    @Test
    fun `keeps an object in the store`() = kiwiTest<ReleaseBot> {
        val store = application.container.get<Store>()
        val saved = Saved("300", listOf("1", "2"), Mode.LOUD)
        store.save("panel", saved)
        assertEquals(saved, store.load<Saved>("panel"))
        assertEquals(null, store.load<Saved>("nothing"))
    }

    @Test
    fun `quietly gives null for a failure`() {
        assertEquals(null, quietly<Int>("Testing") { error("no") })
        assertEquals(1, quietly { 1 })
    }

    @Test
    fun `changes only the banner`() = kiwiTest<ReleaseBot> {
        bot.client.editBanner(null)
        assertEquals("""{"banner":null}""", discord.calls.last { it.path == "/users/@me" }.body)
    }

    @Test
    fun `a flow edits its reply`() = kiwiTest<ReleaseBot>(setup = { streamInterval = 5.milliseconds }) {
        val response = slash("count")
        assertTrue(response.calls.first().body.orEmpty().contains("\"3\""))
        assertTrue(response.calls.last().method == "PATCH")
        assertTrue(response.calls.last().body.orEmpty().contains("\"go\""))
    }

    @Test
    fun `a slow handler is stopped`() = kiwiTest<ReleaseBot> {
        assertTrue("too long" in slash("slow").content.orEmpty())
    }

    @Test
    fun `a locked command runs once at a time`() = kiwiTest<ReleaseBot> {
        coroutineScope {
            val user = TestUser()
            val first = async { slash("pay", user = user) }
            delay(100.milliseconds)
            assertTrue("Still working" in slash("pay", user = user).content.orEmpty())
            component<Things>().gate.complete(Unit)
            assertEquals("paid", first.await().content)
            assertEquals("paid", slash("pay", user = user).content)
        }
    }
}
