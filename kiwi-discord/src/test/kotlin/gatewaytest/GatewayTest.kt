package gatewaytest

import io.github.kiwiwhale.kiwi.KiwiException
import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertFailsWith
import io.github.kiwiwhale.kiwi.check.assertNull
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.gateway.Gateway
import io.github.kiwiwhale.kiwi.discord.gateway.GatewayTiming
import io.github.kiwiwhale.kiwi.discord.gateway.IdentifyGate
import io.github.kiwiwhale.kiwi.discord.gateway.Identity
import io.github.kiwiwhale.kiwi.discord.guard.RateWindow
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.serialization.json.*

private fun String.json() = Json.parseToJsonElement(this) as JsonObject
private val JsonObject.op get() = getValue("op").jsonPrimitive.content.toInt()
private fun JsonObject.field(name: String) = getValue("d").jsonObject.getValue(name).jsonPrimitive.content

class GatewayTest {
    private class Session(val server: FakeGateway, val gateway: Gateway, val events: Channel<String>)

    private val timing = GatewayTiming(
        helloTimeoutMillis = 2_000, backoffMillis = 10, maxBackoffMillis = 50, invalidSessionMillis = 10L..20L,
    )

    private fun gateway(compress: Boolean = false, etf: Boolean = false, block: suspend CoroutineScope.(Session) -> Unit) = runBlocking {
        FakeGateway().use { server ->
            val events = Channel<String>(Channel.UNLIMITED)
            val gateway = Gateway(
                server.url, Identity("secret", 513, 0, 1), null, { name, _ -> events.trySend(name) }, compress,
                IdentifyGate(spacingMillis = 0), timing, etf,
            )
            coroutineScope {
                val running = launch(Dispatchers.Default) { gateway.run() }
                try {
                    withTimeout(15_000) { block(Session(server, gateway, events)) }
                } finally {
                    running.cancelAndJoin()
                }
            }
        }
    }

    private fun FakeGateway.Connection.hello(interval: Int = 60_000) =
        send("""{"op":10,"d":{"heartbeat_interval":$interval}}""")

    /** The next message that isn't a heartbeat. */
    private suspend fun FakeGateway.Connection.command(): JsonObject {
        while (true) {
            val message = receive().json()
            if (message.op != 1) return message
        }
    }

    private fun FakeGateway.Connection.ready(session: String, url: String, seq: Int = 1) = send(
        """{"op":0,"t":"READY","s":$seq,"d":{"session_id":"$session","resume_gateway_url":"$url"}}""",
    )

    /** Connects and finishes the first identify. */
    private suspend fun Session.connected(): FakeGateway.Connection {
        val connection = server.accept()
        connection.hello()
        assertEquals(2, connection.command().op)
        connection.ready("abc", server.url)
        withTimeout(5_000) { gateway.ready.await() }
        return connection
    }

    @Test
    fun speaksEtfPlainAndCompressed() {
        for (compress in listOf(false, true)) gateway(compress, etf = true) { session ->
            val connection = session.connected()
            assertEquals("READY", session.events.receive())
            connection.send("""{"op":1,"d":null}""")
            val beat = connection.receive().json()
            assertEquals(1, beat.op)
            assertEquals("1", beat.getValue("d").jsonPrimitive.content)
        }
    }

    @Test
    fun identifiesAndBecomesReady() = gateway { session ->
        val connection = session.server.accept()
        connection.hello()
        val identify = connection.command()
        assertEquals("secret", identify.field("token"))
        assertEquals("513", identify.field("intents"))
        connection.ready("abc", session.server.url)
        session.gateway.ready.await()
        assertEquals("READY", session.events.receive())
    }

    @Test
    fun readsACompressedStream() = gateway(compress = true) { session ->
        val connection = session.connected()
        connection.send("""{"op":0,"t":"BIG","s":2,"d":{"text":"${"kiwi".repeat(5_000)}"}}""")
        connection.send("""{"op":0,"t":"AFTER","s":3,"d":{}}""")
        assertEquals(listOf("READY", "BIG", "AFTER"), List(3) { session.events.receive() })
    }

    @Test
    fun heartbeatsAndMeasuresLatency() = gateway { session ->
        val connection = session.server.accept()
        connection.hello(interval = 100)
        assertEquals(2, connection.command().op)
        var beat = connection.receive().json()
        while (beat.op != 1) beat = connection.receive().json()
        connection.send("""{"op":11}""")
        // Asked for one straight away.
        connection.send("""{"op":1}""")
        assertEquals(1, connection.receive().json().op)
        withTimeout(5_000) { while (session.gateway.latencyNanos == null) kotlinx.coroutines.delay(5) }
    }

    @Test
    fun reconnectsAndResumesWhenHeartbeatsGoUnanswered() = gateway { session ->
        val first = session.server.accept()
        first.hello(interval = 100)
        assertEquals(2, first.command().op)
        first.ready("abc", session.server.url, seq = 7)
        val second = session.server.accept()
        second.hello()
        val resume = second.command()
        assertEquals(6, resume.op)
        assertEquals("abc", resume.field("session_id"))
        assertEquals("7", resume.field("seq"))
    }

    @Test
    fun resumesAfterReconnectOpAndDroppedConnections() = gateway { session ->
        val first = session.connected()
        first.send("""{"op":7}""")
        val second = session.server.accept()
        second.hello()
        assertEquals(6, second.command().op)
        second.drop()
        val third = session.server.accept()
        third.hello()
        assertEquals(6, third.command().op)
        third.close(4000)
        val fourth = session.server.accept()
        fourth.hello()
        assertEquals(6, fourth.command().op)
    }

    @Test
    fun aResumableInvalidSessionResumes() = gateway { session ->
        session.connected().send("""{"op":9,"d":true}""")
        val next = session.server.accept()
        next.hello()
        assertEquals(6, next.command().op)
    }

    @Test
    fun aDeadSessionIdentifiesAgain() = gateway { session ->
        var connection = session.connected()
        connection.send("""{"op":9,"d":false}""")
        connection = session.server.accept()
        connection.hello()
        assertEquals(2, connection.command().op)
        for (code in listOf(4003, 4007, 4009)) {
            connection.ready("again", session.server.url)
            // Answered only once READY has been read.
            connection.send("""{"op":1}""")
            while (connection.receive().json().op != 1) Unit
            connection.close(code)
            connection = session.server.accept()
            connection.hello()
            assertEquals(2, connection.command().op, "after close $code")
        }
    }

    @Test
    fun aHelloThatNeverComesIsRetried() = gateway { session ->
        session.server.accept()
        val next = session.server.accept()
        next.hello()
        assertEquals(2, next.command().op)
    }

    @Test
    fun updatesPresenceOnTheOpenConnection() = gateway { session ->
        val connection = session.connected()
        session.gateway.updatePresence(buildJsonObject { put("status", "idle") })
        val update = connection.command()
        assertEquals(3, update.op)
        assertEquals("idle", update.field("status"))
    }

    @Test
    fun fatalCloseCodesStopTheGateway() = runBlocking {
        for ((code, words) in listOf(4004 to "token is invalid", 4014 to "Disallowed intents")) {
            FakeGateway().use { server ->
                val gateway = Gateway(
                    server.url, Identity("secret", 1, 0, 1), null, { _, _ -> },
                    identifyGate = IdentifyGate(spacingMillis = 0), timing = timing,
                )
                coroutineScope {
                    val run = async(Dispatchers.Default) { runCatching { gateway.run() } }
                    val connection = server.accept()
                    connection.hello()
                    connection.command()
                    connection.close(code)
                    val error = withTimeout(5_000) { run.await() }.exceptionOrNull()
                    assertTrue(error is KiwiException && words in error.message!!, "got $error")
                    assertFailsWith<KiwiException> { gateway.ready.await() }
                }
            }
        }
    }

    @Test
    fun sendsAreHeldBackAtTheLimit() = runBlocking {
        val limiter = RateWindow(permits = 3, windowMillis = 300)
        repeat(3) { limiter.acquire() }
        assertNull(withTimeoutOrNull(100) { limiter.acquire() })
        withTimeout(1_000) { limiter.acquire() }
    }

    @Test
    fun identifiesAreSpacedPerBucket() = runBlocking {
        val gate = IdentifyGate(concurrency = 2, spacingMillis = 300)
        withTimeout(150) {
            gate.pass(0)
            gate.pass(1)
        }
        assertNull(withTimeoutOrNull(100) { gate.pass(2) })
    }
}
