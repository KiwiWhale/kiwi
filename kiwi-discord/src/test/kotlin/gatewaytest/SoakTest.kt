package gatewaytest

import io.github.kiwiwhale.kiwi.check.annotation.Test
import io.github.kiwiwhale.kiwi.check.assertEquals
import io.github.kiwiwhale.kiwi.check.assertTrue
import io.github.kiwiwhale.kiwi.discord.gateway.Gateway
import io.github.kiwiwhale.kiwi.discord.gateway.GatewayTiming
import io.github.kiwiwhale.kiwi.discord.gateway.IdentifyGate
import io.github.kiwiwhale.kiwi.discord.gateway.Identity
import kotlinx.coroutines.*

/**
 * Weeks of lost connections in a few seconds. `KIWI_SOAK=20000 ./gradlew :kiwi-discord:kiwiTest` runs a long one.
 */
class SoakTest {
    private val rounds = System.getenv("KIWI_SOAK")?.toIntOrNull() ?: 150

    @Test
    fun `keeps resuming without piling anything up`() = runBlocking {
        FakeGateway().use { server ->
            var received = 0
            val timing = GatewayTiming(
                helloTimeoutMillis = 2_000, backoffMillis = 1, maxBackoffMillis = 5, invalidSessionMillis = 1L..2L,
            )
            val gateway = Gateway(
                server.url, Identity("secret", 513, 0, 1), null, { name, _ -> if (name == "TICK") received++ },
                true, IdentifyGate(spacingMillis = 0), timing,
            )
            coroutineScope {
                val running = launch(Dispatchers.Default) { gateway.run() }
                var seq = 1
                var threads = 0
                var coroutines = 0
                for (round in 0 until rounds) {
                    val connection = server.accept()
                    connection.send("""{"op":10,"d":{"heartbeat_interval":1000}}""")
                    var sent = connection.receive()
                    while ("\"op\":1," in sent) sent = connection.receive()
                    if (round == 0) {
                        connection.send("""{"op":0,"t":"READY","s":1,"d":{"session_id":"a","resume_gateway_url":"${server.url}"}}""")
                    } else {
                        assertTrue("\"op\":6" in sent, "round $round did not resume: $sent")
                        connection.send("""{"op":0,"t":"RESUMED","s":${++seq},"d":{}}""")
                    }
                    connection.send("""{"op":0,"t":"TICK","s":${++seq},"d":{}}""")
                    // Answered only once TICK has been read.
                    connection.send("""{"op":1}""")
                    while ("\"d\":$seq" !in connection.receive()) Unit
                    if (round == 20) {
                        threads = Thread.activeCount()
                        coroutines = running.descendants()
                    }
                    if (round == rounds - 1) {
                        // Old connections need a moment to let go of their threads.
                        delay(500)
                        val now = Thread.activeCount()
                        assertTrue(now <= threads + 12, "threads grew from $threads to $now")
                        assertTrue(running.descendants() <= coroutines + 1, "coroutines piled up")
                    }
                    when (round % 3) {
                        0 -> connection.send("""{"op":7}""")
                        1 -> connection.drop()
                        else -> connection.close(4000)
                    }
                }
                running.cancelAndJoin()
            }
            assertEquals(rounds, received)
        }
    }

    private fun Job.descendants(): Int = children.sumOf { 1 + it.descendants() }
}
